package com.s23plus.camera;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Piezas visuales, paleta BSCode y utilidades de accesibilidad e insets para Rescue Cam.
 */
public final class UiKit {

    public static final int BG = 0xFF0D1117;
    public static final int SURFACE = 0xFF161B22;
    public static final int RAISED = 0xFF1C232C;
    public static final int LINE = 0xFF30363D;
    public static final int TEXT = 0xFFE6EDF3;
    public static final int MUTED = 0xFF9AA4AF;
    public static final int BLUE = 0xFF1F6FEB;
    public static final int BLUE_TEXT = 0xFF8BB8FA;
    public static final int BLUE_SOFT = 0xFF132A4D;
    public static final int GREEN = 0xFF3FB950;
    public static final int GREEN_SOFT = 0xFF12301B;
    public static final int ORANGE = 0xFFF0883E;
    public static final int ORANGE_SOFT = 0xFF3A2415;
    public static final int RED = 0xFFF85149;

    static final int RIPPLE_COLOR = 0x33FFFFFF;
    static final Typeface TYPEFACE_REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface TYPEFACE_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface TYPEFACE_BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    private static final float DISABLED_ALPHA = 0.55f;
    private static final float LARGE_TEXT_SCALE = 1.3f;

    private static final Object TAG_BUTTON_LABEL = new Object();
    private static final Object TAG_ROW_TITLE = new Object();
    private static final Object TAG_ROW_HELP = new Object();

    private static final View.AccessibilityDelegate BUTTON_DELEGATE = new View.AccessibilityDelegate() {
        @Override
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(Button.class.getName());
        }
    };

    public enum Tone {
        BLUE(UiKit.BLUE_TEXT, UiKit.BLUE_SOFT),
        GREEN(UiKit.GREEN, UiKit.GREEN_SOFT),
        ORANGE(UiKit.ORANGE, UiKit.ORANGE_SOFT);

        public final int fg;
        public final int bg;

        Tone(int fg, int bg) {
            this.fg = fg;
            this.bg = bg;
        }
    }

    private UiKit() {
    }

    public static int dp(Context context, int value) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    public static TextView text(Context context, CharSequence value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setTypeface(bold ? TYPEFACE_BOLD : TYPEFACE_REGULAR);
        return view;
    }

    public static TextView title(Context context, CharSequence value) {
        TextView view = text(context, value, 27f, TEXT, true);
        view.setLineSpacing(dp(context, 2), 1.0f);
        view.setAccessibilityHeading(true);
        return view;
    }

    public static TextView sectionTitle(Context context, CharSequence value) {
        TextView view = text(context, value, 14f, MUTED, false);
        view.setTypeface(TYPEFACE_MEDIUM);
        view.setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 8));
        view.setAccessibilityHeading(true);
        return view;
    }

    public static LinearLayout primaryButton(Context context, int iconRes, String label) {
        return createActionButton(
                context,
                iconRes,
                label,
                60,
                16f,
                20,
                14,
                16f,
                BLUE,
                0,
                Color.WHITE,
                Color.WHITE
        );
    }

    public static LinearLayout secondaryButton(Context context, int iconRes, String label) {
        return createActionButton(
                context,
                iconRes,
                label,
                54,
                14f,
                18,
                12,
                15f,
                RAISED,
                LINE,
                TEXT,
                TEXT
        );
    }

    public static void setButtonText(View button, String text) {
        if (button == null) {
            return;
        }
        String safe = (text != null) ? text : "";
        button.setContentDescription(safe);
        if (button instanceof TextView) {
            ((TextView) button).setText(safe);
            return;
        }
        TextView labelView = findTaggedTextView(button, TAG_BUTTON_LABEL);
        if (labelView != null) {
            labelView.setText(safe);
        }
    }

    public static void setButtonEnabled(View button, boolean enabled) {
        if (button == null) {
            return;
        }
        button.setEnabled(enabled);
        button.setClickable(enabled);
        button.setAlpha(enabled ? 1.0f : DISABLED_ALPHA);
    }

    public static LinearLayout group(Context context) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackground(roundedWithStroke(context, SURFACE, LINE, 1f, 16f));
        container.setClipToOutline(true);
        container.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return container;
    }

    public static LinearLayout row(
            Context context,
            int iconRes,
            Tone tone,
            String title,
            String help,
            View.OnClickListener onClick
    ) {
        Tone resolvedTone = (tone != null) ? tone : Tone.BLUE;
        String safeTitle = (title != null) ? title : "";
        String safeHelp = (help != null) ? help : "";

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context, 60));
        row.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));
        row.setBackground(ripple(context, Color.TRANSPARENT, 0, 0f));
        row.setClickable(true);
        row.setFocusable(true);
        if (onClick != null) {
            row.setOnClickListener(onClick);
        }
        row.setContentDescription(buildRowDescription(safeTitle, safeHelp));
        row.setAccessibilityDelegate(BUTTON_DELEGATE);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        if (iconRes != 0) {
            FrameLayout iconBox = new FrameLayout(context);
            iconBox.setBackground(rounded(context, resolvedTone.bg, 12f));
            iconBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                    dp(context, 40),
                    dp(context, 40));
            boxLp.setMarginEnd(dp(context, 14));
            iconBox.setLayoutParams(boxLp);

            ImageView iconView = new ImageView(context);
            iconView.setImageResource(iconRes);
            iconView.setImageTintList(ColorStateList.valueOf(resolvedTone.fg));
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                    dp(context, 22),
                    dp(context, 22),
                    Gravity.CENTER);
            iconBox.addView(iconView, iconLp);
            row.addView(iconBox);
        }

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f));

        TextView titleView = text(context, safeTitle, 16f, TEXT, false);
        titleView.setTypeface(TYPEFACE_MEDIUM);
        titleView.setTag(TAG_ROW_TITLE);
        titleView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        textCol.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView helpView = text(context, safeHelp, 14f, MUTED, false);
        helpView.setTag(TAG_ROW_HELP);
        helpView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        helpView.setVisibility(safeHelp.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        helpLp.topMargin = dp(context, 2);
        textCol.addView(helpView, helpLp);

        row.addView(textCol);

        ImageView chevron = new ImageView(context);
        chevron.setImageResource(R.drawable.ic_ui_chevron);
        chevron.setImageTintList(ColorStateList.valueOf(MUTED));
        chevron.setScaleType(ImageView.ScaleType.FIT_CENTER);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams chevronLp = new LinearLayout.LayoutParams(
                dp(context, 20),
                dp(context, 20));
        chevronLp.setMarginStart(dp(context, 12));
        row.addView(chevron, chevronLp);

        return row;
    }

    public static void setRowHelp(View row, String help) {
        if (row == null) {
            return;
        }
        String safeHelp = (help != null) ? help : "";
        TextView helpView = findTaggedTextView(row, TAG_ROW_HELP);
        if (helpView != null) {
            helpView.setText(safeHelp);
            helpView.setVisibility(safeHelp.isEmpty() ? View.GONE : View.VISIBLE);
        }
        TextView titleView = findTaggedTextView(row, TAG_ROW_TITLE);
        String title = (titleView != null && titleView.getText() != null)
                ? titleView.getText().toString()
                : "";
        row.setContentDescription(buildRowDescription(title, safeHelp));
    }

    public static View divider(Context context) {
        View line = new View(context);
        line.setBackgroundColor(LINE);
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(context, 1))));
        return line;
    }

    public static ImageButton roundButton(Context context, int iconRes, String description) {
        int size = dp(context, 48);
        int pad = dp(context, 12);
        ImageButton button = new ImageButton(context);
        button.setMinimumWidth(size);
        button.setMinimumHeight(size);
        button.setPadding(pad, pad, pad, pad);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (iconRes != 0) {
            button.setImageResource(iconRes);
        }
        button.setImageTintList(ColorStateList.valueOf(TEXT));
        button.setBackground(circularRipple(context, RAISED, LINE));
        button.setContentDescription(description);
        button.setClickable(true);
        button.setFocusable(true);
        button.setAccessibilityDelegate(BUTTON_DELEGATE);
        button.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return button;
    }

    public static GradientDrawable rounded(int color, float radiusDp) {
        float density = Resources.getSystem().getDisplayMetrics().density;
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radiusDp * density);
        return drawable;
    }

    public static boolean largeText(Context context) {
        return context.getResources().getConfiguration().fontScale >= LARGE_TEXT_SCALE;
    }

    public static void applyInsets(View view, boolean top, boolean bottom) {
        if (view == null) {
            return;
        }
        final int baseLeft = view.getPaddingLeft();
        final int baseTop = view.getPaddingTop();
        final int baseRight = view.getPaddingRight();
        final int baseBottom = view.getPaddingBottom();

        view.setOnApplyWindowInsetsListener((v, insets) -> {
            int insetLeft;
            int insetTop;
            int insetRight;
            int insetBottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetLeft = bars.left;
                insetTop = bars.top;
                insetRight = bars.right;
                insetBottom = bars.bottom;
            } else {
                insetLeft = legacyInsetLeft(insets);
                insetTop = legacyInsetTop(insets);
                insetRight = legacyInsetRight(insets);
                insetBottom = legacyInsetBottom(insets);
            }
            v.setPadding(
                    baseLeft + insetLeft,
                    baseTop + (top ? insetTop : 0),
                    baseRight + insetRight,
                    baseBottom + (bottom ? insetBottom : 0)
            );
            return insets;
        });

        if (view.isAttachedToWindow()) {
            view.requestApplyInsets();
        } else {
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    v.removeOnAttachStateChangeListener(this);
                    v.requestApplyInsets();
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                }
            });
        }
    }

    static Drawable ripple(Context context, int fillColor, int strokeColor, float radiusDp) {
        Drawable content = null;
        if (fillColor != Color.TRANSPARENT || strokeColor != 0) {
            content = (strokeColor != 0)
                    ? roundedWithStroke(context, fillColor, strokeColor, 1f, radiusDp)
                    : rounded(context, fillColor, radiusDp);
        }
        Drawable mask = rounded(context, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE_COLOR), content, mask);
    }

    static GradientDrawable rounded(Context context, int color, float radiusDp) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radiusDp * density);
        return drawable;
    }

    private static GradientDrawable roundedWithStroke(
            Context context,
            int fillColor,
            int strokeColor,
            float strokeWidthDp,
            float radiusDp
    ) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable drawable = rounded(context, fillColor, radiusDp);
        drawable.setStroke(Math.max(1, Math.round(strokeWidthDp * density)), strokeColor);
        return drawable;
    }

    private static Drawable circularRipple(Context context, int fillColor, int strokeColor) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.OVAL);
        content.setColor(fillColor);
        if (strokeColor != 0) {
            content.setStroke(Math.max(1, Math.round(density)), strokeColor);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE_COLOR), content, mask);
    }

    private static LinearLayout createActionButton(
            Context context,
            int iconRes,
            String label,
            int minHeightDp,
            float radiusDp,
            int padHDp,
            int padVDp,
            float textSp,
            int fillColor,
            int strokeColor,
            int textColor,
            int iconTint
    ) {
        String safeLabel = (label != null) ? label : "";
        int iconSizePx = dp(context, 22);
        int iconGapPx = dp(context, 10);

        TextView labelView = text(context, safeLabel, textSp, textColor, false);
        labelView.setTypeface(TYPEFACE_MEDIUM);
        labelView.setGravity(Gravity.CENTER);
        labelView.setMaxLines(2);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setTag(TAG_BUTTON_LABEL);
        labelView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        ButtonLayout button = new ButtonLayout(
                context,
                labelView,
                (iconRes != 0) ? (iconSizePx + iconGapPx) : 0);
        button.setOrientation(LinearLayout.HORIZONTAL);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(context, minHeightDp));
        button.setPadding(dp(context, padHDp), dp(context, padVDp), dp(context, padHDp), dp(context, padVDp));
        button.setBackground(ripple(context, fillColor, strokeColor, radiusDp));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(safeLabel);
        button.setAccessibilityDelegate(BUTTON_DELEGATE);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        if (iconRes != 0) {
            ImageView iconView = new ImageView(context);
            iconView.setImageResource(iconRes);
            iconView.setImageTintList(ColorStateList.valueOf(iconTint));
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
            iconLp.setMarginEnd(iconGapPx);
            button.addView(iconView, iconLp);
        }

        button.addView(labelView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }

    private static TextView findTaggedTextView(View root, Object tag) {
        if (root instanceof TextView && root.getTag() == tag) {
            return (TextView) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findTaggedTextView(group.getChildAt(i), tag);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String buildRowDescription(String title, String help) {
        if (help == null || help.isEmpty()) {
            return title;
        }
        if (title == null || title.isEmpty()) {
            return help;
        }
        return title + ". " + help;
    }

    @SuppressWarnings("deprecation")
    private static int legacyInsetLeft(WindowInsets insets) {
        int sys = insets.getSystemWindowInsetLeft();
        DisplayCutout cutout = insets.getDisplayCutout();
        return (cutout != null) ? Math.max(sys, cutout.getSafeInsetLeft()) : sys;
    }

    @SuppressWarnings("deprecation")
    private static int legacyInsetTop(WindowInsets insets) {
        int sys = insets.getSystemWindowInsetTop();
        DisplayCutout cutout = insets.getDisplayCutout();
        return (cutout != null) ? Math.max(sys, cutout.getSafeInsetTop()) : sys;
    }

    @SuppressWarnings("deprecation")
    private static int legacyInsetRight(WindowInsets insets) {
        int sys = insets.getSystemWindowInsetRight();
        DisplayCutout cutout = insets.getDisplayCutout();
        return (cutout != null) ? Math.max(sys, cutout.getSafeInsetRight()) : sys;
    }

    @SuppressWarnings("deprecation")
    private static int legacyInsetBottom(WindowInsets insets) {
        int sys = insets.getSystemWindowInsetBottom();
        DisplayCutout cutout = insets.getDisplayCutout();
        return (cutout != null) ? Math.max(sys, cutout.getSafeInsetBottom()) : sys;
    }

    /**
     * LinearLayout que mantiene centrado el par icono + texto cuando cabe en una linea
     * y restringe el ancho maximo del texto para que envuelva a dos lineas sin recortarse
     * incluso con escala de fuente al 200 %.
     */
    private static final class ButtonLayout extends LinearLayout {
        private final TextView labelView;
        private final int iconReservationPx;

        ButtonLayout(Context context, TextView labelView, int iconReservationPx) {
            super(context);
            this.labelView = labelView;
            this.iconReservationPx = iconReservationPx;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int mode = MeasureSpec.getMode(widthMeasureSpec);
            if (mode == MeasureSpec.UNSPECIFIED) {
                labelView.setMaxWidth(Integer.MAX_VALUE);
            } else {
                int available = MeasureSpec.getSize(widthMeasureSpec)
                        - getPaddingLeft()
                        - getPaddingRight()
                        - iconReservationPx;
                labelView.setMaxWidth(Math.max(0, available));
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }
}
