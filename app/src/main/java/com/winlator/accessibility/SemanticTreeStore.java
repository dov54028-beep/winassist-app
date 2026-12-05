package com.winlator.accessibility;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SemanticTreeStore {
    private final Map<Long, SemanticNode> nodes = new LinkedHashMap<>();
    private long focusedNodeId = -1;

    public synchronized void replaceSnapshot(List<SemanticNode> snapshot) {
        nodes.clear();
        if (snapshot != null) {
            for (SemanticNode node : snapshot) nodes.put(node.getId(), node);
        }
        if (!nodes.containsKey(focusedNodeId)) focusedNodeId = -1;
    }

    public synchronized SemanticNode get(long id) {
        return nodes.get(id);
    }

    public synchronized List<SemanticNode> getSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(nodes.values()));
    }

    public synchronized List<SemanticNode> getChildren(long parentId) {
        SemanticNode parent = nodes.get(parentId);
        if (parent == null) return Collections.emptyList();
        ArrayList<SemanticNode> result = new ArrayList<>();
        for (Long id : parent.getChildIds()) {
            SemanticNode child = nodes.get(id);
            if (child != null) result.add(child);
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized void setFocusedNodeId(long id) {
        if (nodes.containsKey(id)) focusedNodeId = id;
    }

    public synchronized long getFocusedNodeId() {
        return focusedNodeId;
    }
}
