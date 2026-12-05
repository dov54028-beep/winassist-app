package com.winlator.accessibility;

import android.graphics.Rect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SemanticNode {
    private final long id;
    private final long parentId;
    private final AccessibilityRole role;
    private final String name;
    private final String text;
    private final Rect bounds;
    private final int actions;
    private final boolean enabled;
    private final boolean focused;
    private final List<Long> childIds;

    public SemanticNode(long id, long parentId, AccessibilityRole role, String name, String text,
                        Rect bounds, int actions, boolean enabled, boolean focused, List<Long> childIds) {
        this.id = id;
        this.parentId = parentId;
        this.role = role == null ? AccessibilityRole.UNKNOWN : role;
        this.name = name == null ? "" : name;
        this.text = text == null ? "" : text;
        this.bounds = bounds == null ? new Rect() : new Rect(bounds);
        this.actions = actions;
        this.enabled = enabled;
        this.focused = focused;
        this.childIds = Collections.unmodifiableList(new ArrayList<>(childIds == null ? Collections.emptyList() : childIds));
    }

    public long getId() { return id; }
    public long getParentId() { return parentId; }
    public AccessibilityRole getRole() { return role; }
    public String getName() { return name; }
    public String getText() { return text; }
    public Rect getBounds() { return new Rect(bounds); }
    public int getActions() { return actions; }
    public boolean isEnabled() { return enabled; }
    public boolean isFocused() { return focused; }
    public List<Long> getChildIds() { return childIds; }
}
