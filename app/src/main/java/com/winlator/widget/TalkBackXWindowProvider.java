package com.winlator.widget;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.view.accessibility.AccessibilityEvent;

import com.winlator.xserver.Pointer;
import com.winlator.xserver.Window;
import com.winlator.xserver.XServer;

import java.util.ArrayList;
import java.util.List;

/**
 * Exposes the X server's mapped windows as virtual Android accessibility nodes.
 * It intentionally exposes only metadata and a safe click action; text/control
 * extraction is a later bridge layer because X11 pixels do not contain a
 * semantic accessibility tree by themselves.
 */
public class TalkBackXWindowProvider extends AccessibilityNodeProvider {
    private static final int HOST_ID = View.NO_ID;
    private final XServerView hostView;
    private final XServer xServer;

    public TalkBackXWindowProvider(XServerView hostView, XServer xServer) {
        this.hostView = hostView;
        this.xServer = xServer;
    }

    private List<Window> getAccessibleWindows() {
        ArrayList<Window> result = new ArrayList<>();
        for (Window window : xServer.windowManager.getWindowsSnapshot()) {
            if (window == xServer.windowManager.rootWindow || !window.attributes.isViewable()) continue;
            if (!window.isInputOutput()) continue;
            if (window.getName().isEmpty() && window.getClassName().isEmpty()) continue;
            result.add(window);
        }
        return result;
    }

    @Override
    public AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId) {
        if (virtualViewId == HOST_ID) {
            AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(hostView);
            info.setClassName(XServerView.class.getName());
            info.setContentDescription("Cây cửa sổ giả lập Windows");
            info.setFocusable(true);
            info.setVisibleToUser(true);
            for (Window window : getAccessibleWindows()) info.addChild(hostView, window.id);
            return info;
        }

        Window window = xServer.windowManager.getWindow(virtualViewId);
        if (window == null || !window.attributes.isViewable()) return null;

        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        info.setSource(hostView, virtualViewId);
        info.setParent(hostView);
        info.setClassName(window.getClassName().isEmpty() ? "android.view.View" : window.getClassName());
        String title = window.getName();
        info.setText(title.isEmpty() ? window.getClassName() : title);
        info.setContentDescription(title.isEmpty() ? window.getClassName() : title);
        info.setFocusable(true);
        info.setClickable(true);
        info.setVisibleToUser(true);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_FOCUS);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_FOCUS);
        info.setBoundsInParent(getAbsoluteBounds(window));
        return info;
    }

    private Rect getAbsoluteBounds(Window window) {
        int x = window.getX();
        int y = window.getY();
        Window parent = window.getParent();
        while (parent != null && parent != xServer.windowManager.rootWindow) {
            x += parent.getX();
            y += parent.getY();
            parent = parent.getParent();
        }
        return new Rect(x, y, x + window.getWidth(), y + window.getHeight());
    }

    @Override
    public boolean performAction(int virtualViewId, int action, Bundle arguments) {
        Window window = xServer.windowManager.getWindow(virtualViewId);
        if (window == null) return false;
        if (action == AccessibilityNodeInfo.ACTION_CLICK) {
            int x = getAbsoluteBounds(window).centerX();
            int y = getAbsoluteBounds(window).centerY();
            xServer.injectPointerMove(x, y);
            xServer.injectPointerButtonPress(Pointer.Button.BUTTON_LEFT);
            xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_LEFT);
            hostView.invalidate();
            return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_FOCUS) {
            hostView.post(() -> hostView.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED));
            return true;
        }
        return action == AccessibilityNodeInfo.ACTION_CLEAR_FOCUS;
    }

    public void invalidateNodes() {
        hostView.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }
}
