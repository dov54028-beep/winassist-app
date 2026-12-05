package com.winlator.accessibility;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.customview.widget.ExploreByTouchHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SemanticExploreByTouchHelper extends ExploreByTouchHelper {
    private final View host;
    private final SemanticTreeStore store;
    private final SemanticActionDispatcher dispatcher;
    private final Map<Long, Integer> virtualIds = new HashMap<>();
    private final Map<Integer, Long> nodeIds = new HashMap<>();
    private int nextVirtualId = 1;

    public SemanticExploreByTouchHelper(View host, SemanticTreeStore store, SemanticActionDispatcher dispatcher) {
        super(host);
        this.host = host;
        this.store = store;
        this.dispatcher = dispatcher;
    }

    public void updateSnapshot(List<SemanticNode> snapshot) {
        store.replaceSnapshot(snapshot);
        for (SemanticNode node : snapshot) idFor(node.getId());
        invalidateRoot();
        for (SemanticNode node : snapshot) invalidateVirtualView(idFor(node.getId()));
    }

    private int idFor(long nodeId) {
        Integer id = virtualIds.get(nodeId);
        if (id == null) {
            id = nextVirtualId++;
            virtualIds.put(nodeId, id);
            nodeIds.put(id, nodeId);
        }
        return id;
    }

    private SemanticNode nodeFor(int virtualViewId) {
        Long nodeId = nodeIds.get(virtualViewId);
        return nodeId == null ? null : store.get(nodeId);
    }

    @Override
    protected int getVirtualViewAt(float x, float y) {
        for (SemanticNode node : store.getSnapshot()) {
            if (node.getBounds().contains((int)x, (int)y)) return idFor(node.getId());
        }
        return ExploreByTouchHelper.INVALID_ID;
    }

    @Override
    protected void getVisibleVirtualViews(@NonNull List<Integer> virtualViewIds) {
        for (SemanticNode node : store.getSnapshot()) {
            if (node.getParentId() < 0) virtualViewIds.add(idFor(node.getId()));
        }
    }

    @Override
    protected void onPopulateNodeForVirtualView(int virtualViewId, @NonNull AccessibilityNodeInfoCompat info) {
        SemanticNode node = nodeFor(virtualViewId);
        if (node == null) return;
        String label = node.getName().isEmpty() ? node.getRole().getDisplayName() : node.getName();
        info.setClassName(node.getRole().getAndroidClassName());
        info.setText(node.getText().isEmpty() ? label : node.getText());
        info.setContentDescription(node.getRole().getDisplayName() + ": " + label);
        info.setBoundsInParent(node.getBounds());
        info.setEnabled(node.isEnabled());
        info.setFocusable(true);
        info.setVisibleToUser(true);
        if ((node.getActions() & SemanticAction.ACTIVATE) != 0) {
            info.setClickable(true);
            info.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK);
        }
        if ((node.getActions() & SemanticAction.SET_TEXT) != 0) {
            info.setEditable(true);
            info.addAction(AccessibilityNodeInfoCompat.ACTION_SET_TEXT);
        }
        for (Long childId : node.getChildIds()) {
            if (store.get(childId) != null) info.addChild(host, idFor(childId));
        }
    }

    @Override
    protected void onPopulateEventForVirtualView(int virtualViewId, @NonNull android.view.accessibility.AccessibilityEvent event) {
        SemanticNode node = nodeFor(virtualViewId);
        if (node != null && !node.getName().isEmpty()) event.getText().add(node.getName());
    }

    @Override
    protected boolean onPerformActionForVirtualView(int virtualViewId, int action, Bundle arguments) {
        SemanticNode node = nodeFor(virtualViewId);
        return node != null && dispatcher != null && dispatcher.dispatch(node, action, arguments);
    }
}
