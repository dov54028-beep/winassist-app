package com.winlator.accessibility;

import android.graphics.Rect;

import com.winlator.xserver.Window;
import com.winlator.xserver.XServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Converts the XServer window tree into an Android accessibility semantic tree.
 *
 * This bridge intentionally uses only metadata already present in X11
 * (WM_NAME/WM_CLASS, geometry and mapped/input state). It does not claim that
 * a pixel-only Wine control is a real button until Wine/XServer exposes enough
 * metadata to classify it.
 */
public final class XWindowSemanticSource {
    private final XServer xServer;

    public XWindowSemanticSource(XServer xServer) {
        this.xServer = xServer;
    }

    public List<SemanticNode> snapshot() {
        ArrayList<Window> windows = xServer.windowManager.getWindowsSnapshot();
        ArrayList<Window> visible = new ArrayList<>();
        Set<Integer> visibleIds = new HashSet<>();
        for (Window window : windows) {
            if (isVisibleSemanticWindow(window)) {
                visible.add(window);
                visibleIds.add(window.id);
            }
        }

        Map<Integer, Long> parentIds = new HashMap<>();
        Map<Integer, ArrayList<Long>> children = new HashMap<>();
        for (Window window : visible) {
            long parentId = nearestVisibleParentId(window, visibleIds);
            parentIds.put(window.id, parentId);
            if (parentId >= 0) {
                children.computeIfAbsent((int)parentId, ignored -> new ArrayList<>()).add((long)window.id);
            }
        }

        ArrayList<SemanticNode> nodes = new ArrayList<>();
        for (Window window : visible) {
            String title = safe(window.getName());
            String className = safe(window.getClassName());
            AccessibilityRole role = getRole(className, title);
            String label = getLabel(role, title, className, window.id);
            int actions = SemanticAction.FOCUS | SemanticAction.ACTIVATE;
            ArrayList<Long> childIds = children.getOrDefault(window.id, new ArrayList<>());
            childIds.sort(Long::compareTo);
            nodes.add(new SemanticNode(window.id, parentIds.get(window.id), role, label,
                    title, getAbsoluteBounds(window), actions, window.attributes.isEnabled(),
                    xServer.windowManager.getFocusedWindow() == window, childIds));
        }

        nodes.sort(Comparator.comparingInt((SemanticNode node) -> node.getBounds().top)
                .thenComparingInt(node -> node.getBounds().left)
                .thenComparingLong(SemanticNode::getId));
        return Collections.unmodifiableList(nodes);
    }

    private boolean isVisibleSemanticWindow(Window window) {
        if (window == null || window == xServer.windowManager.rootWindow) return false;
        try {
            return window.attributes.isViewable() && window.isInputOutput()
                    && (!safe(window.getName()).isEmpty() || !safe(window.getClassName()).isEmpty());
        }
        catch (RuntimeException ignored) {
            return false;
        }
    }

    private long nearestVisibleParentId(Window window, Set<Integer> visibleIds) {
        Window parent = window.getParent();
        while (parent != null && parent != xServer.windowManager.rootWindow) {
            if (visibleIds.contains(parent.id)) return parent.id;
            parent = parent.getParent();
        }
        return -1;
    }

    private AccessibilityRole getRole(String className, String title) {
        String value = (className + " " + title).toLowerCase();
        if (value.contains("checkbox") || value.contains("check box")) return AccessibilityRole.CHECKBOX;
        if (value.contains("button") || value.contains("btn")) return AccessibilityRole.BUTTON;
        if (value.contains("edit") || value.contains("text") || value.contains("entry")) return AccessibilityRole.EDIT_TEXT;
        if (value.contains("menu") || value.contains("popup") || value.contains("toolbar")) return AccessibilityRole.MENU;
        if (value.contains("list") || value.contains("tree") || value.contains("view")) return AccessibilityRole.LIST;
        if (value.contains("dialog") || value.contains("messagebox")) return AccessibilityRole.DIALOG;
        if (value.contains("static") || value.contains("label")) return AccessibilityRole.TEXT;
        return AccessibilityRole.WINDOW;
    }

    private String getLabel(AccessibilityRole role, String title, String className, int id) {
        if (!title.isEmpty()) return title;
        if (!className.isEmpty()) return role.getDisplayName() + " " + className;
        return role.getDisplayName() + " " + id;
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
        return new Rect(x, y, x + Math.max(1, window.getWidth()), y + Math.max(1, window.getHeight()));
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
