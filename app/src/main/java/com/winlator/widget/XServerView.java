package com.winlator.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;

import androidx.core.view.ViewCompat;

import com.winlator.accessibility.AccessibilityRole;
import com.winlator.accessibility.SemanticAction;
import com.winlator.accessibility.SemanticActionDispatcher;
import com.winlator.accessibility.SemanticExploreByTouchHelper;
import com.winlator.accessibility.SemanticNode;
import com.winlator.accessibility.SemanticTreeStore;
import com.winlator.accessibility.XWindowSemanticSource;
import com.winlator.renderer.GLRenderer;
import com.winlator.xserver.Pointer;
import com.winlator.xserver.WindowManager;
import com.winlator.xserver.XKeycode;
import com.winlator.xserver.XServer;

import java.util.List;

@SuppressLint("ViewConstructor")
public class XServerView extends GLSurfaceView {
    private final GLRenderer renderer;
    private final SemanticTreeStore semanticStore;
    private final XWindowSemanticSource semanticSource;
    private final SemanticExploreByTouchHelper semanticHelper;
    private final XServer xServer;
    private boolean semanticRefreshPending;

    public XServerView(Context context, XServer xServer) {
        super(context);
        this.xServer = xServer;
        setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 8, 0, 0);
        setPreserveEGLContextOnPause(true);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription("Vùng giả lập Windows");

        semanticStore = new SemanticTreeStore();
        semanticSource = new XWindowSemanticSource(xServer);
        semanticHelper = new SemanticExploreByTouchHelper(this, semanticStore, new SemanticActionDispatcher() {
            @Override
            public boolean dispatch(SemanticNode node, int action, Bundle arguments) {
                return dispatchSemanticAction(node, action, arguments);
            }
        });
        ViewCompat.setAccessibilityDelegate(this, semanticHelper);

        renderer = new GLRenderer(this, xServer);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        refreshSemanticTreeOnUiThread();
    }

    private boolean dispatchSemanticAction(SemanticNode node, int action, Bundle arguments) {
        if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS ||
                action == android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS) {
            semanticStore.setFocusedNodeId(node.getId());
            com.winlator.xserver.Window window = xServer.windowManager.getWindow((int)node.getId());
            if (window != null) xServer.windowManager.setFocus(window, WindowManager.FocusRevertTo.NONE);
            return true;
        }
        if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK &&
                (node.getActions() & SemanticAction.ACTIVATE) != 0) {
            com.winlator.xserver.Window window = xServer.windowManager.getWindow((int)node.getId());
            if (window == null) return false;
            xServer.windowManager.setFocus(window, WindowManager.FocusRevertTo.NONE);
            if (node.getRole() == AccessibilityRole.BUTTON || node.getRole() == AccessibilityRole.CHECKBOX ||
                    node.getRole() == AccessibilityRole.MENU) {
                xServer.injectKeyPress(XKeycode.KEY_ENTER);
                xServer.injectKeyRelease(XKeycode.KEY_ENTER);
            }
            else {
                Rect bounds = node.getBounds();
                xServer.injectPointerMove(bounds.centerX(), bounds.centerY());
                xServer.injectPointerButtonPress(Pointer.Button.BUTTON_LEFT);
                xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_LEFT);
            }
            return true;
        }
        return false;
    }

    public GLRenderer getRenderer() {
        return renderer;
    }

    public void refreshSemanticTree() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            refreshSemanticTreeOnUiThread();
        }
        else {
            post(this::refreshSemanticTreeOnUiThread);
        }
    }

    public void invalidateTalkBackNodes() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            refreshSemanticTreeOnUiThread();
        }
        else if (!semanticRefreshPending) {
            semanticRefreshPending = true;
            post(() -> {
                semanticRefreshPending = false;
                refreshSemanticTreeOnUiThread();
            });
        }
    }

    public void sendTalkBackContentChanged() {
        post(() -> {
            refreshSemanticTreeOnUiThread();
            AccessibilityEvent event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            event.setContentChangeTypes(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE);
            event.setSource(this);
            if (getParent() != null) getParent().requestSendAccessibilityEvent(this, event);
            event.recycle();
        });
    }

    public void sendTalkBackAccessibilityEvent(int virtualViewId, int eventType) {
        post(() -> {
            AccessibilityEvent event = AccessibilityEvent.obtain(eventType);
            event.setSource(this, virtualViewId);
            if (getParent() != null) getParent().requestSendAccessibilityEvent(this, event);
            event.recycle();
        });
    }

    private void refreshSemanticTreeOnUiThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) return;
        try {
            List<SemanticNode> snapshot = semanticSource.snapshot();
            semanticHelper.updateSnapshot(snapshot);
        }
        catch (RuntimeException ignored) {
            // XServer may change its window tree while an EXE starts or exits.
            // Keep the last valid accessibility snapshot instead of crashing the host.
        }
    }
}
