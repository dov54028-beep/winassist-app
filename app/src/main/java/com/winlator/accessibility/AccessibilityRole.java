package com.winlator.accessibility;

public enum AccessibilityRole {
    WINDOW("android.view.View", "Cửa sổ"),
    DESKTOP("android.view.View", "Màn hình desktop"),
    BUTTON("android.widget.Button", "Nút"),
    CHECKBOX("android.widget.CheckBox", "Hộp kiểm"),
    EDIT_TEXT("android.widget.EditText", "Ô nhập"),
    MENU("android.view.Menu", "Menu"),
    LIST("android.widget.ListView", "Danh sách"),
    LIST_ITEM("android.view.View", "Mục danh sách"),
    DIALOG("android.app.Dialog", "Hộp thoại"),
    TEXT("android.widget.TextView", "Văn bản"),
    IMAGE("android.widget.ImageView", "Hình ảnh"),
    UNKNOWN("android.view.View", "Mục giao diện");

    private final String androidClassName;
    private final String displayName;

    AccessibilityRole(String androidClassName, String displayName) {
        this.androidClassName = androidClassName;
        this.displayName = displayName;
    }

    public String getAndroidClassName() {
        return androidClassName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
