package com.s23plus.camera;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

/**
 * Pantalla pasiva de Inicio: estado de las lentes, acción principal, secundarias y recuperación.
 */
public final class HomeScreen extends ScrollView {

    public interface Listener {
        void onAction(HomeState.Action action);
        void onRecover();
    }

    private static final int NARROW_WIDTH_DP = 340;

    private final Listener listener;
    private final LensDiagramView lensDiagram;
    private final TextView titleView;
    private final TextView helpView;
    private final FrameLayout primarySlot;
    private final LinearLayout secondaryContainer;
    private final LinearLayout recoveryRow;

    private View primaryButtonView;
    private int currentPrimaryIconRes = -1;
    private HomeState.Action currentPrimaryAction;
    private String currentPrimaryLabel;
    private boolean currentPrimaryEnabled = true;

    private List<HomeState.ActionItem> currentSecondaryActions = Collections.emptyList();
    private boolean currentSecondaryStacked = false;
    private int measuredWidthPx = 0;

    private boolean currentRecoveryAlert = false;
    private boolean recoveryBackgroundInitialized = false;
    private String currentRecoveryHelp;

    public HomeScreen(Context context, String phoneName, Listener listener) {
        super(context);
        this.listener = listener;

        setFillViewport(true);
        setBackgroundColor(UiKit.BG);
        setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);

        int marginH = UiKit.dp(context, 20);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, UiKit.dp(context, 24));
        UiKit.applyInsets(this, true, false);
        addView(content, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Fila superior: "Rescue Cam" + phoneName que baja de línea si no cabe
        HeaderFlowLayout header = new HeaderFlowLayout(context);
        TextView appTitle = UiKit.text(context, "Rescue Cam", 20f, UiKit.TEXT, true);
        appTitle.setAccessibilityHeading(true);
        header.addView(appTitle, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        String safePhone = (phoneName != null) ? phoneName.trim() : "";
        TextView phoneView = UiKit.text(context, safePhone, 14f, UiKit.MUTED, false);
        phoneView.setVisibility(safePhone.isEmpty() ? GONE : VISIBLE);
        header.addView(phoneView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.setMargins(marginH, UiKit.dp(context, 16), marginH, 0);
        content.addView(header, headerLp);

        // 2. Esquema de lentes (llega hasta el borde derecho)
        lensDiagram = new LensDiagramView(context);
        LinearLayout.LayoutParams diagramLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        diagramLp.setMargins(marginH, UiKit.dp(context, 16), 0, 0);
        content.addView(lensDiagram, diagramLp);

        // 3. Título principal + texto de ayuda
        titleView = UiKit.title(context, "");
        titleView.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(marginH, UiKit.dp(context, 20), marginH, 0);
        content.addView(titleView, titleLp);

        helpView = UiKit.text(context, "", 15f, UiKit.MUTED, false);
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        helpLp.setMargins(marginH, UiKit.dp(context, 6), marginH, 0);
        content.addView(helpView, helpLp);

        // 4. Botón principal
        primarySlot = new FrameLayout(context);
        LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        primaryLp.setMargins(marginH, UiKit.dp(context, 20), marginH, 0);
        content.addView(primarySlot, primaryLp);

        // 5. Acciones secundarias
        secondaryContainer = new LinearLayout(context);
        secondaryContainer.setOrientation(LinearLayout.VERTICAL);
        secondaryContainer.setVisibility(GONE);
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        secLp.setMargins(marginH, UiKit.dp(context, 12), marginH, 0);
        content.addView(secondaryContainer, secLp);

        // 6. Fila de recuperación (sin caja; fondo ORANGE_SOFT con radio 16 si hay alerta)
        recoveryRow = UiKit.row(
                context,
                R.drawable.ic_ui_refresh,
                UiKit.Tone.ORANGE,
                "Destrabar la cámara",
                "",
                v -> {
                    if (this.listener != null) {
                        this.listener.onRecover();
                    }
                });
        recoveryRow.setVisibility(GONE);
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        recLp.setMargins(marginH, UiKit.dp(context, 16), marginH, 0);
        content.addView(recoveryRow, recLp);
    }

    public void render(HomeState state, String recoveryHelp, boolean recoveryAlert) {
        if (state == null) {
            return;
        }

        lensDiagram.setLenses(state.lenses);

        String safeTitle = (state.title != null) ? state.title : "";
        if (!TextUtils.equals(safeTitle, titleView.getText())) {
            titleView.setText(safeTitle);
        }

        String safeHelp = (state.help != null) ? state.help : "";
        if (!TextUtils.equals(safeHelp, helpView.getText())) {
            helpView.setText(safeHelp);
        }
        helpView.setVisibility(safeHelp.isEmpty() ? GONE : VISIBLE);

        renderPrimaryAction(state.primaryAction);
        renderSecondaryActions(state.secondaryActions);
        renderRecovery(state.showRecovery, recoveryHelp, recoveryAlert);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && w != measuredWidthPx) {
            measuredWidthPx = w;
            if (!currentSecondaryActions.isEmpty()) {
                boolean shouldStack = shouldStackSecondary();
                if (shouldStack != currentSecondaryStacked) {
                    rebuildSecondaryActions(currentSecondaryActions, shouldStack);
                }
            }
        }
    }

    private void renderPrimaryAction(HomeState.ActionItem item) {
        if (item == null) {
            primarySlot.setVisibility(GONE);
            currentPrimaryAction = null;
            return;
        }
        primarySlot.setVisibility(VISIBLE);
        int iconRes = primaryIconFor(item.action);
        String label = (item.label != null) ? item.label : "";
        currentPrimaryAction = item.action;

        if (primaryButtonView == null || iconRes != currentPrimaryIconRes) {
            primarySlot.removeAllViews();
            primaryButtonView = UiKit.primaryButton(getContext(), iconRes, label);
            primaryButtonView.setOnClickListener(v -> {
                if (listener != null && currentPrimaryAction != null) {
                    listener.onAction(currentPrimaryAction);
                }
            });
            primarySlot.addView(primaryButtonView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            currentPrimaryIconRes = iconRes;
            currentPrimaryLabel = label;
            currentPrimaryEnabled = item.enabled;
            UiKit.setButtonEnabled(primaryButtonView, item.enabled);
            return;
        }

        if (!label.equals(currentPrimaryLabel)) {
            UiKit.setButtonText(primaryButtonView, label);
            currentPrimaryLabel = label;
        }
        if (item.enabled != currentPrimaryEnabled) {
            UiKit.setButtonEnabled(primaryButtonView, item.enabled);
            currentPrimaryEnabled = item.enabled;
        }
    }

    private void renderSecondaryActions(List<HomeState.ActionItem> actions) {
        List<HomeState.ActionItem> safe = (actions != null) ? actions : Collections.emptyList();
        boolean stacked = shouldStackSecondary();
        if (safe.equals(currentSecondaryActions) && stacked == currentSecondaryStacked) {
            return;
        }
        rebuildSecondaryActions(safe, stacked);
    }

    private void rebuildSecondaryActions(List<HomeState.ActionItem> actions, boolean stacked) {
        currentSecondaryActions = actions;
        currentSecondaryStacked = stacked;
        secondaryContainer.removeAllViews();

        if (actions.isEmpty()) {
            secondaryContainer.setVisibility(GONE);
            return;
        }
        secondaryContainer.setVisibility(VISIBLE);

        Context ctx = getContext();
        int gap = UiKit.dp(ctx, 10);

        if (actions.size() == 1 || stacked) {
            secondaryContainer.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < actions.size(); i++) {
                HomeState.ActionItem item = actions.get(i);
                View button = buildSecondaryButton(ctx, item);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) {
                    lp.topMargin = gap;
                }
                secondaryContainer.addView(button, lp);
            }
            return;
        }

        secondaryContainer.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < actions.size(); i += 2) {
            LinearLayout pairRow = new LinearLayout(ctx);
            pairRow.setOrientation(LinearLayout.HORIZONTAL);
            pairRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                rowLp.topMargin = gap;
            }

            View first = buildSecondaryButton(ctx, actions.get(i));
            boolean hasSecond = (i + 1 < actions.size());
            if (hasSecond) {
                LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
                leftLp.setMarginEnd(gap / 2);
                pairRow.addView(first, leftLp);

                View second = buildSecondaryButton(ctx, actions.get(i + 1));
                LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
                rightLp.setMarginStart(gap - (gap / 2));
                pairRow.addView(second, rightLp);
            } else {
                pairRow.addView(first, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            secondaryContainer.addView(pairRow, rowLp);
        }
    }

    private View buildSecondaryButton(Context context, HomeState.ActionItem item) {
        String label = (item != null && item.label != null) ? item.label : "";
        HomeState.Action action = (item != null) ? item.action : null;
        int iconRes = secondaryIconFor(action);
        LinearLayout button = UiKit.secondaryButton(context, iconRes, label);
        UiKit.setButtonEnabled(button, item == null || item.enabled);
        button.setOnClickListener(v -> {
            if (listener != null && action != null) {
                listener.onAction(action);
            }
        });
        return button;
    }

    private void renderRecovery(boolean showRecovery, String recoveryHelp, boolean recoveryAlert) {
        if (!showRecovery) {
            recoveryRow.setVisibility(GONE);
            return;
        }
        recoveryRow.setVisibility(VISIBLE);

        String safeHelp = (recoveryHelp != null) ? recoveryHelp : "";
        if (!safeHelp.equals(currentRecoveryHelp)) {
            UiKit.setRowHelp(recoveryRow, safeHelp);
            currentRecoveryHelp = safeHelp;
        }

        if (!recoveryBackgroundInitialized || recoveryAlert != currentRecoveryAlert) {
            recoveryRow.setBackground(UiKit.ripple(
                    getContext(),
                    recoveryAlert ? UiKit.ORANGE_SOFT : Color.TRANSPARENT,
                    0,
                    16f));
            currentRecoveryAlert = recoveryAlert;
            recoveryBackgroundInitialized = true;
        }
    }

    private boolean shouldStackSecondary() {
        Context ctx = getContext();
        if (UiKit.largeText(ctx)) {
            return true;
        }
        if (measuredWidthPx > 0) {
            return measuredWidthPx < UiKit.dp(ctx, NARROW_WIDTH_DP);
        }
        return ctx.getResources().getConfiguration().screenWidthDp < NARROW_WIDTH_DP;
    }

    private static int primaryIconFor(HomeState.Action action) {
        if (action == null) {
            return 0;
        }
        switch (action) {
            case TAKE_PHOTO:
            case OPEN_VIEWER:
            case OPEN_FRONT_CAMERA:
                return R.drawable.ic_ui_camera;
            case RECORD_VIDEO:
                return R.drawable.ic_ui_video;
            case READ_QR:
                return R.drawable.ic_ui_qr;
            case CHECK_LENSES:
            case GRANT_PERMISSION:
            default:
                return 0;
        }
    }

    private static int secondaryIconFor(HomeState.Action action) {
        if (action == null) {
            return 0;
        }
        switch (action) {
            case RECORD_VIDEO:
                return R.drawable.ic_ui_video;
            case READ_QR:
                return R.drawable.ic_ui_qr;
            case TAKE_PHOTO:
            case OPEN_VIEWER:
            case OPEN_FRONT_CAMERA:
                return R.drawable.ic_ui_camera;
            default:
                return 0;
        }
    }

    /**
     * Cabecera de dos textos: los alinea en una fila (izquierda y derecha) si caben,
     * o baja el segundo a una línea nueva para evitar cortes con texto grande.
     */
    private static final class HeaderFlowLayout extends ViewGroup {
        private final int hGapPx;
        private final int vGapPx;
        private boolean stacked = false;

        HeaderFlowLayout(Context context) {
            super(context);
            hGapPx = UiKit.dp(context, 12);
            vGapPx = UiKit.dp(context, 2);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int widthSize = MeasureSpec.getSize(widthMeasureSpec);
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int availableW = (widthMode == MeasureSpec.UNSPECIFIED)
                    ? Integer.MAX_VALUE
                    : Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());

            View first = (getChildCount() > 0) ? getChildAt(0) : null;
            View second = (getChildCount() > 1) ? getChildAt(1) : null;

            int childWSpec = (availableW == Integer.MAX_VALUE)
                    ? MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                    : MeasureSpec.makeMeasureSpec(availableW, MeasureSpec.AT_MOST);
            int childHSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);

            int w1 = 0;
            int h1 = 0;
            boolean firstSingleLine = true;
            if (first != null && first.getVisibility() != GONE) {
                first.measure(childWSpec, childHSpec);
                w1 = first.getMeasuredWidth();
                h1 = first.getMeasuredHeight();
                if (first instanceof TextView) {
                    firstSingleLine = ((TextView) first).getLineCount() <= 1;
                }
            }

            int w2 = 0;
            int h2 = 0;
            boolean secondVisible = (second != null && second.getVisibility() != GONE);
            boolean secondSingleLine = true;
            if (secondVisible) {
                second.measure(childWSpec, childHSpec);
                w2 = second.getMeasuredWidth();
                h2 = second.getMeasuredHeight();
                if (second instanceof TextView) {
                    secondSingleLine = ((TextView) second).getLineCount() <= 1;
                }
            }

            int totalHeight;
            if (!secondVisible) {
                stacked = false;
                totalHeight = h1;
            } else if (firstSingleLine && secondSingleLine && w1 + hGapPx + w2 <= availableW) {
                stacked = false;
                totalHeight = Math.max(h1, h2);
            } else {
                stacked = true;
                totalHeight = h1 + vGapPx + h2;
            }

            int resolvedW = (widthMode == MeasureSpec.EXACTLY)
                    ? widthSize
                    : Math.min(widthSize, Math.max(w1, w2) + getPaddingLeft() + getPaddingRight());
            int resolvedH = resolveSize(totalHeight + getPaddingTop() + getPaddingBottom(), heightMeasureSpec);
            setMeasuredDimension(resolvedW, resolvedH);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int left = getPaddingLeft();
            int top = getPaddingTop();
            int right = (r - l) - getPaddingRight();

            View first = (getChildCount() > 0) ? getChildAt(0) : null;
            View second = (getChildCount() > 1) ? getChildAt(1) : null;
            boolean firstVisible = (first != null && first.getVisibility() != GONE);
            boolean secondVisible = (second != null && second.getVisibility() != GONE);

            if (!firstVisible && !secondVisible) {
                return;
            }

            if (!secondVisible) {
                first.layout(left, top, left + first.getMeasuredWidth(), top + first.getMeasuredHeight());
                return;
            }

            if (!firstVisible) {
                second.layout(left, top, left + second.getMeasuredWidth(), top + second.getMeasuredHeight());
                return;
            }

            if (!stacked) {
                int rowH = Math.max(first.getMeasuredHeight(), second.getMeasuredHeight());
                int y1 = top + (rowH - first.getMeasuredHeight()) / 2;
                int y2 = top + (rowH - second.getMeasuredHeight()) / 2;
                first.layout(left, y1, left + first.getMeasuredWidth(), y1 + first.getMeasuredHeight());
                int secondLeft = Math.max(left + first.getMeasuredWidth() + hGapPx, right - second.getMeasuredWidth());
                second.layout(secondLeft, y2, secondLeft + second.getMeasuredWidth(), y2 + second.getMeasuredHeight());
            } else {
                first.layout(left, top, left + first.getMeasuredWidth(), top + first.getMeasuredHeight());
                int y2 = top + first.getMeasuredHeight() + vGapPx;
                second.layout(left, y2, left + second.getMeasuredWidth(), y2 + second.getMeasuredHeight());
            }
        }
    }
}
