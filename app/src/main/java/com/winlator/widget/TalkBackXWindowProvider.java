package com.winlator.widget;

import android.graphics.Rect;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import com.winlator.xserver.Pointer;
import com.winlator.xserver.Window;
import com.winlator.xserver.WindowManager;
import com.winlator.xserver.XKeycode;
import com.winlator.xserver.XServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Exposes the X server's mapped windows as virtual Android accessibility nodes.
 * This is a metadata bridge; pixel-only controls remain unavailable until Wine
 * exposes their semantic information.
 */
public class TalkBackXWindowProvider extends AccessibilityNodeProvider {
    private static final int HOST_ID = View.NO_ID;
    private final XServerView hostView;
    private final XServer xServer;
    private int accessibilityFocusedId = View.NO_ID;

    public TalkBackXWindowProvider(XServerView hostView, XServer xServer) {
        this.hostView = hostView;
        this.xServer = xServer;
    }

    private List<Window> getAccessibleWindows() {
        ArrayList<Window> result = new ArrayList<>();
        for (Window window : xServer.windowManager.getWindowsSnapshot()) {
            if (isAccessible(window)) result.add(window);
        }
        Collections.sort(result, Comparator
                .comparingInt((Window window) -> getAbsoluteBounds(window).top)
                .thenComparingInt(window -> getAbsoluteBounds(window).left)
                .thenComparingInt(window -> window.id));
        return result;
    }

    @Override
    public AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId) {
        if (virtualViewId == HOST_ID) {
            AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(hostView);
            info.setClassName(XServerView.class.getName());
            info.setContentDescription("Cây điều khiển giả lập Windows");
            info.setFocusable(true);
            info.setVisibleToUser(true);
            for (Window window : getAccessibleWindows()) {
                Window parent = window.getParent();
                if (parent == null || parent == xServer.windowManager.rootWindow || !isAccessible(parent)) {
                    info.addChild(hostView, window.id);
                }
            }
            return info;
        }

        Window window = xServer.windowManager.getWindow(virtualViewId);
        if (!isAccessible(window)) return null;

        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        info.setSource(hostView, virtualViewId);
        Window parent = window.getParent();
        if (parent != null && parent != xServer.windowManager.rootWindow && isAccessible(parent)) {
            info.setParent(hostView, parent.id);
        }
        else info.setParent(hostView);

        String role = getRole(window);
        String title = window.getName();
        String className = window.getClassName();
        String rawLabel = title.isEmpty() ? (className.isEmpty() ? "Cửa sổ " + window.id : className) : title;
        String label = getRoleLabel(role) + ": " + rawLabel;

        info.setClassName(role);
        info.setText(title.isEmpty() ? label : title);
        info.setContentDescription(label);
        info.setFocusable(true);
        info.setAccessibilityFocused(virtualViewId == accessibilityFocusedId);
        info.setClickable(isClickableRole(role));
        info.setCheckable("android.widget.CheckBox".equals(role));
        info.setEditable("android.widget.EditText".equals(role));
        if (info.isEditable()) info.setInputType(InputType.TYPE_CLASS_TEXT);
        info.setVisibleToUser(true);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_FOCUS);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_FOCUS);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS);
        info.setBoundsInParent(getAbsoluteBounds(window));
        for (Window child : window.getChildren()) {
            if (isAccessible(child)) info.addChild(hostView, child.id);
        }
        return info;
    }

    private boolean isAccessible(Window window) {
        return window != null && window != xServer.windowManager.rootWindow &&
                window.attributes.isViewable() && window.isInputOutput() &&
                (!window.getName().isEmpty() || !window.getClassName().isEmpty());
    }

    private String getRole(Window window) {
        String value = (window.getClassName() + " " + window.getName()).toLowerCase();
        if (value.contains("checkbox") || value.contains("check box")) return "android.widget.CheckBox";
        if (value.contains("edit") || value.contains("text")) return "android.widget.EditText";
        if (value.contains("button") || value.contains("btn")) return "android.widget.Button";
        if (value.contains("menu") || value.contains("popup")) return "android.view.Menu";
        if (value.contains("list")) return "android.widget.ListView";
        if (value.contains("dialog")) return "android.app.Dialog";
        return "android.view.View";
    }

    private String getRoleLabel(String role) {
        if ("android.widget.Button".equals(role)) return "Nút";
        if ("android.widget.CheckBox".equals(role)) return "Hộp kiểm";
        if ("android.widget.EditText".equals(role)) return "Trường nhập";
        if ("android.view.Menu".equals(role)) return "Menu";
        if ("android.widget.ListView".equals(role)) return "Danh sách";
        if ("android.app.Dialog".equals(role)) return "Hộp thoại";
        return "Cửa sổ";
    }

    private boolean isClickableRole(String role) {
        return "android.widget.Button".equals(role) || "android.widget.CheckBox".equals(role) ||
                "android.view.Menu".equals(role) || "android.view.View".equals(role);
    }

    private boolean isControlRole(String role) {
        return "android.widget.Button".equals(role) || "android.widget.CheckBox".equals(role) ||
                "android.view.Menu".equals(role);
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
        if (!isAccessible(window)) return false;

        if (action == AccessibilityNodeInfo.ACTION_CLICK && isClickableRole(getRole(window))) {
            xServer.windowManager.setFocus(window, WindowManager.FocusRevertTo.NONE);
            if (isControlRole(getRole(window))) {
                xServer.injectKeyPress(XKeycode.KEY_ENTER);
                xServer.injectKeyRelease(XKeycode.KEY_ENTER);
            }
            else {
                int x = getAbsoluteBounds(window).centerX();
                int y = getAbsoluteBounds(window).centerY();
                xServer.injectPointerMove(x, y);
                xServer.injectPointerButtonPress(Pointer.Button.BUTTON_LEFT);
                xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_LEFT);
            }
            hostView.invalidate();
            return true;
        }

        if (action == AccessibilityNodeInfo.ACTION_FOCUS ||
                action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) {
            xServer.windowManager.setFocus(window, WindowManager.FocusRevertTo.NONE);
            accessibilityFocusedId = virtualViewId;
            hostView.post(() -> hostView.sendTalkBackAccessibilityEvent(virtualViewId,
                    AccessibilityEvent.TYPE_VIEW_FOCUSED));
            hostView.post(() -> hostView.sendTalkBackAccessibilityEvent(virtualViewId,
                    AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED));
            return true;
        }

        if (action == AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS && accessibilityFocusedId == virtualViewId) {
            accessibilityFocusedId = View.NO_ID;
            hostView.post(() -> hostView.sendTalkBackAccessibilityEvent(virtualViewId,
                    AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED));
            return true;
        }
        return action == AccessibilityNodeInfo.ACTION_CLEAR_FOCUS;
    }

    public void invalidateNodes() {
        hostView.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }
}
