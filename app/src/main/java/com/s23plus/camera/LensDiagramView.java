package com.s23plus.camera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Esquema visual de las lentes traseras sobre una silueta que imita el dorso del teléfono.
 */
public final class LensDiagramView extends LinearLayout {

    private static final int LENS_DISC_COLOR = 0xFF0A0E14;
    private static final int LENS_PUPIL_COLOR = 0xFF05070A;
    private static final int LENS_HIGHLIGHT_COLOR = 0xCC9DB7DD;
    private static final int RING_IDLE_COLOR = 0xFF4B5560;
    private static final int[] LENS_GLASS_COLORS = {
            0xFF3D5475,
            0xFF151D29,
            0xFF05070A
    };
    private static final float[] LENS_GLASS_STOPS = {0.0f, 0.55f, 1.0f};
    private static final int DAMAGED_LENS_ALPHA = Math.round(255 * 0.45f);
    private static final float INV_SQRT2 = 0.70710678f;

    private final Paint bgFillPaint;
    private final Paint bgStrokePaint;
    private final Path bgFillPath = new Path();
    private final Path bgStrokePath = new Path();
    private final RectF cornerArcRect = new RectF();
    private final float cornerRadiusPx;
    private final float borderWidthPx;

    private final List<RowHolder> rows = new ArrayList<>();

    public LensDiagramView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setWillNotDraw(false);

        float density = context.getResources().getDisplayMetrics().density;
        cornerRadiusPx = 44f * density;
        borderWidthPx = 1.5f * density;

        bgFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgFillPaint.setStyle(Paint.Style.FILL);
        bgFillPaint.setColor(UiKit.SURFACE);

        bgStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgStrokePaint.setStyle(Paint.Style.STROKE);
        bgStrokePaint.setStrokeWidth(borderWidthPx);
        bgStrokePaint.setColor(UiKit.LINE);

        setPadding(
                UiKit.dp(context, 24),
                UiKit.dp(context, 16),
                UiKit.dp(context, 20),
                UiKit.dp(context, 16));
    }

    public void setLenses(List<HomeState.LensItem> lenses) {
        List<HomeState.LensItem> safe = (lenses != null) ? lenses : Collections.emptyList();
        int count = safe.size();

        if (count == 0) {
            for (int i = rows.size() - 1; i >= 0; i--) {
                removeView(rows.remove(i).root);
            }
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);

        while (rows.size() > count) {
            RowHolder removed = rows.remove(rows.size() - 1);
            removeView(removed.root);
        }
        while (rows.size() < count) {
            RowHolder created = createRow(getContext(), rows.size() > 0);
            rows.add(created);
            addView(created.root);
        }

        for (int i = 0; i < count; i++) {
            HomeState.LensItem item = safe.get(i);
            if (item == null) {
                continue;
            }
            bindRow(rows.get(i), item);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        float r = Math.min(cornerRadiusPx, Math.min(w, h));
        float half = borderWidthPx * 0.5f;

        bgFillPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                UiKit.SURFACE,
                UiKit.BG,
                Shader.TileMode.CLAMP));

        bgFillPath.reset();
        bgFillPath.moveTo(0f, h);
        bgFillPath.lineTo(0f, r);
        cornerArcRect.set(0f, 0f, 2f * r, 2f * r);
        bgFillPath.arcTo(cornerArcRect, 180f, 90f, false);
        bgFillPath.lineTo(w, 0f);
        bgFillPath.lineTo(w, h);
        bgFillPath.close();

        float strokeRadius = Math.max(0f, r - half);
        bgStrokePath.reset();
        bgStrokePath.moveTo(half, h);
        bgStrokePath.lineTo(half, half + strokeRadius);
        cornerArcRect.set(half, half, half + 2f * strokeRadius, half + 2f * strokeRadius);
        bgStrokePath.arcTo(cornerArcRect, 180f, 90f, false);
        bgStrokePath.lineTo(w, half);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawPath(bgFillPath, bgFillPaint);
        canvas.drawPath(bgStrokePath, bgStrokePaint);
        super.onDraw(canvas);
    }

    private RowHolder createRow(Context context, boolean withTopGap) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setScreenReaderFocusable(true);
        row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (withTopGap) {
            rowLp.topMargin = UiKit.dp(context, 10);
        }
        row.setLayoutParams(rowLp);

        int circleSize = UiKit.dp(context, 72);
        LensCircleView circle = new LensCircleView(context);
        circle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams circleLp = new LinearLayout.LayoutParams(circleSize, circleSize);
        circleLp.setMarginEnd(UiKit.dp(context, 16));
        row.addView(circle, circleLp);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(VERTICAL);
        textCol.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f));

        TextView nameView = UiKit.text(context, "", 17f, UiKit.TEXT, false);
        nameView.setTypeface(UiKit.TYPEFACE_MEDIUM);
        nameView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        textCol.addView(nameView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView statusView = UiKit.text(context, "", 14f, UiKit.MUTED, false);
        statusView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = UiKit.dp(context, 2);
        textCol.addView(statusView, statusLp);

        row.addView(textCol);
        return new RowHolder(row, circle, nameView, statusView);
    }

    private static void bindRow(RowHolder holder, HomeState.LensItem item) {
        HomeState.LensStatus status = (item.status != null)
                ? item.status
                : HomeState.LensStatus.UNCHECKED;
        String name = (item.name != null) ? item.name : "";
        String statusLabel = status.label;

        holder.circle.setStatus(status);
        if (!TextUtils.equals(name, holder.nameView.getText())) {
            holder.nameView.setText(name);
        }
        if (!TextUtils.equals(statusLabel, holder.statusView.getText())) {
            holder.statusView.setText(statusLabel);
        }
        holder.statusView.setTextColor(statusColor(status));

        String description = name.isEmpty() ? statusLabel : (name + ". " + statusLabel);
        if (!TextUtils.equals(description, holder.root.getContentDescription())) {
            holder.root.setContentDescription(description);
        }
    }

    private static int statusColor(HomeState.LensStatus status) {
        switch (status) {
            case WORKS:
                return UiKit.GREEN;
            case DAMAGED:
                return UiKit.ORANGE;
            case CHECKING:
                return UiKit.BLUE_TEXT;
            case UNCHECKED:
            case OFF:
            default:
                return UiKit.MUTED;
        }
    }

    private static final class RowHolder {
        final LinearLayout root;
        final LensCircleView circle;
        final TextView nameView;
        final TextView statusView;

        RowHolder(LinearLayout root, LensCircleView circle, TextView nameView, TextView statusView) {
            this.root = root;
            this.circle = circle;
            this.nameView = nameView;
            this.statusView = statusView;
        }
    }

    private static final class LensCircleView extends View {
        private final Paint discPaint;
        private final Paint glassPaint;
        private final Paint pupilPaint;
        private final Paint highlightPaint;
        private final Paint ringPaint;
        private final Paint slashPaint;
        private final DashPathEffect damagedDash;
        private final float idleRingStrokePx;
        private final float activeRingStrokePx;

        private HomeState.LensStatus status = HomeState.LensStatus.UNCHECKED;
        private float cx;
        private float cy;
        private float radius;

        LensCircleView(Context context) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            idleRingStrokePx = 3f * density;
            activeRingStrokePx = 4f * density;
            damagedDash = new DashPathEffect(new float[]{9f * density, 7f * density}, 0f);

            discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            discPaint.setStyle(Paint.Style.FILL);
            discPaint.setColor(LENS_DISC_COLOR);

            glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            glassPaint.setStyle(Paint.Style.FILL);

            pupilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            pupilPaint.setStyle(Paint.Style.FILL);
            pupilPaint.setColor(LENS_PUPIL_COLOR);

            highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            highlightPaint.setStyle(Paint.Style.FILL);
            highlightPaint.setColor(LENS_HIGHLIGHT_COLOR);

            ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeCap(Paint.Cap.BUTT);

            slashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            slashPaint.setStyle(Paint.Style.STROKE);
            slashPaint.setStrokeWidth(3.5f * density);
            slashPaint.setStrokeCap(Paint.Cap.ROUND);
            slashPaint.setColor(UiKit.ORANGE);

            applyRingStyle(status);
        }

        void setStatus(HomeState.LensStatus newStatus) {
            HomeState.LensStatus safe = (newStatus != null)
                    ? newStatus
                    : HomeState.LensStatus.UNCHECKED;
            if (safe == status) {
                return;
            }
            status = safe;
            applyRingStyle(status);
            invalidate();
        }

        private void applyRingStyle(HomeState.LensStatus s) {
            switch (s) {
                case WORKS:
                    ringPaint.setColor(UiKit.GREEN);
                    ringPaint.setStrokeWidth(activeRingStrokePx);
                    ringPaint.setPathEffect(null);
                    break;
                case DAMAGED:
                    ringPaint.setColor(UiKit.ORANGE);
                    ringPaint.setStrokeWidth(activeRingStrokePx);
                    ringPaint.setPathEffect(damagedDash);
                    break;
                case CHECKING:
                    ringPaint.setColor(UiKit.BLUE);
                    ringPaint.setStrokeWidth(activeRingStrokePx);
                    ringPaint.setPathEffect(null);
                    break;
                case UNCHECKED:
                case OFF:
                default:
                    ringPaint.setColor(RING_IDLE_COLOR);
                    ringPaint.setStrokeWidth(idleRingStrokePx);
                    ringPaint.setPathEffect(null);
                    break;
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) {
                return;
            }
            cx = w * 0.5f;
            cy = h * 0.5f;
            radius = Math.min(w, h) * 0.5f;
            float gradientRadius = Math.max(1f, radius * (24f / 36f));
            glassPaint.setShader(new RadialGradient(
                    w * 0.36f,
                    h * 0.32f,
                    gradientRadius,
                    LENS_GLASS_COLORS,
                    LENS_GLASS_STOPS,
                    Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (radius <= 0f) {
                return;
            }
            boolean damaged = (status == HomeState.LensStatus.DAMAGED);
            int savedLayer = damaged
                    ? canvas.saveLayerAlpha(0f, 0f, getWidth(), getHeight(), DAMAGED_LENS_ALPHA)
                    : -1;

            canvas.drawCircle(cx, cy, radius * (29f / 36f), discPaint);
            canvas.drawCircle(cx, cy, radius * (20f / 36f), glassPaint);
            canvas.drawCircle(cx, cy, radius * (9f / 36f), pupilPaint);
            canvas.drawCircle(
                    cx - radius * (8f / 36f),
                    cy - radius * (8f / 36f),
                    radius * (3f / 36f),
                    highlightPaint);

            if (savedLayer >= 0) {
                canvas.restoreToCount(savedLayer);
            }

            float ringRadius = radius * (33f / 36f);
            canvas.drawCircle(cx, cy, ringRadius, ringPaint);

            if (damaged) {
                float offset = ringRadius * INV_SQRT2;
                canvas.drawLine(
                        cx - offset,
                        cy - offset,
                        cx + offset,
                        cy + offset,
                        slashPaint);
            }
        }
    }
}
