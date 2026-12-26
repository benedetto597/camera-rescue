package com.s23plus.camera;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Pantalla pasiva de Camara para la nueva interfaz de Rescue Cam.
 * Muestra vista previa, cuadricula, controles superiores, panel de ajustes,
 * zoom, mensajes transitorios, cuenta atras, grabacion y aviso de permiso.
 */
public final class CameraScreen extends FrameLayout {

    public interface Listener {
        void onShutter();
        void onToggleVideo();
        void onSwitchLens();
        void onFlash();
        void onTimer();
        void onGrid();
        void onAperture();
        void onZoom(float zoom);
        void onExposure(int delta);
        void onGrantPermission();
        void onOpenLenses();
    }

    private static final int PILL_BG = 0xA80D1117;
    private static final int PANEL_BG = 0xE60D1117;
    private static final int BOTTOM_BAR_BG = 0xB80D1117;
    private static final int SHUTTER_RIPPLE = 0x33000000;
    private static final int MAX_ZOOM_STOPS = 4;
    private static final float ZOOM_STOP_EPSILON = 0.01f;
    private static final long MESSAGE_DURATION_MS = 3500L;
    private static final String STATE_SELECTED = "Seleccionado";

    private static final View.AccessibilityDelegate BUTTON_DELEGATE = new View.AccessibilityDelegate() {
        @Override
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(Button.class.getName());
        }
    };

    private final Listener listener;

    private final TextureView textureView;
    private final ViewfinderGridOverlay gridOverlay;
    private final LinearLayout hudRoot;

    // Zona superior
    private final TextView lensPill;
    private final LinearLayout flashButton;
    private final ImageView flashIcon;
    private final TextView flashLabel;
    private final LinearLayout timerButton;
    private final ImageView timerIcon;
    private final TextView timerLabel;
    private final LinearLayout settingsButton;
    private final ImageView settingsIcon;
    private final LinearLayout recordingPill;
    private final TextView recordingText;

    // Panel de ajustes (desplazable si no cabe)
    private final ScrollView settingsPanelScroll;
    private final LinearLayout evRow;
    private final TextView evValueView;
    private final TextView evMinusButton;
    private final TextView evPlusButton;
    private final View dividerAfterEv;
    private final LinearLayout gridRow;
    private final TextView gridValueView;
    private final View dividerAfterGrid;
    private final LinearLayout apertureRow;
    private final TextView apertureValueView;

    // Centro y mensajes
    private final TextView countdownView;
    private final TextView messagePill;

    // Zoom
    private final HorizontalScrollView zoomContainer;
    private final LinearLayout zoomPill;
    private float[] renderedZoomStops = new float[0];
    private ZoomStopItem[] zoomStopItems = new ZoomStopItem[0];

    // Barra inferior
    private final LinearLayout bottomBar;
    private final LinearLayout switchButton;
    private final FrameLayout shutterButton;
    private final LinearLayout videoButton;
    private final FrameLayout videoCircle;
    private final View videoIndicator;
    private final TextView videoLabel;

    // Superposicion bloqueante (permiso o sin lentes)
    private final ScrollView permissionOverlay;
    private final TextView blockingTitleView;
    private final TextView blockingHelpView;
    private final FrameLayout blockingButtonSlot;
    private boolean permissionNeeded = false;
    private boolean noLensNeeded = false;
    private int renderedBlockingMode = 0;

    // Estado interno de la vista
    private boolean canSwitch = false;
    private String currentLensName = "";
    private boolean panelOpen = false;
    private boolean countdownActive = false;
    private boolean isRecording = false;
    private boolean canEvDecrease = false;
    private boolean canEvIncrease = false;
    private Boolean lastLandscape = null;

    private int lastPreviewWidth = 0;
    private int lastPreviewHeight = 0;
    private int lastDisplayRotation = Surface.ROTATION_0;

    private final Runnable hideMessageRunnable = new Runnable() {
        @Override
        public void run() {
            messagePill.setText("");
            messagePill.setVisibility(View.GONE);
        }
    };

    public CameraScreen(Context context, Listener listener) {
        super(context);
        this.listener = listener;

        setBackgroundColor(Color.BLACK);
        setClipChildren(true);
        setClipToPadding(true);
        setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // 1. Vista previa y cuadricula a pantalla completa
        textureView = new TextureView(context);
        textureView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        textureView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int newW = right - left;
            int newH = bottom - top;
            int oldW = oldRight - oldLeft;
            int oldH = oldBottom - oldTop;
            if (newW != oldW || newH != oldH) {
                updatePreviewTransform();
            }
        });
        addView(textureView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        gridOverlay = new ViewfinderGridOverlay(context);
        gridOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(gridOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Contenedor HUD vertical: arriba, zona central libre y abajo
        hudRoot = new LinearLayout(context);
        hudRoot.setOrientation(LinearLayout.VERTICAL);
        hudRoot.setClipChildren(true);
        hudRoot.setClipToPadding(false);
        addView(hudRoot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // --- Contenedor superior ---
        LinearLayout topContainer = new LinearLayout(context);
        topContainer.setOrientation(LinearLayout.VERTICAL);
        topContainer.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 16),
                UiKit.dp(context, 16),
                0);
        // Degradado para que la hora y los iconos del sistema se lean sobre escenas claras
        topContainer.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(170, 0, 0, 0), Color.TRANSPARENT}));
        UiKit.applyInsets(topContainer, true, false);
        hudRoot.addView(topContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topContainer.addView(topRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout lensWrapper = new FrameLayout(context);
        LinearLayout.LayoutParams lensWrapperLp = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f);
        lensWrapperLp.setMarginEnd(UiKit.dp(context, 8));
        topRow.addView(lensWrapper, lensWrapperLp);

        lensPill = UiKit.text(context, "", 14f, UiKit.TEXT, false);
        lensPill.setTypeface(UiKit.TYPEFACE_MEDIUM);
        lensPill.setMaxLines(2);
        lensPill.setEllipsize(TextUtils.TruncateAt.END);
        lensPill.setBackground(UiKit.rounded(context, PILL_BG, 24f));
        lensPill.setPadding(
                UiKit.dp(context, 14),
                UiKit.dp(context, 10),
                UiKit.dp(context, 14),
                UiKit.dp(context, 10));
        lensWrapper.addView(lensPill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL));

        LinearLayout controlsPill = new LinearLayout(context);
        controlsPill.setOrientation(LinearLayout.HORIZONTAL);
        controlsPill.setGravity(Gravity.CENTER_VERTICAL);
        controlsPill.setBackground(UiKit.rounded(context, PILL_BG, 24f));
        controlsPill.setClipToOutline(true);
        controlsPill.setPadding(UiKit.dp(context, 4), 0, UiKit.dp(context, 4), 0);
        topRow.addView(controlsPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TopIconControl flashCtrl = createTopIconControl(
                context,
                R.drawable.ic_ui_flash_off,
                "Flash: desactivado",
                v -> {
                    if (this.listener != null) {
                        this.listener.onFlash();
                    }
                });
        flashButton = flashCtrl.root;
        flashIcon = flashCtrl.icon;
        flashLabel = flashCtrl.label;
        controlsPill.addView(flashButton);

        TopIconControl timerCtrl = createTopIconControl(
                context,
                R.drawable.ic_ui_timer,
                "Temporizador: desactivado",
                v -> {
                    if (this.listener != null) {
                        this.listener.onTimer();
                    }
                });
        timerButton = timerCtrl.root;
        timerIcon = timerCtrl.icon;
        timerLabel = timerCtrl.label;
        controlsPill.addView(timerButton);

        TopIconControl settingsCtrl = createTopIconControl(
                context,
                R.drawable.ic_ui_settings,
                "Ajustes de cámara: cerrados",
                v -> toggleSettingsPanel());
        settingsButton = settingsCtrl.root;
        settingsIcon = settingsCtrl.icon;
        controlsPill.addView(settingsButton);

        // Pildora de grabacion centrada arriba
        recordingPill = new LinearLayout(context);
        recordingPill.setOrientation(LinearLayout.HORIZONTAL);
        recordingPill.setGravity(Gravity.CENTER_VERTICAL);
        recordingPill.setBackground(UiKit.rounded(context, PILL_BG, 24f));
        recordingPill.setPadding(
                UiKit.dp(context, 14),
                UiKit.dp(context, 8),
                UiKit.dp(context, 14),
                UiKit.dp(context, 8));
        recordingPill.setVisibility(View.GONE);
        LinearLayout.LayoutParams recPillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        recPillLp.gravity = Gravity.CENTER_HORIZONTAL;
        recPillLp.topMargin = UiKit.dp(context, 8);
        topContainer.addView(recordingPill, recPillLp);

        View recDot = new View(context);
        recDot.setBackground(ovalDrawable(UiKit.RED, 0, 0));
        recDot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams recDotLp = new LinearLayout.LayoutParams(
                UiKit.dp(context, 10),
                UiKit.dp(context, 10));
        recDotLp.setMarginEnd(UiKit.dp(context, 8));
        recordingPill.addView(recDot, recDotLp);

        recordingText = UiKit.text(context, "00:00", 14f, UiKit.TEXT, false);
        recordingText.setTypeface(UiKit.TYPEFACE_MEDIUM);
        recordingText.setFontFeatureSettings("tnum");
        recordingText.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        recordingPill.addView(recordingText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Zona central libre (panel de ajustes y cuenta atras) ---
        FrameLayout middleArea = new FrameLayout(context);
        UiKit.applyInsets(middleArea, false, false);
        hudRoot.addView(middleArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1.0f));

        settingsPanelScroll = new ScrollView(context);
        settingsPanelScroll.setVisibility(View.GONE);
        settingsPanelScroll.setVerticalScrollBarEnabled(true);
        settingsPanelScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        FrameLayout.LayoutParams panelScrollLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        panelScrollLp.setMargins(
                UiKit.dp(context, 16),
                UiKit.dp(context, 8),
                UiKit.dp(context, 16),
                UiKit.dp(context, 8));
        middleArea.addView(settingsPanelScroll, panelScrollLp);

        LinearLayout panelCard = new LinearLayout(context);
        panelCard.setOrientation(LinearLayout.VERTICAL);
        panelCard.setMinimumWidth(UiKit.dp(context, 248));
        panelCard.setBackground(roundedWithStroke(context, PANEL_BG, UiKit.LINE, 1f, 16f));
        panelCard.setClipToOutline(true);
        settingsPanelScroll.addView(panelCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        boolean useLargeText = UiKit.largeText(context);

        // Fila Exposicion
        evRow = new LinearLayout(context);
        evRow.setOrientation(useLargeText ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        evRow.setGravity(useLargeText ? Gravity.START : Gravity.CENTER_VERTICAL);
        evRow.setMinimumHeight(UiKit.dp(context, 48));
        evRow.setPadding(
                UiKit.dp(context, 14),
                UiKit.dp(context, 4),
                UiKit.dp(context, 8),
                UiKit.dp(context, 4));
        panelCard.addView(evRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView evTitle = UiKit.text(context, "Exposición", 14f, UiKit.TEXT, false);
        evTitle.setTypeface(UiKit.TYPEFACE_MEDIUM);
        if (useLargeText) {
            LinearLayout.LayoutParams evTitleLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            evTitleLp.topMargin = UiKit.dp(context, 6);
            evRow.addView(evTitle, evTitleLp);
        } else {
            LinearLayout.LayoutParams evTitleLp = new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1.0f);
            evTitleLp.setMarginEnd(UiKit.dp(context, 8));
            evRow.addView(evTitle, evTitleLp);
        }

        LinearLayout evStepper = new LinearLayout(context);
        evStepper.setOrientation(LinearLayout.HORIZONTAL);
        evStepper.setGravity(Gravity.CENTER_VERTICAL);
        evRow.addView(evStepper, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        evMinusButton = createStepButton(context, "\u2212", "Bajar exposición", v -> {
            if (this.listener != null) {
                this.listener.onExposure(-1);
            }
        });
        evStepper.addView(evMinusButton);

        evValueView = UiKit.text(context, "+0.0 EV", 14f, UiKit.TEXT, false);
        evValueView.setTypeface(UiKit.TYPEFACE_MEDIUM);
        evValueView.setFontFeatureSettings("tnum");
        evValueView.setGravity(Gravity.CENTER);
        evValueView.setPadding(UiKit.dp(context, 4), 0, UiKit.dp(context, 4), 0);
        evStepper.addView(evValueView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        evPlusButton = createStepButton(context, "+", "Subir exposición", v -> {
            if (this.listener != null) {
                this.listener.onExposure(1);
            }
        });
        evStepper.addView(evPlusButton);

        dividerAfterEv = UiKit.divider(context);
        panelCard.addView(dividerAfterEv);

        // Fila Cuadricula
        PanelValueRow gridRowParts = createPanelValueRow(
                context,
                "Cuadrícula",
                "No",
                useLargeText,
                v -> {
                    if (this.listener != null) {
                        this.listener.onGrid();
                    }
                });
        gridRow = gridRowParts.root;
        gridValueView = gridRowParts.value;
        panelCard.addView(gridRow);

        dividerAfterGrid = UiKit.divider(context);
        panelCard.addView(dividerAfterGrid);

        // Fila Apertura
        PanelValueRow apertureRowParts = createPanelValueRow(
                context,
                "Apertura",
                "f/Auto",
                useLargeText,
                v -> {
                    if (this.listener != null) {
                        this.listener.onAperture();
                    }
                });
        apertureRow = apertureRowParts.root;
        apertureValueView = apertureRowParts.value;
        panelCard.addView(apertureRow);

        // Cuenta atras centrada
        countdownView = new TextView(context);
        countdownView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 96f);
        countdownView.setTextColor(Color.WHITE);
        countdownView.setTypeface(UiKit.TYPEFACE_BOLD);
        countdownView.setIncludeFontPadding(false);
        countdownView.setGravity(Gravity.CENTER);
        countdownView.setShadowLayer(
                UiKit.dp(context, 8),
                0f,
                UiKit.dp(context, 2),
                0xCC000000);
        countdownView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        countdownView.setVisibility(View.GONE);
        middleArea.addView(countdownView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // --- Zona inferior (mensajes, zoom y barra de 3 columnas) ---
        LinearLayout bottomArea = new LinearLayout(context);
        bottomArea.setOrientation(LinearLayout.VERTICAL);
        bottomArea.setGravity(Gravity.CENTER_HORIZONTAL);
        hudRoot.addView(bottomArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Mensaje transitorio sobre el zoom
        messagePill = UiKit.text(context, "", 13.5f, UiKit.TEXT, false);
        messagePill.setTypeface(UiKit.TYPEFACE_MEDIUM);
        messagePill.setGravity(Gravity.CENTER);
        messagePill.setMaxLines(3);
        messagePill.setEllipsize(TextUtils.TruncateAt.END);
        messagePill.setBackground(UiKit.rounded(context, PANEL_BG, 20f));
        messagePill.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 8),
                UiKit.dp(context, 16),
                UiKit.dp(context, 8));
        messagePill.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        messagePill.setVisibility(View.GONE);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.gravity = Gravity.CENTER_HORIZONTAL;
        msgLp.setMargins(
                UiKit.dp(context, 16),
                0,
                UiKit.dp(context, 16),
                UiKit.dp(context, 8));
        bottomArea.addView(messagePill, msgLp);

        // Pildora de zoom centrada sobre la barra
        zoomContainer = new HorizontalScrollView(context);
        zoomContainer.setHorizontalScrollBarEnabled(false);
        zoomContainer.setOverScrollMode(View.OVER_SCROLL_NEVER);
        zoomContainer.setVisibility(View.GONE);
        LinearLayout.LayoutParams zoomContainerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        zoomContainerLp.gravity = Gravity.CENTER_HORIZONTAL;
        zoomContainerLp.setMargins(
                UiKit.dp(context, 16),
                0,
                UiKit.dp(context, 16),
                UiKit.dp(context, 10));
        bottomArea.addView(zoomContainer, zoomContainerLp);

        zoomPill = new LinearLayout(context);
        zoomPill.setOrientation(LinearLayout.HORIZONTAL);
        zoomPill.setGravity(Gravity.CENTER_VERTICAL);
        zoomPill.setBackground(UiKit.rounded(context, PILL_BG, 24f));
        zoomPill.setClipToOutline(true);
        zoomPill.setPadding(UiKit.dp(context, 4), 0, UiKit.dp(context, 4), 0);
        zoomContainer.addView(zoomPill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Barra inferior de 3 columnas
        bottomBar = new LinearLayout(context);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(BOTTOM_BAR_BG);
        bottomBar.setMinimumHeight(UiKit.dp(context, 132));
        bottomBar.setPadding(
                UiKit.dp(context, 12),
                UiKit.dp(context, 8),
                UiKit.dp(context, 12),
                UiKit.dp(context, 8));
        UiKit.applyInsets(bottomBar, false, false);
        bottomArea.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Columna 1: Cambiar lente
        LinearLayout switchCol = createBottomColumn(context);
        bottomBar.addView(switchCol);

        switchButton = new LinearLayout(context);
        switchButton.setOrientation(LinearLayout.VERTICAL);
        switchButton.setGravity(Gravity.CENTER);
        switchButton.setMinimumWidth(UiKit.dp(context, 48));
        switchButton.setMinimumHeight(UiKit.dp(context, 48));
        switchButton.setPadding(
                UiKit.dp(context, 8),
                UiKit.dp(context, 4),
                UiKit.dp(context, 8),
                UiKit.dp(context, 4));
        switchButton.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 16f));
        switchButton.setClickable(true);
        switchButton.setFocusable(true);
        switchButton.setContentDescription("Cambiar de lente");
        switchButton.setAccessibilityDelegate(BUTTON_DELEGATE);
        switchButton.setOnClickListener(v -> {
            if (this.listener != null) {
                this.listener.onSwitchLens();
            }
        });
        switchCol.addView(switchButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout switchCircle = new FrameLayout(context);
        switchCircle.setBackground(ovalDrawable(UiKit.RAISED, UiKit.LINE, UiKit.dp(context, 1)));
        switchCircle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        switchButton.addView(switchCircle, new LinearLayout.LayoutParams(
                UiKit.dp(context, 52),
                UiKit.dp(context, 52)));

        ImageView flipIcon = new ImageView(context);
        flipIcon.setImageResource(R.drawable.ic_ui_flip);
        flipIcon.setImageTintList(ColorStateList.valueOf(UiKit.TEXT));
        flipIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        switchCircle.addView(flipIcon, new FrameLayout.LayoutParams(
                UiKit.dp(context, 24),
                UiKit.dp(context, 24),
                Gravity.CENTER));

        TextView switchLabel = UiKit.text(context, "Cambiar", 12.5f, UiKit.TEXT, false);
        switchLabel.setTypeface(UiKit.TYPEFACE_MEDIUM);
        switchLabel.setGravity(Gravity.CENTER);
        switchLabel.setMaxLines(2);
        switchLabel.setEllipsize(TextUtils.TruncateAt.END);
        switchLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams switchLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        switchLabelLp.topMargin = UiKit.dp(context, 6);
        switchButton.addView(switchLabel, switchLabelLp);

        // Columna 2: Disparador
        LinearLayout shutterCol = createBottomColumn(context);
        bottomBar.addView(shutterCol);

        shutterButton = new FrameLayout(context);
        shutterButton.setBackground(createShutterDrawable(context));
        shutterButton.setClickable(true);
        shutterButton.setFocusable(true);
        shutterButton.setContentDescription("Tomar foto");
        shutterButton.setAccessibilityDelegate(BUTTON_DELEGATE);
        shutterButton.setOnClickListener(v -> {
            if (this.listener != null) {
                this.listener.onShutter();
            }
        });
        int shutterSize = UiKit.dp(context, 76);
        shutterCol.addView(shutterButton, new LinearLayout.LayoutParams(shutterSize, shutterSize));

        // Columna 3: Video
        LinearLayout videoCol = createBottomColumn(context);
        bottomBar.addView(videoCol);

        videoButton = new LinearLayout(context);
        videoButton.setOrientation(LinearLayout.VERTICAL);
        videoButton.setGravity(Gravity.CENTER);
        videoButton.setMinimumWidth(UiKit.dp(context, 48));
        videoButton.setMinimumHeight(UiKit.dp(context, 48));
        videoButton.setPadding(
                UiKit.dp(context, 8),
                UiKit.dp(context, 4),
                UiKit.dp(context, 8),
                UiKit.dp(context, 4));
        videoButton.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 16f));
        videoButton.setClickable(true);
        videoButton.setFocusable(true);
        videoButton.setContentDescription("Grabar video");
        videoButton.setAccessibilityDelegate(BUTTON_DELEGATE);
        videoButton.setOnClickListener(v -> {
            if (this.listener != null) {
                this.listener.onToggleVideo();
            }
        });
        videoCol.addView(videoButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        videoCircle = new FrameLayout(context);
        videoCircle.setBackground(ovalDrawable(UiKit.RAISED, UiKit.LINE, UiKit.dp(context, 1)));
        videoCircle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        videoButton.addView(videoCircle, new LinearLayout.LayoutParams(
                UiKit.dp(context, 52),
                UiKit.dp(context, 52)));

        videoIndicator = new View(context);
        videoIndicator.setBackground(ovalDrawable(UiKit.RED, 0, 0));
        videoCircle.addView(videoIndicator, new FrameLayout.LayoutParams(
                UiKit.dp(context, 20),
                UiKit.dp(context, 20),
                Gravity.CENTER));

        videoLabel = UiKit.text(context, "Video", 12.5f, UiKit.TEXT, false);
        videoLabel.setTypeface(UiKit.TYPEFACE_MEDIUM);
        videoLabel.setGravity(Gravity.CENTER);
        videoLabel.setMaxLines(2);
        videoLabel.setEllipsize(TextUtils.TruncateAt.END);
        videoLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams videoLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        videoLabelLp.topMargin = UiKit.dp(context, 6);
        videoButton.addView(videoLabel, videoLabelLp);

        // 3. Superposicion de permiso de camara
        permissionOverlay = new ScrollView(context);
        permissionOverlay.setFillViewport(true);
        permissionOverlay.setBackgroundColor(UiKit.BG);
        permissionOverlay.setClickable(true);
        permissionOverlay.setFocusable(true);
        permissionOverlay.setVisibility(View.GONE);
        UiKit.applyInsets(permissionOverlay, true, false);
        addView(permissionOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout permissionContent = new LinearLayout(context);
        permissionContent.setOrientation(LinearLayout.VERTICAL);
        permissionContent.setGravity(Gravity.CENTER);
        int permPad = UiKit.dp(context, 24);
        permissionContent.setPadding(permPad, permPad, permPad, permPad);
        permissionOverlay.addView(permissionContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        blockingTitleView = UiKit.title(context, "Necesitamos permiso para la cámara");
        blockingTitleView.setGravity(Gravity.CENTER_HORIZONTAL);
        permissionContent.addView(blockingTitleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        blockingHelpView = UiKit.text(
                context,
                "Solo para revisar las lentes y tomar fotos.",
                15f,
                UiKit.MUTED,
                false);
        blockingHelpView.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams permHelpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        permHelpLp.topMargin = UiKit.dp(context, 10);
        permissionContent.addView(blockingHelpView, permHelpLp);

        blockingButtonSlot = new FrameLayout(context);
        LinearLayout.LayoutParams grantLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        grantLp.topMargin = UiKit.dp(context, 24);
        permissionContent.addView(blockingButtonSlot, grantLp);

        // Estado inicial consistente
        renderLens("", false);
        renderTimer(0);
        renderGrid(CameraViewerMath.GridMode.OFF);
        renderCapabilities(null);
        renderCountdown(0);
        renderRecording(false, null, true);
        renderPermissionNeeded(false);
        renderNoLens(false);
        showMessage(null);
    }

    public TextureView getPreview() {
        return textureView;
    }

    public void renderCapabilities(UniversalCameraController.ViewerCapabilities caps) {
        if (caps == null) {
            flashButton.setVisibility(View.GONE);
            evRow.setVisibility(View.GONE);
            apertureRow.setVisibility(View.GONE);
            canEvDecrease = false;
            canEvIncrease = false;
            clearZoomStops();
            updatePanelDividers();
            updateControlStates();
            return;
        }

        // Flash
        if (caps.flashAvailable) {
            flashButton.setVisibility(View.VISIBLE);
            applyFlashVisual(caps.activeFlashMode);
        } else {
            flashButton.setVisibility(View.GONE);
        }

        // Exposicion
        if (caps.evCaps != null && caps.evCaps.supported) {
            evRow.setVisibility(View.VISIBLE);
            int clampedEv = CameraViewerMath.clampEvIndex(caps.activeEvIndex, caps.evCaps);
            String evText = CameraViewerMath.formatEvValue(clampedEv, caps.evCaps);
            evValueView.setText(evText);
            evValueView.setTextColor(clampedEv != 0 ? UiKit.BLUE_TEXT : UiKit.TEXT);
            evMinusButton.setContentDescription("Bajar exposición, actual " + evText);
            evPlusButton.setContentDescription("Subir exposición, actual " + evText);
            canEvDecrease = clampedEv > caps.evCaps.minIndex;
            canEvIncrease = clampedEv < caps.evCaps.maxIndex;
        } else {
            evRow.setVisibility(View.GONE);
            canEvDecrease = false;
            canEvIncrease = false;
        }

        // Apertura
        if (caps.apertureCaps != null && caps.apertureCaps.variableApertureSupported) {
            apertureRow.setVisibility(View.VISIBLE);
            String label = CameraViewerMath.formatApertureLabel(caps.activeAperture, caps.apertureCaps);
            float sanitized = CameraViewerMath.sanitizeApertureSelection(caps.activeAperture, caps.apertureCaps);
            apertureValueView.setText(label);
            apertureValueView.setTextColor(sanitized > 0.0f ? UiKit.BLUE_TEXT : UiKit.MUTED);
            apertureRow.setContentDescription(
                    "Apertura: " + (sanitized > 0.0f ? label : "automática"));
        } else {
            apertureRow.setVisibility(View.GONE);
        }

        // Zoom
        renderZoomStops(caps.zoomCaps, caps.activeZoom);

        updatePanelDividers();
        updateControlStates();
    }

    public void renderLens(String name, boolean canSwitch) {
        this.canSwitch = canSwitch;
        this.currentLensName = (name != null) ? name.trim() : "";

        if (currentLensName.isEmpty()) {
            lensPill.setText("");
            lensPill.setVisibility(View.INVISIBLE);
            lensPill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            switchButton.setContentDescription("Cambiar de lente");
        } else {
            lensPill.setText(currentLensName);
            lensPill.setVisibility(View.VISIBLE);
            lensPill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            lensPill.setContentDescription("Lente actual: " + currentLensName);
            switchButton.setContentDescription("Cambiar de lente, actual " + currentLensName);
        }

        switchButton.setVisibility(canSwitch ? View.VISIBLE : View.INVISIBLE);
        switchButton.setFocusable(canSwitch);
        updateControlStates();
    }

    public void renderTimer(int seconds) {
        int safeSeconds = Math.max(0, seconds);
        if (safeSeconds > 0) {
            timerLabel.setText(safeSeconds + " s");
            timerLabel.setVisibility(View.VISIBLE);
            timerLabel.setTextColor(UiKit.BLUE_TEXT);
            timerIcon.setImageTintList(ColorStateList.valueOf(UiKit.BLUE_TEXT));
            timerButton.setContentDescription("Temporizador: " + safeSeconds + " segundos");
        } else {
            timerLabel.setText("");
            timerLabel.setVisibility(View.GONE);
            timerIcon.setImageTintList(ColorStateList.valueOf(UiKit.TEXT));
            timerButton.setContentDescription("Temporizador: desactivado");
        }
    }

    public void renderGrid(CameraViewerMath.GridMode mode) {
        CameraViewerMath.GridMode resolved = (mode != null) ? mode : CameraViewerMath.GridMode.OFF;
        gridOverlay.setGridMode(resolved);

        String label;
        switch (resolved) {
            case RULE_OF_THIRDS:
                label = "3 \u00d7 3";
                break;
            case CROSSHAIR:
                label = "Cruz";
                break;
            case OFF:
            default:
                label = "No";
                break;
        }
        gridValueView.setText(label);
        gridValueView.setTextColor(resolved == CameraViewerMath.GridMode.OFF ? UiKit.MUTED : UiKit.BLUE_TEXT);
        gridRow.setContentDescription("Cuadrícula: " + label);
    }

    public void renderCountdown(int secondsRemaining) {
        if (secondsRemaining > 0) {
            countdownActive = true;
            countdownView.setText(String.valueOf(secondsRemaining));
            countdownView.setVisibility(View.VISIBLE);
            shutterButton.setContentDescription("Cancelar");
            setSettingsPanelOpen(false);
        } else {
            countdownActive = false;
            countdownView.setText("");
            countdownView.setVisibility(View.GONE);
            shutterButton.setContentDescription("Tomar foto");
        }
        updateControlStates();
    }

    public void renderRecording(boolean recording, String elapsed, boolean withAudio) {
        isRecording = recording;
        if (recording) {
            String safeElapsed = (elapsed != null && !elapsed.trim().isEmpty()) ? elapsed.trim() : "00:00";
            String display = withAudio ? safeElapsed : (safeElapsed + " \u00b7 Sin sonido");
            recordingText.setText(display);
            recordingPill.setContentDescription(
                    withAudio
                            ? ("Grabando " + safeElapsed)
                            : ("Grabando " + safeElapsed + ", sin sonido"));
            recordingPill.setVisibility(View.VISIBLE);

            videoCircle.setBackground(ovalDrawable(UiKit.RAISED, UiKit.RED, UiKit.dp(getContext(), 1)));
            videoIndicator.setBackground(UiKit.rounded(getContext(), UiKit.RED, 4f));
            videoLabel.setText("Detener");
            videoButton.setContentDescription("Detener grabación");
            setSettingsPanelOpen(false);
        } else {
            recordingPill.setVisibility(View.GONE);
            videoCircle.setBackground(ovalDrawable(UiKit.RAISED, UiKit.LINE, UiKit.dp(getContext(), 1)));
            videoIndicator.setBackground(ovalDrawable(UiKit.RED, 0, 0));
            videoLabel.setText("Video");
            videoButton.setContentDescription("Grabar video");
        }
        updateControlStates();
    }

    public void renderPermissionNeeded(boolean needed) {
        permissionNeeded = needed;
        updateBlockingOverlay();
    }

    public void renderNoLens(boolean empty) {
        noLensNeeded = empty;
        updateBlockingOverlay();
    }

    private void updateBlockingOverlay() {
        int targetMode = permissionNeeded ? 1 : (noLensNeeded ? 2 : 0);
        boolean blocking = (targetMode != 0);
        permissionOverlay.setVisibility(blocking ? View.VISIBLE : View.GONE);
        hudRoot.setImportantForAccessibility(blocking
                ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (blocking) {
            setSettingsPanelOpen(false);
        }
        if (targetMode == 0 || targetMode == renderedBlockingMode) {
            return;
        }
        renderedBlockingMode = targetMode;
        blockingButtonSlot.removeAllViews();
        Context ctx = getContext();
        if (targetMode == 1) {
            blockingTitleView.setText("Necesitamos permiso para la cámara");
            blockingHelpView.setText("Solo para revisar las lentes y tomar fotos.");
            LinearLayout grantButton = UiKit.primaryButton(ctx, R.drawable.ic_ui_camera, "Dar permiso");
            grantButton.setOnClickListener(v -> {
                if (this.listener != null) {
                    this.listener.onGrantPermission();
                }
            });
            blockingButtonSlot.addView(grantButton, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            blockingTitleView.setText("No hay lentes para usar aquí");
            blockingHelpView.setText("Actívalas en Ajustes, en Lentes.");
            LinearLayout lensesButton = UiKit.primaryButton(ctx, R.drawable.ic_ui_settings, "Abrir Lentes");
            lensesButton.setOnClickListener(v -> {
                if (this.listener != null) {
                    this.listener.onOpenLenses();
                }
            });
            blockingButtonSlot.addView(lensesButton, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    public void showMessage(String message) {
        removeCallbacks(hideMessageRunnable);
        if (message == null || message.trim().isEmpty()) {
            messagePill.setText("");
            messagePill.setVisibility(View.GONE);
            return;
        }
        String clean = message.trim();
        messagePill.setText(clean);
        messagePill.setContentDescription(clean);
        messagePill.setVisibility(View.VISIBLE);
        postDelayed(hideMessageRunnable, MESSAGE_DURATION_MS);
    }

    public void applyPreviewTransform(int previewW, int previewH, int displayRotation) {
        lastPreviewWidth = previewW;
        lastPreviewHeight = previewH;
        lastDisplayRotation = displayRotation;
        updatePreviewTransform();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (w > 0 && h > 0) {
            applyOrientationLayout(w > h);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(hideMessageRunnable);
        super.onDetachedFromWindow();
    }

    private void applyOrientationLayout(boolean landscape) {
        if (lastLandscape != null && lastLandscape == landscape) {
            return;
        }
        lastLandscape = landscape;
        bottomBar.setMinimumHeight(UiKit.dp(getContext(), landscape ? 96 : 132));
    }

    private void toggleSettingsPanel() {
        setSettingsPanelOpen(!panelOpen);
    }

    private void setSettingsPanelOpen(boolean open) {
        panelOpen = open;
        settingsPanelScroll.setVisibility(open ? View.VISIBLE : View.GONE);
        settingsIcon.setImageTintList(ColorStateList.valueOf(open ? UiKit.BLUE_TEXT : UiKit.TEXT));
        settingsButton.setContentDescription(
                open ? "Ajustes de cámara: abiertos" : "Ajustes de cámara: cerrados");
    }

    private void applyFlashVisual(CameraViewerMath.FlashMode mode) {
        CameraViewerMath.FlashMode resolved = (mode != null) ? mode : CameraViewerMath.FlashMode.OFF;
        switch (resolved) {
            case AUTO:
                flashIcon.setImageResource(R.drawable.ic_ui_flash);
                flashIcon.setImageTintList(ColorStateList.valueOf(UiKit.BLUE_TEXT));
                flashLabel.setText("Auto");
                flashLabel.setTextColor(UiKit.BLUE_TEXT);
                flashLabel.setVisibility(View.VISIBLE);
                flashButton.setContentDescription("Flash: automático");
                break;
            case ON:
                flashIcon.setImageResource(R.drawable.ic_ui_flash);
                flashIcon.setImageTintList(ColorStateList.valueOf(UiKit.BLUE_TEXT));
                flashLabel.setText("Sí");
                flashLabel.setTextColor(UiKit.BLUE_TEXT);
                flashLabel.setVisibility(View.VISIBLE);
                flashButton.setContentDescription("Flash: activado");
                break;
            case TORCH:
                flashIcon.setImageResource(R.drawable.ic_ui_flash);
                flashIcon.setImageTintList(ColorStateList.valueOf(UiKit.BLUE_TEXT));
                flashLabel.setText("Luz");
                flashLabel.setTextColor(UiKit.BLUE_TEXT);
                flashLabel.setVisibility(View.VISIBLE);
                flashButton.setContentDescription("Flash: luz fija");
                break;
            case OFF:
            default:
                flashIcon.setImageResource(R.drawable.ic_ui_flash_off);
                flashIcon.setImageTintList(ColorStateList.valueOf(UiKit.TEXT));
                flashLabel.setText("");
                flashLabel.setVisibility(View.GONE);
                flashButton.setContentDescription("Flash: desactivado");
                break;
        }
    }

    private void renderZoomStops(CameraViewerMath.ZoomCapabilities zoomCaps, float activeZoom) {
        if (zoomCaps == null) {
            clearZoomStops();
            return;
        }
        float[] rawStops = CameraViewerMath.presetZoomStops(zoomCaps);
        int count = Math.min(rawStops.length, MAX_ZOOM_STOPS);
        if (count < 2) {
            clearZoomStops();
            return;
        }

        float[] stops = new float[count];
        System.arraycopy(rawStops, 0, stops, 0, count);

        if (!sameZoomStops(renderedZoomStops, stops)) {
            rebuildZoomButtons(stops);
        }

        int closestIdx = 0;
        float bestDiff = Float.MAX_VALUE;
        for (int i = 0; i < stops.length; i++) {
            float diff = Math.abs(stops[i] - activeZoom);
            if (diff < bestDiff) {
                bestDiff = diff;
                closestIdx = i;
            }
        }

        for (int i = 0; i < zoomStopItems.length; i++) {
            boolean selected = (i == closestIdx);
            ZoomStopItem item = zoomStopItems[i];
            item.root.setSelected(selected);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                item.root.setStateDescription(selected ? STATE_SELECTED : null);
            }
            item.root.setContentDescription(
                    selected ? ("Zoom " + item.label + ", seleccionado") : ("Zoom " + item.label));

            if (selected) {
                item.chip.setBackground(UiKit.rounded(getContext(), UiKit.TEXT, 20f));
                item.text.setTextColor(UiKit.BG);
                item.text.setTypeface(UiKit.TYPEFACE_BOLD);
            } else {
                item.chip.setBackground(null);
                item.text.setTextColor(UiKit.TEXT);
                item.text.setTypeface(UiKit.TYPEFACE_MEDIUM);
            }
        }

        zoomContainer.setVisibility(View.VISIBLE);
    }

    private void clearZoomStops() {
        renderedZoomStops = new float[0];
        zoomStopItems = new ZoomStopItem[0];
        zoomPill.removeAllViews();
        zoomContainer.setVisibility(View.GONE);
    }

    private void rebuildZoomButtons(float[] stops) {
        renderedZoomStops = stops.clone();
        zoomStopItems = new ZoomStopItem[stops.length];
        zoomPill.removeAllViews();

        Context context = getContext();
        int touchSize = UiKit.dp(context, 48);
        int chipMinW = UiKit.dp(context, 44);
        int chipMinH = UiKit.dp(context, 40);
        int padH = UiKit.dp(context, 2);
        int padV = UiKit.dp(context, 4);

        for (int i = 0; i < stops.length; i++) {
            final float stopValue = stops[i];
            final String label = CameraViewerMath.formatZoomLabel(stopValue);

            FrameLayout button = new FrameLayout(context);
            button.setMinimumWidth(touchSize);
            button.setMinimumHeight(touchSize);
            button.setPadding(padH, padV, padH, padV);
            button.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 20f));
            button.setClickable(true);
            button.setFocusable(true);
            button.setContentDescription("Zoom " + label);
            button.setAccessibilityDelegate(BUTTON_DELEGATE);
            button.setOnClickListener(v -> {
                if (this.listener != null) {
                    this.listener.onZoom(stopValue);
                }
            });

            FrameLayout chip = new FrameLayout(context);
            chip.setMinimumWidth(chipMinW);
            chip.setMinimumHeight(chipMinH);
            chip.setPadding(UiKit.dp(context, 8), UiKit.dp(context, 4), UiKit.dp(context, 8), UiKit.dp(context, 4));
            chip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            button.addView(chip, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));

            TextView labelView = UiKit.text(context, label, 13f, UiKit.TEXT, false);
            labelView.setTypeface(UiKit.TYPEFACE_MEDIUM);
            labelView.setGravity(Gravity.CENTER);
            labelView.setSingleLine(true);
            labelView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            chip.addView(labelView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));

            zoomPill.addView(button, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            zoomStopItems[i] = new ZoomStopItem(button, chip, labelView, label);
        }
    }

    private void updatePanelDividers() {
        boolean evVisible = evRow.getVisibility() == View.VISIBLE;
        boolean gridVisible = gridRow.getVisibility() == View.VISIBLE;
        boolean apertureVisible = apertureRow.getVisibility() == View.VISIBLE;

        dividerAfterEv.setVisibility(evVisible && (gridVisible || apertureVisible) ? View.VISIBLE : View.GONE);
        dividerAfterGrid.setVisibility(gridVisible && apertureVisible ? View.VISIBLE : View.GONE);
    }

    private void updateControlStates() {
        boolean shutterEnabled = !isRecording;
        boolean videoEnabled = !countdownActive;
        boolean switchEnabled = canSwitch && !countdownActive && !isRecording;
        boolean flashEnabled = !countdownActive;
        boolean timerEnabled = !countdownActive && !isRecording;
        boolean settingsEnabled = !countdownActive && !isRecording;
        boolean zoomEnabled = !countdownActive;
        boolean panelControlsEnabled = !countdownActive && !isRecording;

        UiKit.setButtonEnabled(shutterButton, shutterEnabled);
        UiKit.setButtonEnabled(videoButton, videoEnabled);
        UiKit.setButtonEnabled(switchButton, switchEnabled);
        UiKit.setButtonEnabled(flashButton, flashEnabled);
        UiKit.setButtonEnabled(timerButton, timerEnabled);
        UiKit.setButtonEnabled(settingsButton, settingsEnabled);

        UiKit.setButtonEnabled(evMinusButton, panelControlsEnabled && canEvDecrease);
        UiKit.setButtonEnabled(evPlusButton, panelControlsEnabled && canEvIncrease);
        UiKit.setButtonEnabled(gridRow, panelControlsEnabled);
        UiKit.setButtonEnabled(apertureRow, panelControlsEnabled);

        for (ZoomStopItem item : zoomStopItems) {
            UiKit.setButtonEnabled(item.root, zoomEnabled);
        }
    }

    private void updatePreviewTransform() {
        Matrix matrix = computeTransform(
                textureView.getWidth(),
                textureView.getHeight(),
                lastPreviewWidth,
                lastPreviewHeight,
                lastDisplayRotation);
        textureView.setTransform(matrix);
    }

    private static Matrix computeTransform(
            int viewW,
            int viewH,
            int previewW,
            int previewH,
            int displayRotation
    ) {
        Matrix matrix = new Matrix();
        if (viewW <= 0 || viewH <= 0 || previewW <= 0 || previewH <= 0) {
            return matrix;
        }
        PreviewTransform transform = PreviewTransform.centerCrop(
                viewW, viewH, previewW, previewH, displayRotation);
        float cx = viewW * 0.5f;
        float cy = viewH * 0.5f;
        matrix.postScale(transform.scaleX, transform.scaleY, cx, cy);
        if (transform.rotationDegrees != 0) {
            matrix.postRotate(transform.rotationDegrees, cx, cy);
        }
        return matrix;
    }

    private static boolean sameZoomStops(float[] a, float[] b) {
        if (a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i] - b[i]) > ZOOM_STOP_EPSILON) {
                return false;
            }
        }
        return true;
    }

    private static TopIconControl createTopIconControl(
            Context context,
            int iconRes,
            String description,
            OnClickListener onClick
    ) {
        int minSize = UiKit.dp(context, 48);
        LinearLayout button = new LinearLayout(context);
        button.setOrientation(LinearLayout.VERTICAL);
        button.setGravity(Gravity.CENTER);
        button.setMinimumWidth(minSize);
        button.setMinimumHeight(minSize);
        button.setPadding(
                UiKit.dp(context, 8),
                UiKit.dp(context, 4),
                UiKit.dp(context, 8),
                UiKit.dp(context, 4));
        button.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 20f));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(description);
        button.setAccessibilityDelegate(BUTTON_DELEGATE);
        button.setOnClickListener(onClick);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(UiKit.TEXT));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        button.addView(icon, new LinearLayout.LayoutParams(
                UiKit.dp(context, 22),
                UiKit.dp(context, 22)));

        TextView label = UiKit.text(context, "", 11f, UiKit.TEXT, false);
        label.setTypeface(UiKit.TYPEFACE_MEDIUM);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setVisibility(View.GONE);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = UiKit.dp(context, 2);
        button.addView(label, labelLp);

        return new TopIconControl(button, icon, label);
    }

    private static TextView createStepButton(
            Context context,
            String symbol,
            String description,
            OnClickListener onClick
    ) {
        int size = UiKit.dp(context, 48);
        TextView button = new TextView(context);
        button.setText(symbol);
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20f);
        button.setTextColor(UiKit.TEXT);
        button.setTypeface(UiKit.TYPEFACE_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setMinimumWidth(size);
        button.setMinimumHeight(size);
        button.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 24f));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(description);
        button.setAccessibilityDelegate(BUTTON_DELEGATE);
        button.setOnClickListener(onClick);
        button.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return button;
    }

    private static PanelValueRow createPanelValueRow(
            Context context,
            String title,
            String initialValue,
            boolean stacked,
            OnClickListener onClick
    ) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(stacked ? Gravity.START : Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(UiKit.dp(context, 48));
        row.setPadding(
                UiKit.dp(context, 14),
                UiKit.dp(context, 10),
                UiKit.dp(context, 14),
                UiKit.dp(context, 10));
        row.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 0f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setAccessibilityDelegate(BUTTON_DELEGATE);
        row.setOnClickListener(onClick);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleView = UiKit.text(context, title, 14f, UiKit.TEXT, false);
        titleView.setTypeface(UiKit.TYPEFACE_MEDIUM);
        titleView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (stacked) {
            row.addView(titleView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1.0f);
            titleLp.setMarginEnd(UiKit.dp(context, 12));
            row.addView(titleView, titleLp);
        }

        TextView valueView = UiKit.text(context, initialValue, 14f, UiKit.MUTED, false);
        valueView.setTypeface(UiKit.TYPEFACE_MEDIUM);
        valueView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (stacked) {
            valueLp.topMargin = UiKit.dp(context, 2);
        }
        row.addView(valueView, valueLp);

        return new PanelValueRow(row, valueView);
    }

    private static LinearLayout createBottomColumn(Context context) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f));
        return col;
    }

    private static Drawable createShutterDrawable(Context context) {
        int ringStroke = UiKit.dp(context, 3);
        int innerInset = UiKit.dp(context, 6);

        GradientDrawable outerRing = new GradientDrawable();
        outerRing.setShape(GradientDrawable.OVAL);
        outerRing.setColor(Color.TRANSPARENT);
        outerRing.setStroke(ringStroke, Color.WHITE);

        GradientDrawable innerDisc = new GradientDrawable();
        innerDisc.setShape(GradientDrawable.OVAL);
        innerDisc.setColor(Color.WHITE);

        LayerDrawable layers = new LayerDrawable(new Drawable[]{outerRing, innerDisc});
        layers.setLayerInset(1, innerInset, innerInset, innerInset, innerInset);

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);

        return new RippleDrawable(ColorStateList.valueOf(SHUTTER_RIPPLE), layers, mask);
    }

    private static GradientDrawable ovalDrawable(int fillColor, int strokeColor, int strokePx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fillColor);
        if (strokeColor != 0 && strokePx > 0) {
            drawable.setStroke(strokePx, strokeColor);
        }
        return drawable;
    }

    private static GradientDrawable roundedWithStroke(
            Context context,
            int fillColor,
            int strokeColor,
            float strokeDp,
            float radiusDp
    ) {
        GradientDrawable drawable = UiKit.rounded(context, fillColor, radiusDp);
        drawable.setStroke(Math.max(1, UiKit.dp(context, Math.round(strokeDp))), strokeColor);
        return drawable;
    }

    private static final class TopIconControl {
        final LinearLayout root;
        final ImageView icon;
        final TextView label;

        TopIconControl(LinearLayout root, ImageView icon, TextView label) {
            this.root = root;
            this.icon = icon;
            this.label = label;
        }
    }

    private static final class PanelValueRow {
        final LinearLayout root;
        final TextView value;

        PanelValueRow(LinearLayout root, TextView value) {
            this.root = root;
            this.value = value;
        }
    }

    private static final class ZoomStopItem {
        final FrameLayout root;
        final FrameLayout chip;
        final TextView text;
        final String label;

        ZoomStopItem(FrameLayout root, FrameLayout chip, TextView text, String label) {
            this.root = root;
            this.chip = chip;
            this.text = text;
            this.label = label;
        }
    }
}
