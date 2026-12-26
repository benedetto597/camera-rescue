package com.s23plus.camera;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Barra inferior de tres secciones (Inicio, Camara, Ajustes) sin dependencias externas.
 */
public final class BottomNavView extends LinearLayout {

    public enum Section {
        HOME,
        CAMERA,
        SETTINGS
    }

    private static final String STATE_SELECTED = "Seleccionada";
    private static final String TAB_WIDGET_CLASS_NAME = "android.widget.TabWidget";
    private static final String TAB_CLASS_NAME = "android.app.ActionBar$Tab";
    private static final float LOCKED_ALPHA = 0.4f;

    private final Map<Section, TabItem> tabs = new EnumMap<>(Section.class);
    private Section selectedSection = Section.HOME;
    private Consumer<Section> listener;
    private boolean locked = false;

    public BottomNavView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(UiKit.BG);
        setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        addView(UiKit.divider(context));

        LinearLayout itemsRow = new LinearLayout(context);
        itemsRow.setOrientation(HORIZONTAL);
        itemsRow.setGravity(Gravity.CENTER_VERTICAL);
        itemsRow.setMinimumHeight(UiKit.dp(context, 64));
        itemsRow.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(TAB_WIDGET_CLASS_NAME);
                info.setCollectionInfo(buildCollectionInfo(Section.values().length));
            }
        });
        addView(itemsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        addTab(context, itemsRow, Section.HOME, R.drawable.ic_ui_home, "Inicio", 0);
        addTab(context, itemsRow, Section.CAMERA, R.drawable.ic_ui_camera, "C\u00e1mara", 1);
        addTab(context, itemsRow, Section.SETTINGS, R.drawable.ic_ui_settings, "Ajustes", 2);

        UiKit.applyInsets(this, false, true);
        updateVisualState();
    }

    public void setSelected(Section section) {
        selectedSection = (section != null) ? section : Section.HOME;
        updateVisualState();
    }

    public Section getSelected() {
        return selectedSection;
    }

    public void setOnSectionSelected(Consumer<Section> listener) {
        this.listener = listener;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
        setAlpha(locked ? LOCKED_ALPHA : 1.0f);
        for (TabItem tab : tabs.values()) {
            tab.root.setEnabled(!locked);
            tab.root.setClickable(!locked);
        }
    }

    private void addTab(
            Context context,
            LinearLayout parent,
            Section section,
            int iconRes,
            String label,
            int index
    ) {
        LinearLayout item = new LinearLayout(context);
        item.setOrientation(VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(UiKit.dp(context, 64));
        item.setPadding(UiKit.dp(context, 4), UiKit.dp(context, 8), UiKit.dp(context, 4), UiKit.dp(context, 8));
        item.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 12f));
        item.setClickable(true);
        item.setFocusable(true);
        item.setContentDescription(label);
        item.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                boolean isSelected = host.isSelected();
                info.setClassName(TAB_CLASS_NAME);
                info.setSelected(isSelected);
                info.setEnabled(!locked);
                info.setClickable(!locked);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    info.setStateDescription(isSelected ? STATE_SELECTED : null);
                }
                info.setCollectionItemInfo(buildCollectionItemInfo(index, isSelected));
            }
        });

        FrameLayout pill = new FrameLayout(context);
        pill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                UiKit.dp(context, 56),
                UiKit.dp(context, 28));
        item.addView(pill, pillLp);

        ImageView iconView = new ImageView(context);
        iconView.setImageResource(iconRes);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pill.addView(iconView, new FrameLayout.LayoutParams(
                UiKit.dp(context, 22),
                UiKit.dp(context, 22),
                Gravity.CENTER));

        TextView labelView = UiKit.text(context, label, 12f, UiKit.MUTED, false);
        labelView.setGravity(Gravity.CENTER);
        labelView.setMaxLines(2);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = UiKit.dp(context, 4);
        item.addView(labelView, labelLp);

        item.setOnClickListener(v -> {
            if (locked) {
                return;
            }
            setSelected(section);
            if (listener != null) {
                listener.accept(section);
            }
        });

        LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f);
        parent.addView(item, itemLp);
        tabs.put(section, new TabItem(item, pill, iconView, labelView));
    }

    private void updateVisualState() {
        for (Map.Entry<Section, TabItem> entry : tabs.entrySet()) {
            boolean isSelected = (entry.getKey() == selectedSection);
            TabItem tab = entry.getValue();

            tab.root.setSelected(isSelected);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                tab.root.setStateDescription(isSelected ? STATE_SELECTED : null);
            }

            if (isSelected) {
                tab.pill.setBackground(UiKit.rounded(getContext(), UiKit.BLUE_SOFT, 14f));
                tab.icon.setImageTintList(ColorStateList.valueOf(UiKit.BLUE_TEXT));
                tab.label.setTextColor(UiKit.TEXT);
                tab.label.setTypeface(UiKit.TYPEFACE_BOLD);
            } else {
                tab.pill.setBackground(null);
                tab.icon.setImageTintList(ColorStateList.valueOf(UiKit.MUTED));
                tab.label.setTextColor(UiKit.MUTED);
                tab.label.setTypeface(UiKit.TYPEFACE_REGULAR);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static AccessibilityNodeInfo.CollectionInfo buildCollectionInfo(int columnCount) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new AccessibilityNodeInfo.CollectionInfo(
                    1,
                    columnCount,
                    false,
                    AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_SINGLE);
        }
        return AccessibilityNodeInfo.CollectionInfo.obtain(
                1,
                columnCount,
                false,
                AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_SINGLE);
    }

    @SuppressWarnings("deprecation")
    private static AccessibilityNodeInfo.CollectionItemInfo buildCollectionItemInfo(
            int columnIndex,
            boolean selected
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new AccessibilityNodeInfo.CollectionItemInfo.Builder()
                    .setRowIndex(0)
                    .setRowSpan(1)
                    .setColumnIndex(columnIndex)
                    .setColumnSpan(1)
                    .setHeading(false)
                    .setSelected(selected)
                    .build();
        }
        return AccessibilityNodeInfo.CollectionItemInfo.obtain(
                0,
                1,
                columnIndex,
                1,
                false,
                selected);
    }

    private static final class TabItem {
        final LinearLayout root;
        final FrameLayout pill;
        final ImageView icon;
        final TextView label;

        TabItem(LinearLayout root, FrameLayout pill, ImageView icon, TextView label) {
            this.root = root;
            this.pill = pill;
            this.icon = icon;
            this.label = label;
        }
    }
}
