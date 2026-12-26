package com.s23plus.camera;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pantalla pasiva de Ajustes con vista principal y cinco páginas internas.
 */
public final class SettingsScreen extends FrameLayout {

    public enum Page {
        MAIN,
        SIDE_BUTTON,
        SHORTCUTS,
        LENSES,
        BACKUP,
        PRIVACY
    }

    public static final class TileOption {
        public final String action;
        public final String label;

        public TileOption(String action, String label) {
            this.action = (action != null) ? action : "";
            this.label = (label != null) ? label : "";
        }
    }

    public static final class Model {
        public final List<OneUiAssistantGuide.AssistantStep> steps;
        public final Set<String> completedStepIds;
        public final List<TileOption> tileOptions;
        public final String selectedTileAction;
        public final List<DiscoveredSensor> sensors;
        public final Set<String> selectedSensorIds;
        public final SamsungModelDatabase.ModelProfile profile;
        public final boolean checking;
        public final boolean samsungCameraInstalled;
        public final String technicalInfo;

        public Model(
                List<OneUiAssistantGuide.AssistantStep> steps,
                Set<String> completedStepIds,
                List<TileOption> tileOptions,
                String selectedTileAction,
                List<DiscoveredSensor> sensors,
                Set<String> selectedSensorIds,
                SamsungModelDatabase.ModelProfile profile,
                boolean checking,
                boolean samsungCameraInstalled,
                String technicalInfo
        ) {
            List<OneUiAssistantGuide.AssistantStep> cleanSteps = new ArrayList<>();
            if (steps != null) {
                for (OneUiAssistantGuide.AssistantStep step : steps) {
                    if (step != null) {
                        cleanSteps.add(step);
                    }
                }
            }
            this.steps = Collections.unmodifiableList(cleanSteps);
            this.completedStepIds = (completedStepIds != null)
                    ? Collections.unmodifiableSet(new LinkedHashSet<>(completedStepIds))
                    : Collections.emptySet();

            List<TileOption> cleanOptions = new ArrayList<>();
            if (tileOptions != null) {
                for (TileOption option : tileOptions) {
                    if (option != null) {
                        cleanOptions.add(option);
                    }
                }
            }
            this.tileOptions = Collections.unmodifiableList(cleanOptions);
            this.selectedTileAction = (selectedTileAction != null) ? selectedTileAction : "";

            List<DiscoveredSensor> cleanSensors = new ArrayList<>();
            if (sensors != null) {
                for (DiscoveredSensor sensor : sensors) {
                    if (sensor != null) {
                        cleanSensors.add(sensor);
                    }
                }
            }
            this.sensors = Collections.unmodifiableList(cleanSensors);
            this.selectedSensorIds = (selectedSensorIds != null)
                    ? Collections.unmodifiableSet(new LinkedHashSet<>(selectedSensorIds))
                    : Collections.unmodifiableSet(SensorSelectionState.defaultSelectedIds(cleanSensors));
            this.profile = profile;
            this.checking = checking;
            this.samsungCameraInstalled = samsungCameraInstalled;
            this.technicalInfo = (technicalInfo != null) ? technicalInfo : "";
        }
    }

    public interface Listener {
        void onStepAction(OneUiAssistantGuide.AssistantStep step);
        void onStepDone(String stepId, boolean done);
        void onPinShortcut();
        void onTileActionChosen(String action);
        void onLensToggled(String sensorId, boolean selected);
        void onCheckLenses();
        void onSaveBackup();
        void onRestoreBackup();
        void onSupport();
        void onOpenPolicy();
        void onPageChanged(Page page);
    }

    private static final int[][] CHECK_STATES = {
            {android.R.attr.state_checked},
            {}
    };

    private final Listener listener;
    private final Map<Page, ScrollView> pageScrolls = new EnumMap<>(Page.class);
    private final Map<Page, TextView> pageTitles = new EnumMap<>(Page.class);

    private Page currentPage = Page.MAIN;
    private Model lastModel;
    private boolean bindingModel = false;

    // SIDE_BUTTON refs
    private View sideButtonRow;
    private View sideButtonDivider;
    private TextView sideNoSamsungView;
    private LinearLayout sideActiveContainer;
    private TextView sideProgressView;
    private LinearLayout sideStepsContainer;
    private final List<StepCardHolder> stepCardHolders = new ArrayList<>();
    private final List<String> renderedStepIds = new ArrayList<>();

    // SHORTCUTS refs
    private LinearLayout tileOptionsGroup;
    private final List<RadioButton> tileRadioButtons = new ArrayList<>();
    private final List<String> renderedTileActions = new ArrayList<>();

    // LENSES refs
    private LinearLayout lensesGroup;
    private LinearLayout checkLensesButton;
    private TextView technicalBodyView;
    private ImageView technicalChevronView;
    private View technicalDividerView;
    private LinearLayout technicalHeaderRow;
    private boolean technicalExpanded = false;
    private boolean lensesRenderedOnce = false;
    private final List<LensRowHolder> lensRowHolders = new ArrayList<>();
    private final List<String> renderedLensSignature = new ArrayList<>();

    public SettingsScreen(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setBackgroundColor(UiKit.BG);

        buildMainPage(context);
        buildSideButtonPage(context);
        buildShortcutsPage(context);
        buildLensesPage(context);
        buildBackupPage(context);
        buildPrivacyPage(context);

        showOnlyPage(Page.MAIN);
    }

    public void open(Page page) {
        Page target = (page != null) ? page : Page.MAIN;
        boolean changed = (target != currentPage);
        currentPage = target;
        showOnlyPage(target);

        ScrollView scroll = pageScrolls.get(target);
        if (scroll != null) {
            scroll.scrollTo(0, 0);
            scroll.post(() -> scroll.scrollTo(0, 0));
        }

        if (lastModel != null) {
            renderPage(target, lastModel);
        }

        TextView title = pageTitles.get(target);
        if (title != null) {
            title.post(() -> {
                if (title.isAttachedToWindow()) {
                    title.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
                    title.performAccessibilityAction(
                            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,
                            null);
                }
            });
        }

        if (changed && listener != null) {
            listener.onPageChanged(currentPage);
        }
    }

    public Page getPage() {
        return currentPage;
    }

    public boolean goBack() {
        if (currentPage == Page.MAIN) {
            return false;
        }
        open(Page.MAIN);
        return true;
    }

    public void render(Model model) {
        lastModel = model;
        if (model == null) {
            return;
        }
        int rowVisibility = model.samsungCameraInstalled ? VISIBLE : GONE;
        sideButtonRow.setVisibility(rowVisibility);
        sideButtonDivider.setVisibility(rowVisibility);
        renderPage(currentPage, model);
    }

    private void showOnlyPage(Page visiblePage) {
        for (Map.Entry<Page, ScrollView> entry : pageScrolls.entrySet()) {
            entry.getValue().setVisibility(entry.getKey() == visiblePage ? VISIBLE : GONE);
        }
    }

    private void renderPage(Page page, Model model) {
        if (model == null) {
            return;
        }
        bindingModel = true;
        try {
            switch (page) {
                case SIDE_BUTTON:
                    renderSideButtonPage(model);
                    break;
                case SHORTCUTS:
                    renderShortcutsPage(model);
                    break;
                case LENSES:
                    renderLensesPage(model);
                    break;
                case MAIN:
                case BACKUP:
                case PRIVACY:
                default:
                    break;
            }
        } finally {
            bindingModel = false;
        }
    }

    private LinearLayout createPageContainer(Context context, Page page) {
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(UiKit.BG);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(
                UiKit.dp(context, 20),
                UiKit.dp(context, 16),
                UiKit.dp(context, 20),
                UiKit.dp(context, 24));
        UiKit.applyInsets(scroll, true, false);

        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        pageScrolls.put(page, scroll);
        return content;
    }

    private TextView addSubpageHeader(Context context, LinearLayout content, Page page, String titleText) {
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.bottomMargin = UiKit.dp(context, 16);

        ImageButton backBtn = UiKit.roundButton(context, R.drawable.ic_ui_back, "Volver");
        backBtn.setOnClickListener(v -> goBack());
        bar.addView(backBtn);

        TextView title = UiKit.text(context, titleText, 22f, UiKit.TEXT, true);
        title.setAccessibilityHeading(true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f);
        titleLp.setMarginStart(UiKit.dp(context, 12));
        bar.addView(title, titleLp);

        content.addView(bar, barLp);
        pageTitles.put(page, title);
        return title;
    }

    // -------------------------------------------------------------------------
    // Página MAIN
    // -------------------------------------------------------------------------

    private void buildMainPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.MAIN);

        TextView title = UiKit.title(context, "Ajustes");
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = UiKit.dp(context, 18);
        content.addView(title, titleLp);
        pageTitles.put(Page.MAIN, title);

        // Grupo 1: Abrir más rápido
        content.addView(UiKit.sectionTitle(context, "Abrir más rápido"));
        LinearLayout quickGroup = UiKit.group(context);
        sideButtonRow = UiKit.row(
                context,
                R.drawable.ic_ui_side_button,
                UiKit.Tone.BLUE,
                "Botón lateral",
                "Te guiamos paso a paso",
                v -> open(Page.SIDE_BUTTON));
        quickGroup.addView(sideButtonRow);
        sideButtonDivider = UiKit.divider(context);
        quickGroup.addView(sideButtonDivider);
        quickGroup.addView(UiKit.row(
                context,
                R.drawable.ic_ui_shortcut,
                UiKit.Tone.BLUE,
                "Accesos directos",
                "Inicio y panel rápido",
                v -> open(Page.SHORTCUTS)));
        content.addView(quickGroup);

        // Grupo 2: Tu teléfono
        TextView phoneSection = UiKit.sectionTitle(context, "Tu teléfono");
        LinearLayout.LayoutParams sectionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionLp.topMargin = UiKit.dp(context, 20);
        content.addView(phoneSection, sectionLp);

        LinearLayout phoneGroup = UiKit.group(context);
        phoneGroup.addView(UiKit.row(
                context,
                R.drawable.ic_ui_camera,
                UiKit.Tone.GREEN,
                "Lentes",
                "Elegir, revisar y ver detalles",
                v -> open(Page.LENSES)));
        phoneGroup.addView(UiKit.divider(context));
        phoneGroup.addView(UiKit.row(
                context,
                R.drawable.ic_ui_backup,
                UiKit.Tone.GREEN,
                "Copia del diagnóstico",
                "Guardar o restaurar",
                v -> open(Page.BACKUP)));
        content.addView(phoneGroup);

        // Grupo 3: El proyecto
        TextView projectSection = UiKit.sectionTitle(context, "El proyecto");
        LinearLayout.LayoutParams projectSectionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        projectSectionLp.topMargin = UiKit.dp(context, 20);
        content.addView(projectSection, projectSectionLp);

        LinearLayout projectGroup = UiKit.group(context);
        projectGroup.addView(UiKit.row(
                context,
                R.drawable.ic_ui_heart,
                UiKit.Tone.BLUE,
                "Apoyar el proyecto",
                "Se abre en tu navegador",
                v -> {
                    if (listener != null) {
                        listener.onSupport();
                    }
                }));
        projectGroup.addView(UiKit.divider(context));
        projectGroup.addView(UiKit.row(
                context,
                R.drawable.ic_ui_lock,
                UiKit.Tone.BLUE,
                "Privacidad",
                "Sin internet y sin recopilar datos",
                v -> open(Page.PRIVACY)));
        content.addView(projectGroup);

        TextView footer = UiKit.text(
                context,
                "Versión " + CameraConfig.APP_VERSION
                        + ". Una app de BSCode, independiente de Samsung.",
                13f,
                UiKit.MUTED,
                false);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = UiKit.dp(context, 24);
        content.addView(footer, footerLp);
    }

    // -------------------------------------------------------------------------
    // Página SIDE_BUTTON
    // -------------------------------------------------------------------------

    private void buildSideButtonPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.SIDE_BUTTON);
        addSubpageHeader(context, content, Page.SIDE_BUTTON, "Botón lateral");

        sideNoSamsungView = UiKit.text(
                context,
                "Tu teléfono no tiene la cámara de Samsung.",
                15f,
                UiKit.MUTED,
                false);
        sideNoSamsungView.setVisibility(GONE);
        content.addView(sideNoSamsungView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        sideActiveContainer = new LinearLayout(context);
        sideActiveContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(sideActiveContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView help = UiKit.text(
                context,
                "Así tu cámara abre bien con dos toques.",
                15f,
                UiKit.MUTED,
                false);
        sideActiveContainer.addView(help, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        sideProgressView = UiKit.text(context, "", 14f, UiKit.BLUE_TEXT, false);
        sideProgressView.setTypeface(UiKit.TYPEFACE_MEDIUM);
        sideProgressView.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        progressLp.topMargin = UiKit.dp(context, 12);
        sideActiveContainer.addView(sideProgressView, progressLp);

        sideStepsContainer = new LinearLayout(context);
        sideStepsContainer.setOrientation(LinearLayout.VERTICAL);
        sideActiveContainer.addView(sideStepsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void renderSideButtonPage(Model model) {
        if (!model.samsungCameraInstalled) {
            sideNoSamsungView.setVisibility(VISIBLE);
            sideActiveContainer.setVisibility(GONE);
            return;
        }
        sideNoSamsungView.setVisibility(GONE);
        sideActiveContainer.setVisibility(VISIBLE);

        OneUiAssistantGuide.ProgressSummary progress =
                OneUiAssistantGuide.computeProgress(model.steps, model.completedStepIds);
        String progressText = progress.completedCount + " de " + progress.totalCount + " pasos listos";
        if (!TextUtils.equals(progressText, sideProgressView.getText())) {
            sideProgressView.setText(progressText);
        }
        sideProgressView.setTextColor(
                progress.allCompleted && progress.totalCount > 0 ? UiKit.GREEN : UiKit.BLUE_TEXT);

        List<String> incomingIds = new ArrayList<>(model.steps.size());
        for (OneUiAssistantGuide.AssistantStep step : model.steps) {
            incomingIds.add(step.id);
        }

        if (!incomingIds.equals(renderedStepIds)) {
            rebuildSideSteps(model.steps);
            renderedStepIds.clear();
            renderedStepIds.addAll(incomingIds);
        }

        for (int i = 0; i < model.steps.size() && i < stepCardHolders.size(); i++) {
            OneUiAssistantGuide.AssistantStep step = model.steps.get(i);
            StepCardHolder holder = stepCardHolders.get(i);
            boolean done = model.completedStepIds.contains(step.id);
            holder.step = step;
            holder.badgeView.setBackground(UiKit.rounded(
                    getContext(),
                    done ? UiKit.GREEN_SOFT : UiKit.BLUE_SOFT,
                    14f));
            holder.badgeView.setTextColor(done ? UiKit.GREEN : UiKit.BLUE_TEXT);
            if (holder.checkBox.isChecked() != done) {
                holder.checkBox.setChecked(done);
            }
        }
    }

    private void rebuildSideSteps(List<OneUiAssistantGuide.AssistantStep> steps) {
        sideStepsContainer.removeAllViews();
        stepCardHolders.clear();
        Context ctx = getContext();
        int pad = UiKit.dp(ctx, 16);

        ColorStateList checkTint = new ColorStateList(
                CHECK_STATES,
                new int[]{UiKit.GREEN, UiKit.MUTED});

        for (OneUiAssistantGuide.AssistantStep step : steps) {
            LinearLayout card = UiKit.group(ctx);
            card.setPadding(pad, pad, pad, UiKit.dp(ctx, 10));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.topMargin = UiKit.dp(ctx, 12);

            LinearLayout headerRow = new LinearLayout(ctx);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = UiKit.text(ctx, String.valueOf(step.stepNumber), 14f, UiKit.BLUE_TEXT, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(UiKit.rounded(ctx, UiKit.BLUE_SOFT, 14f));
            badge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            int badgeSize = UiKit.dp(ctx, 28);
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(badgeSize, badgeSize);
            badgeLp.setMarginEnd(UiKit.dp(ctx, 12));
            headerRow.addView(badge, badgeLp);

            String stepTitle = FriendlyCopy.stepTitle(step.id);
            if (stepTitle.isEmpty()) {
                stepTitle = step.title;
            }
            TextView titleView = UiKit.text(ctx, stepTitle, 16f, UiKit.TEXT, false);
            titleView.setTypeface(UiKit.TYPEFACE_MEDIUM);
            headerRow.addView(titleView, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            card.addView(headerRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            String stepHelp = FriendlyCopy.stepHelp(step);
            if (!stepHelp.isEmpty()) {
                TextView helpView = UiKit.text(ctx, stepHelp, 14f, UiKit.MUTED, false);
                LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                helpLp.topMargin = UiKit.dp(ctx, 8);
                card.addView(helpView, helpLp);
            }

            StepCardHolder holder = new StepCardHolder(step, badge, null);

            LinearLayout actionButton = UiKit.secondaryButton(ctx, 0, FriendlyCopy.stepButton(step.id));
            actionButton.setOnClickListener(v -> {
                if (listener != null && holder.step != null) {
                    listener.onStepAction(holder.step);
                }
            });
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            btnLp.topMargin = UiKit.dp(ctx, 12);
            card.addView(actionButton, btnLp);

            CheckBox doneCheck = new CheckBox(ctx);
            doneCheck.setText("Listo");
            doneCheck.setTextSize(15f);
            doneCheck.setTextColor(UiKit.TEXT);
            doneCheck.setTypeface(UiKit.TYPEFACE_MEDIUM);
            doneCheck.setButtonTintList(checkTint);
            doneCheck.setMinHeight(UiKit.dp(ctx, 48));
            doneCheck.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
            doneCheck.setContentDescription("Listo, paso " + step.stepNumber + ": " + stepTitle);
            doneCheck.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!bindingModel && listener != null && holder.step != null) {
                    listener.onStepDone(holder.step.id, isChecked);
                }
            });
            LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            checkLp.topMargin = UiKit.dp(ctx, 6);
            card.addView(doneCheck, checkLp);

            holder.checkBox = doneCheck;
            stepCardHolders.add(holder);
            sideStepsContainer.addView(card, cardLp);
        }
    }

    // -------------------------------------------------------------------------
    // Página SHORTCUTS
    // -------------------------------------------------------------------------

    private void buildShortcutsPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.SHORTCUTS);
        addSubpageHeader(context, content, Page.SHORTCUTS, "Accesos directos");

        content.addView(UiKit.sectionTitle(context, "En tu pantalla de inicio"));
        LinearLayout pinGroup = UiKit.group(context);
        int pad = UiKit.dp(context, 16);
        pinGroup.setPadding(pad, pad, pad, pad);
        LinearLayout pinButton = UiKit.secondaryButton(context, R.drawable.ic_ui_shortcut, "Añadir atajo");
        pinButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPinShortcut();
            }
        });
        pinGroup.addView(pinButton);
        content.addView(pinGroup);

        TextView tileSection = UiKit.sectionTitle(context, "En el panel rápido");
        LinearLayout.LayoutParams tileSecLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tileSecLp.topMargin = UiKit.dp(context, 20);
        content.addView(tileSection, tileSecLp);

        TextView tileHelp = UiKit.text(
                context,
                "Añade el botón Rescue Cam a tu panel rápido y elige qué abre.",
                14f,
                UiKit.MUTED,
                false);
        LinearLayout.LayoutParams tileHelpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tileHelpLp.setMargins(UiKit.dp(context, 4), 0, UiKit.dp(context, 4), UiKit.dp(context, 10));
        content.addView(tileHelp, tileHelpLp);

        tileOptionsGroup = UiKit.group(context);
        content.addView(tileOptionsGroup);
    }

    private void renderShortcutsPage(Model model) {
        if (model.tileOptions.isEmpty()) {
            tileOptionsGroup.setVisibility(GONE);
            tileOptionsGroup.removeAllViews();
            tileRadioButtons.clear();
            renderedTileActions.clear();
            return;
        }
        tileOptionsGroup.setVisibility(VISIBLE);

        List<String> incomingActions = new ArrayList<>(model.tileOptions.size());
        for (TileOption opt : model.tileOptions) {
            incomingActions.add(opt.action);
        }

        if (!incomingActions.equals(renderedTileActions)) {
            rebuildTileOptions(model.tileOptions);
            renderedTileActions.clear();
            renderedTileActions.addAll(incomingActions);
        }

        for (int i = 0; i < tileRadioButtons.size() && i < model.tileOptions.size(); i++) {
            RadioButton rb = tileRadioButtons.get(i);
            boolean selected = model.tileOptions.get(i).action.equals(model.selectedTileAction);
            if (rb.isChecked() != selected) {
                rb.setChecked(selected);
            }
        }
    }

    private void rebuildTileOptions(List<TileOption> options) {
        tileOptionsGroup.removeAllViews();
        tileRadioButtons.clear();
        Context ctx = getContext();

        ColorStateList radioTint = new ColorStateList(
                CHECK_STATES,
                new int[]{UiKit.BLUE_TEXT, UiKit.MUTED});

        for (int i = 0; i < options.size(); i++) {
            if (i > 0) {
                tileOptionsGroup.addView(UiKit.divider(ctx));
            }
            TileOption option = options.get(i);
            String label = !option.action.isEmpty()
                    ? FriendlyCopy.actionName(option.action)
                    : option.label;

            RadioButton rb = new RadioButton(ctx);
            rb.setText(label);
            rb.setTextSize(15f);
            rb.setTextColor(UiKit.TEXT);
            rb.setTypeface(UiKit.TYPEFACE_REGULAR);
            rb.setButtonTintList(radioTint);
            rb.setMinHeight(UiKit.dp(ctx, 48));
            rb.setPadding(
                    UiKit.dp(ctx, 16),
                    UiKit.dp(ctx, 12),
                    UiKit.dp(ctx, 16),
                    UiKit.dp(ctx, 12));
            rb.setBackground(UiKit.ripple(ctx, Color.TRANSPARENT, 0, 0f));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(UiKit.dp(ctx, 12));

            final int index = i;
            final String action = option.action;
            rb.setOnClickListener(v -> {
                if (bindingModel) {
                    return;
                }
                bindingModel = true;
                try {
                    for (int j = 0; j < tileRadioButtons.size(); j++) {
                        tileRadioButtons.get(j).setChecked(j == index);
                    }
                } finally {
                    bindingModel = false;
                }
                if (listener != null) {
                    listener.onTileActionChosen(action);
                }
            });

            tileRadioButtons.add(rb);
            tileOptionsGroup.addView(rb, lp);
        }
    }

    // -------------------------------------------------------------------------
    // Página LENSES
    // -------------------------------------------------------------------------

    private void buildLensesPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.LENSES);
        addSubpageHeader(context, content, Page.LENSES, "Lentes");

        TextView help = UiKit.text(context, "Apaga las que no quieras usar.", 15f, UiKit.MUTED, false);
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        helpLp.bottomMargin = UiKit.dp(context, 14);
        content.addView(help, helpLp);

        lensesGroup = UiKit.group(context);
        content.addView(lensesGroup);

        checkLensesButton = UiKit.primaryButton(context, 0, "Revisar mi cámara");
        checkLensesButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCheckLenses();
            }
        });
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        checkLp.topMargin = UiKit.dp(context, 16);
        content.addView(checkLensesButton, checkLp);

        // Bloque desplegable "Detalles técnicos"
        LinearLayout techGroup = UiKit.group(context);
        LinearLayout.LayoutParams techGroupLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        techGroupLp.topMargin = UiKit.dp(context, 20);

        technicalHeaderRow = new LinearLayout(context);
        technicalHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        technicalHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        technicalHeaderRow.setMinimumHeight(UiKit.dp(context, 56));
        technicalHeaderRow.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 12),
                UiKit.dp(context, 16),
                UiKit.dp(context, 12));
        technicalHeaderRow.setBackground(UiKit.ripple(context, Color.TRANSPARENT, 0, 0f));
        technicalHeaderRow.setClickable(true);
        technicalHeaderRow.setFocusable(true);
        technicalHeaderRow.setContentDescription("Detalles técnicos");
        technicalHeaderRow.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    info.setStateDescription(technicalExpanded ? "Abierto" : "Cerrado");
                }
            }
        });

        TextView techLabel = UiKit.text(context, "Detalles técnicos", 16f, UiKit.TEXT, false);
        techLabel.setTypeface(UiKit.TYPEFACE_MEDIUM);
        techLabel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        technicalHeaderRow.addView(techLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        technicalChevronView = new ImageView(context);
        technicalChevronView.setImageResource(R.drawable.ic_ui_chevron);
        technicalChevronView.setImageTintList(ColorStateList.valueOf(UiKit.MUTED));
        technicalChevronView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        technicalChevronView.setRotation(90f);
        technicalChevronView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(
                UiKit.dp(context, 20),
                UiKit.dp(context, 20));
        chevLp.setMarginStart(UiKit.dp(context, 12));
        technicalHeaderRow.addView(technicalChevronView, chevLp);

        technicalDividerView = UiKit.divider(context);
        technicalDividerView.setVisibility(GONE);

        technicalBodyView = UiKit.text(context, "", 13f, UiKit.MUTED, false);
        technicalBodyView.setTypeface(Typeface.MONOSPACE);
        technicalBodyView.setTextIsSelectable(true);
        technicalBodyView.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 12),
                UiKit.dp(context, 16),
                UiKit.dp(context, 16));
        technicalBodyView.setVisibility(GONE);

        technicalHeaderRow.setOnClickListener(v -> {
            technicalExpanded = !technicalExpanded;
            updateTechnicalExpansion();
        });

        techGroup.addView(technicalHeaderRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        techGroup.addView(technicalDividerView);
        techGroup.addView(technicalBodyView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(techGroup, techGroupLp);
    }

    private void updateTechnicalExpansion() {
        technicalChevronView.setRotation(technicalExpanded ? 270f : 90f);
        int vis = technicalExpanded ? VISIBLE : GONE;
        technicalDividerView.setVisibility(vis);
        technicalBodyView.setVisibility(vis);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            technicalHeaderRow.setStateDescription(technicalExpanded ? "Abierto" : "Cerrado");
        }
    }

    private void renderLensesPage(Model model) {
        List<DiscoveredSensor> visibleSensors = new ArrayList<>();
        List<String> visibleNames = new ArrayList<>();
        List<String> signature = new ArrayList<>();

        for (DiscoveredSensor sensor : model.sensors) {
            String name = LensNames.nameFor(sensor, model.profile, model.sensors);
            if (LensNames.GROUP_NAME.equals(name)) {
                continue;
            }
            visibleSensors.add(sensor);
            visibleNames.add(name);
            signature.add(sensor.id + "|" + name + "|" + sensor.health + "|"
                    + SensorSelectionState.isSelectable(sensor));
        }

        if (!lensesRenderedOnce || !signature.equals(renderedLensSignature)) {
            rebuildLensesGroup(visibleSensors, visibleNames);
            renderedLensSignature.clear();
            renderedLensSignature.addAll(signature);
            lensesRenderedOnce = true;
        }

        for (int i = 0; i < visibleSensors.size() && i < lensRowHolders.size(); i++) {
            DiscoveredSensor sensor = visibleSensors.get(i);
            LensRowHolder holder = lensRowHolders.get(i);
            if (holder.toggle != null) {
                boolean selected = model.selectedSensorIds.contains(sensor.id);
                if (holder.toggle.isChecked() != selected) {
                    holder.toggle.setChecked(selected);
                }
            }
        }

        if (model.checking) {
            UiKit.setButtonText(checkLensesButton, "Revisando…");
            UiKit.setButtonEnabled(checkLensesButton, false);
        } else if (visibleSensors.isEmpty()) {
            UiKit.setButtonText(checkLensesButton, "Revisar mi cámara");
            UiKit.setButtonEnabled(checkLensesButton, true);
        } else {
            UiKit.setButtonText(checkLensesButton, "Revisar otra vez");
            UiKit.setButtonEnabled(checkLensesButton, true);
        }

        String technicalText = buildTechnicalDetails(model);
        if (!TextUtils.equals(technicalText, technicalBodyView.getText())) {
            technicalBodyView.setText(technicalText);
        }
    }

    private void rebuildLensesGroup(List<DiscoveredSensor> sensors, List<String> names) {
        lensesGroup.removeAllViews();
        lensRowHolders.clear();
        Context ctx = getContext();

        if (sensors.isEmpty()) {
            TextView empty = UiKit.text(ctx, "Todavía no revisas tus lentes.", 15f, UiKit.MUTED, false);
            int pad = UiKit.dp(ctx, 16);
            empty.setPadding(pad, pad, pad, pad);
            lensesGroup.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

        ColorStateList thumbTint = new ColorStateList(
                CHECK_STATES,
                new int[]{UiKit.BLUE_TEXT, UiKit.MUTED});
        ColorStateList trackTint = new ColorStateList(
                CHECK_STATES,
                new int[]{UiKit.BLUE, UiKit.LINE});

        for (int i = 0; i < sensors.size(); i++) {
            if (i > 0) {
                lensesGroup.addView(UiKit.divider(ctx));
            }
            DiscoveredSensor sensor = sensors.get(i);
            String name = names.get(i);
            String statusText = sensorStatusLabel(sensor.health);
            int statusColor = sensorStatusColor(sensor.health);
            boolean selectable = SensorSelectionState.isSelectable(sensor);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiKit.dp(ctx, 60));
            row.setPadding(
                    UiKit.dp(ctx, 16),
                    UiKit.dp(ctx, 12),
                    UiKit.dp(ctx, 16),
                    UiKit.dp(ctx, 12));

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView nameView = UiKit.text(ctx, name, 16f, UiKit.TEXT, false);
            nameView.setTypeface(UiKit.TYPEFACE_MEDIUM);
            textCol.addView(nameView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView statusView = UiKit.text(ctx, statusText, 14f, statusColor, false);
            LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            statusLp.topMargin = UiKit.dp(ctx, 2);
            textCol.addView(statusView, statusLp);

            row.addView(textCol, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            Switch toggle = null;
            if (selectable) {
                toggle = new Switch(ctx);
                toggle.setThumbTintList(thumbTint);
                toggle.setTrackTintList(trackTint);
                toggle.setMinWidth(UiKit.dp(ctx, 48));
                toggle.setMinHeight(UiKit.dp(ctx, 48));
                toggle.setContentDescription(name + ". " + statusText);
                final String sensorId = sensor.id;
                toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (!bindingModel && listener != null) {
                        listener.onLensToggled(sensorId, isChecked);
                    }
                });
                final Switch rowSwitch = toggle;
                row.setBackground(UiKit.ripple(ctx, Color.TRANSPARENT, 0, 0f));
                row.setOnClickListener(v -> rowSwitch.toggle());
                LinearLayout.LayoutParams switchLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                switchLp.setMarginStart(UiKit.dp(ctx, 12));
                row.addView(toggle, switchLp);
            } else {
                row.setScreenReaderFocusable(true);
                row.setContentDescription(name + ". " + statusText);
                nameView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                statusView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            }

            lensRowHolders.add(new LensRowHolder(toggle));
            lensesGroup.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private static String sensorStatusLabel(SensorHealth health) {
        if (health == SensorHealth.HEALTHY || health == SensorHealth.HAL_PRIVATE) {
            return "Funciona";
        }
        if (health == SensorHealth.DAMAGED) {
            return "Dañada";
        }
        return "Sin revisar";
    }

    private static int sensorStatusColor(SensorHealth health) {
        if (health == SensorHealth.HEALTHY || health == SensorHealth.HAL_PRIVATE) {
            return UiKit.GREEN;
        }
        if (health == SensorHealth.DAMAGED) {
            return UiKit.ORANGE;
        }
        return UiKit.MUTED;
    }

    private static String buildTechnicalDetails(Model model) {
        StringBuilder sb = new StringBuilder();
        for (DiscoveredSensor sensor : model.sensors) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(sensor.getFormattedSummary());
            if (sensor.statusDetail != null && !sensor.statusDetail.trim().isEmpty()) {
                sb.append("\n  ").append(sensor.statusDetail.trim());
            }
        }
        if (!model.technicalInfo.trim().isEmpty()) {
            if (sb.length() > 0) {
                sb.append("\n\n");
            }
            sb.append(model.technicalInfo.trim());
        }
        return sb.length() > 0 ? sb.toString() : "Sin datos técnicos todavía.";
    }

    // -------------------------------------------------------------------------
    // Página BACKUP
    // -------------------------------------------------------------------------

    private void buildBackupPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.BACKUP);
        addSubpageHeader(context, content, Page.BACKUP, "Copia del diagnóstico");

        TextView help = UiKit.text(
                context,
                "Guarda tus lentes y ajustes en un archivo.",
                15f,
                UiKit.MUTED,
                false);
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        helpLp.bottomMargin = UiKit.dp(context, 16);
        content.addView(help, helpLp);

        LinearLayout saveBtn = UiKit.secondaryButton(context, R.drawable.ic_ui_backup, "Guardar copia");
        saveBtn.setOnClickListener(v -> {
            if (listener != null) {
                listener.onSaveBackup();
            }
        });
        content.addView(saveBtn);

        LinearLayout restoreBtn = UiKit.secondaryButton(context, R.drawable.ic_ui_refresh, "Restaurar copia");
        restoreBtn.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRestoreBackup();
            }
        });
        LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        restoreLp.topMargin = UiKit.dp(context, 12);
        content.addView(restoreBtn, restoreLp);
    }

    // -------------------------------------------------------------------------
    // Página PRIVACY
    // -------------------------------------------------------------------------

    private void buildPrivacyPage(Context context) {
        LinearLayout content = createPageContainer(context, Page.PRIVACY);
        addSubpageHeader(context, content, Page.PRIVACY, "Privacidad");

        LinearLayout factsGroup = UiKit.group(context);
        factsGroup.addView(createCheckTextRow(context, "No usa internet"));
        factsGroup.addView(UiKit.divider(context));
        factsGroup.addView(createCheckTextRow(context, "No recopila ni comparte datos"));
        factsGroup.addView(UiKit.divider(context));
        factsGroup.addView(createCheckTextRow(context, "Tus fotos y videos se quedan en tu teléfono"));
        content.addView(factsGroup);

        TextView permSection = UiKit.sectionTitle(context, "Permisos");
        LinearLayout.LayoutParams permSecLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        permSecLp.topMargin = UiKit.dp(context, 20);
        content.addView(permSection, permSecLp);

        LinearLayout permGroup = UiKit.group(context);
        permGroup.addView(createPlainTextRow(context, "Cámara, para revisar y tomar fotos."));
        permGroup.addView(UiKit.divider(context));
        permGroup.addView(createPlainTextRow(context, "Micrófono, solo si grabas video con sonido."));
        content.addView(permGroup);

        LinearLayout policyBtn = UiKit.secondaryButton(
                context,
                R.drawable.ic_ui_lock,
                "Leer la política completa");
        policyBtn.setOnClickListener(v -> {
            if (listener != null) {
                listener.onOpenPolicy();
            }
        });
        LinearLayout.LayoutParams policyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        policyLp.topMargin = UiKit.dp(context, 20);
        content.addView(policyBtn, policyLp);

        TextView disclaimer = UiKit.text(
                context,
                CameraConfig.TRADEMARK_DISCLAIMER,
                13f,
                UiKit.MUTED,
                false);
        LinearLayout.LayoutParams discLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        discLp.topMargin = UiKit.dp(context, 20);
        content.addView(disclaimer, discLp);
    }

    private static LinearLayout createCheckTextRow(Context context, String text) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 14),
                UiKit.dp(context, 16),
                UiKit.dp(context, 14));

        ImageView check = new ImageView(context);
        check.setImageResource(R.drawable.ic_ui_check);
        check.setImageTintList(ColorStateList.valueOf(UiKit.GREEN));
        check.setScaleType(ImageView.ScaleType.FIT_CENTER);
        check.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                UiKit.dp(context, 20),
                UiKit.dp(context, 20));
        iconLp.setMarginEnd(UiKit.dp(context, 12));
        row.addView(check, iconLp);

        TextView label = UiKit.text(context, text, 15f, UiKit.TEXT, false);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        return row;
    }

    private static TextView createPlainTextRow(Context context, String text) {
        TextView view = UiKit.text(context, text, 15f, UiKit.TEXT, false);
        view.setPadding(
                UiKit.dp(context, 16),
                UiKit.dp(context, 14),
                UiKit.dp(context, 16),
                UiKit.dp(context, 14));
        return view;
    }

    private static final class StepCardHolder {
        OneUiAssistantGuide.AssistantStep step;
        final TextView badgeView;
        CheckBox checkBox;

        StepCardHolder(OneUiAssistantGuide.AssistantStep step, TextView badgeView, CheckBox checkBox) {
            this.step = step;
            this.badgeView = badgeView;
            this.checkBox = checkBox;
        }
    }

    private static final class LensRowHolder {
        final Switch toggle;

        LensRowHolder(Switch toggle) {
            this.toggle = toggle;
        }
    }
}
