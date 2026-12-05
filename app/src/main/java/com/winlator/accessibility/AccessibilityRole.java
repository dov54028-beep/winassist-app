package com.winlator.accessibility;

public enum AccessibilityRole {
    WINDOW("android.view.View"),
    BUTTON("android.widget.Button"),
    CHECKBOX("android.widget.CheckBox"),
    EDIT_TEXT("android.widget.EditText"),
    MENU("android.view.Menu"),
    LIST("android.widget.ListView"),
    LIST_ITEM("android.view.View"),
    DIALOG("android.app.Dialog"),
    TEXT("android.widget.TextView"),
    IMAGE("android.widget.ImageView"),
    UNKNOWN("android.view.View");

    private final String androidClassName;

    AccessibilityRole(String androidClassName) {
        this.androidClassName = androidClassName;
    }

    public String getAndroidClassName() {
        return androidClassName;
    }
}
