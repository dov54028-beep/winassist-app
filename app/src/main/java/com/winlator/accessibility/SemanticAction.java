package com.winlator.accessibility;

public final class SemanticAction {
    public static final int FOCUS = 1;
    public static final int ACTIVATE = 1 << 1;
    public static final int SET_TEXT = 1 << 2;
    public static final int SCROLL_FORWARD = 1 << 3;
    public static final int SCROLL_BACKWARD = 1 << 4;

    private SemanticAction() {}
}
