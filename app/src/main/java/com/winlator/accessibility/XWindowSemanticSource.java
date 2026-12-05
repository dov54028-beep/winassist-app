package com.winlator.accessibility;

import android.graphics.Rect;

import com.winlator.xserver.Window;
import com.winlator.xserver.XServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class XWindowSemanticSource {
    private final XServer xServer;

    public XWindowSemanticSource(XServer xServer) {
        this.xServer = xServer;
    }

    public List<SemanticNode> snapshot() {
        ArrayList<SemanticNode> nodes = new ArrayList<>();
        for (Window window : xServer.windowManager.getWindowsSnapshot()) {
            if (!isVisibleSemanticWindow(window)) continue;
            ArrayList<Long> childIds = new ArrayList<>();
            for (Window child : window.getChildren()) {
                if (isVisibleSemanticWindow(child)) childIds.add((long)child.id);
            }
            String title = window.getName();
            String className = window.getClassName();
            String name = title.isEmpty() ? className : title;
            AccessibilityRole role = getRole(className, title);
            int actions = SemanticAction.FOCUS;
            if (role == AccessibilityRole.BUTTON || role == AccessibilityRole.CHECKBOX ||
                    role == AccessibilityRole.MENU || role == AccessibilityRole.WINDOW) {
                actions |= SemanticAction.ACTIVATE;
            }
            nodes.add(new SemanticNode(window.id, getParentId(window), role, name, title,
                    getAbsoluteBounds(window), actions, window.attributes.isEnabled(), false, childIds));
        }
        return Collections.unmodifiableList(nodes);
    }

    private boolean isVisibleSemanticWindow(Window window) {
        return window != null && window != xServer.windowManager.rootWindow &&
                window.attributes.isViewable() && window.isInputOutput() &&
                (!window.getName().isEmpty() || !window.getClassName().isEmpty());
    }

    private long getParentId(Window window) {
        Window parent = window.getParent();
        return parent == null || parent == xServer.windowManager.rootWindow ? -1 : parent.id;
    }

    private AccessibilityRole getRole(String className, String title) {
        String value = (className + " " + title).toLowerCase();
        if (value.contains("checkbox") || value.contains("check box")) return AccessibilityRole.CHECKBOX;
        if (value.contains("edit") || value.contains("text")) return AccessibilityRole.EDIT_TEXT;
        if (value.contains("button") || value.contains("btn")) return AccessibilityRole.BUTTON;
        if (value.contains("menu") || value.contains("popup")) return AccessibilityRole.MENU;
        if (value.contains("list")) return AccessibilityRole.LIST;
        if (value.contains("dialog")) return AccessibilityRole.DIALOG;
        return AccessibilityRole.WINDOW;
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
}
