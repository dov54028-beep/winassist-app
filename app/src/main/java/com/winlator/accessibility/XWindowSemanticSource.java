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

/** Converts meaningful XServer windows into the Android TalkBack virtual tree. */
public final class XWindowSemanticSource {
    private final XServer xServer;

    public XWindowSemanticSource(XServer xServer) {
        this.xServer = xServer;
    }

    public List<SemanticNode> snapshot() {
        ArrayList<Window> allWindows = xServer.windowManager.getWindowsSnapshot();
        ArrayList<Window> candidates = new ArrayList<>();
        Map<Integer, AccessibilityRole> roles = new HashMap<>();
        Map<Integer, String> titles = new HashMap<>();
        Map<Integer, String> classes = new HashMap<>();

        for (Window window : allWindows) {
            if (!isVisibleWindow(window)) continue;
            String title = safe(window.getName());
            String className = safe(window.getClassName());
            AccessibilityRole role = getRole(className, title);
            if (isExposed(window, role, title)) {
                candidates.add(window);
                roles.put(window.id, role);
                titles.put(window.id, title);
                classes.put(window.id, className);
            }
        }

        Set<Integer> exposedIds = new HashSet<>();
        for (Window window : candidates) exposedIds.add(window.id);
        Map<Integer, Long> parentIds = new HashMap<>();
        Map<Integer, ArrayList<Long>> children = new HashMap<>();
        for (Window window : candidates) {
            long parentId = nearestExposedParentId(window, exposedIds);
            parentIds.put(window.id, parentId);
            if (parentId >= 0) {
                children.computeIfAbsent((int) parentId, ignored -> new ArrayList<>()).add((long) window.id);
            }
        }

        ArrayList<SemanticNode> nodes = new ArrayList<>();
        for (Window window : candidates) {
            AccessibilityRole role = roles.get(window.id);
            String title = titles.get(window.id);
            String className = classes.get(window.id);
            String label = getLabel(window, role, title, className);
            ArrayList<Long> childIds = children.getOrDefault(window.id, new ArrayList<>());
            childIds.sort(Long::compareTo);
            int actions = SemanticAction.FOCUS | SemanticAction.ACTIVATE;
            nodes.add(new SemanticNode(window.id, parentIds.get(window.id), role, label, title,
                    getAbsoluteBounds(window), actions, window.attributes.isEnabled(),
                    xServer.windowManager.getFocusedWindow() == window, childIds));
        }

        nodes.sort(Comparator.comparingInt((SemanticNode node) -> node.getBounds().top)
                .thenComparingInt(node -> node.getBounds().left)
                .thenComparingLong(SemanticNode::getId));
        return Collections.unmodifiableList(nodes);
    }

    private boolean isVisibleWindow(Window window) {
        if (window == null || window == xServer.windowManager.rootWindow) return false;
        try {
            return window.attributes.isViewable() && window.isInputOutput()
                    && (!safe(window.getName()).isEmpty() || !safe(window.getClassName()).isEmpty());
        }
        catch (RuntimeException ignored) {
            return false;
        }
    }

    /** Hides implementation subwindows that have no control meaning of their own. */
    private boolean isExposed(Window window, AccessibilityRole role, String title) {
        if (role != AccessibilityRole.WINDOW) return true;
        if (isDesktopWindow(window)) return true;
        // A generic top-level window with a real title is useful context. Generic
        // child windows are implementation details and must not flood TalkBack.
        Window parent = window.getParent();
        boolean topLevel = parent == null || parent == xServer.windowManager.rootWindow;
        return topLevel && !title.isEmpty();
    }

    private long nearestExposedParentId(Window window, Set<Integer> exposedIds) {
        Window parent = window.getParent();
        while (parent != null && parent != xServer.windowManager.rootWindow) {
            if (exposedIds.contains(parent.id)) return parent.id;
            parent = parent.getParent();
        }
        return -1;
    }

    private AccessibilityRole getRole(String className, String title) {
        String value = (className + " " + title).toLowerCase();
        if (value.matches(".*\\.(exe|com|bat|msi)(\\s|$).*")) return AccessibilityRole.LIST_ITEM;
        if (value.contains("checkbox") || value.contains("check box")) return AccessibilityRole.CHECKBOX;
        if (value.contains("button") || value.contains("btn")) return AccessibilityRole.BUTTON;
        if (value.contains("edit") || value.contains("text") || value.contains("entry")) return AccessibilityRole.EDIT_TEXT;
        if (value.contains("menu") || value.contains("popup") || value.contains("toolbar")) return AccessibilityRole.MENU;
        if (value.contains("list") || value.contains("tree") || value.contains("view")) return AccessibilityRole.LIST;
        if (value.contains("dialog") || value.contains("messagebox")) return AccessibilityRole.DIALOG;
        if (value.contains("static") || value.contains("label")) return AccessibilityRole.TEXT;
        return AccessibilityRole.WINDOW;
    }

    private String getLabel(Window window, AccessibilityRole role, String title, String className) {
        if (isDesktopWindow(window)) return "Màn hình desktop";
        if (!title.isEmpty()) return title;
        if (!className.isEmpty()) return role.getDisplayName() + " " + className;
        return role.getDisplayName() + " " + window.id;
    }

    private boolean isDesktopWindow(Window window) {
        try {
            return window.isDesktopWindow() || "explorer.exe".equalsIgnoreCase(safe(window.getClassName()));
        }
        catch (RuntimeException ignored) {
            return false;
        }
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
