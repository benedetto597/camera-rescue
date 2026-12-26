package com.s23plus.camera;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Actividad principal de Rescue Cam: coordina Inicio, Cámara y Ajustes sobre la lógica existente.
 */
public final class MainActivity extends Activity implements UniversalCameraController.Listener {

    private static final int REQUEST_CAMERA_PERMISSION = 1001;
    private static final int REQUEST_AUDIO_PERMISSION = 1002;
    private static final int REQUEST_EXPORT_PROFILE = 2001;
    private static final int REQUEST_IMPORT_PROFILE = 2002;

    private static final long COUNTDOWN_TICK_MS = 1000L;
    private static final long PERMISSION_INSTANT_DENIAL_MS = 500L;

    private static final String STATE_SECTION = "rescue_current_section";
    private static final String STATE_SETTINGS_PAGE = "rescue_settings_page";

    private LinearLayout rootLayout;
    private HomeScreen homeScreen;
    private CameraScreen cameraScreen;
    private SettingsScreen settingsScreen;
    private BottomNavView bottomNavView;

    private BottomNavView.Section currentSection = BottomNavView.Section.HOME;
    private boolean activityInForeground = false;
    private boolean samsungCameraInstalled = false;

    private UniversalCameraController universalCameraController;
    private CameraLensResolver lensResolver;
    private SensorScanner sensorScanner;
    private SamsungModelDatabase.ModelProfile modelProfile;
    private ShootingModeMap.OneUiGeneration oneUiGeneration;

    // Estado del diagnóstico y sensores
    private HomeState.ScanPhase scanPhase = HomeState.ScanPhase.NOT_CHECKED;
    private List<DiscoveredSensor> lastScannedSensors = new ArrayList<>();
    private final List<DiscoveredSensor> inProgressScanSensors = new ArrayList<>();
    private Set<String> selectedSensorIds = new LinkedHashSet<>();
    private boolean scanPausedInBackground = false;

    // Estado del visor Camera2
    private String viewerPreferredCameraId = CameraConfig.FRONT_CAMERA_WIDE_ID;
    private CameraViewerMath.GridMode viewerGridMode = CameraViewerMath.GridMode.OFF;
    private int viewerTimerSeconds = 0;
    private CameraViewerMath.FlashMode viewerFlashMode = CameraViewerMath.FlashMode.OFF;
    private float viewerPreferredAperture = CameraViewerMath.ApertureCapabilities.APERTURE_AUTO;
    private boolean pendingApplySavedFlash = true;
    private boolean pendingApplySavedAperture = true;
    private boolean currentCameraOpenedSuccessfully = false;
    private boolean frontFallbackAttemptedForOpen = false;
    private int lastPreviewWidth = 0;
    private int lastPreviewHeight = 0;

    // Temporizador y grabación
    private final Handler countdownHandler = new Handler(Looper.getMainLooper());
    private Runnable countdownRunnable;
    private int countdownRemainingSeconds = 0;
    private boolean audioPermissionDeniedThisSession = false;
    private boolean pendingVideoRecordAfterAudioPrompt = false;
    private VideoRecordingState.AudioMode pendingVideoRecordAudioMode = null;
    private long cameraPermissionRequestedAtMs = 0L;

    // Recuperación por etapas y asistente One UI
    private List<OneUiAssistantGuide.AssistantStep> assistantSteps = new ArrayList<>();
    private Set<String> completedAssistantStepIds = new LinkedHashSet<>();
    private final Handler recoveryHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingRecoveryRunnable;
    private long lastRearLaunchTimestampMs = 0L;
    private ShootingModeMap.ModeKind lastLaunchedRearMode = ShootingModeMap.ModeKind.PRO_PHOTO;
    private int recoveryAttemptIndex = 0;
    private boolean recoveryAttemptAdvancedOnLaunch = false;
    private boolean recoveryAlert = false;

    // Avisos técnicos y control de repetición
    private final TechnicalLog technicalLog = new TechnicalLog();

    // Navegación Volver predictiva (API 33+)
    private OnBackInvokedCallback backInvokedCallback;
    private boolean backCallbackRegistered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        WindowEdgeToEdge.configure(this);

        lensResolver = new CameraLensResolver((CameraManager) getSystemService(Context.CAMERA_SERVICE));
        samsungCameraInstalled = isSamsungCameraInstalled();
        modelProfile = SamsungModelDatabase.lookup(Build.MODEL);
        oneUiGeneration = OneUiSystemBridge.detectDeviceOneUiGeneration();
        assistantSteps = OneUiAssistantGuide.buildSteps(modelProfile, oneUiGeneration);
        completedAssistantStepIds = OneUiAssistantGuide.sanitizeCompletedStepIds(
                RescuePreferences.loadAssistantCompletedSteps(this),
                assistantSteps
        );
        sensorScanner = new SensorScanner(this);

        DiagnosticProfileCodec.ViewerPreferencesSnapshot loadedViewerPrefs =
                RescuePreferences.loadViewerPreferences(this);
        applyViewerPreferencesSnapshot(loadedViewerPrefs, false);

        Set<String> savedSelection = RescuePreferences.loadSelectedSensorIds(this);
        if (savedSelection != null) {
            selectedSensorIds.addAll(savedSelection);
        }
        restoreLastScanFromPreferences();

        universalCameraController = new UniversalCameraController(this, this);
        String initialCameraId = resolveCameraId(viewerPreferredCameraId);
        if (initialCameraId != null) {
            viewerPreferredCameraId = initialCameraId;
            universalCameraController.setCurrentCameraId(initialCameraId);
        }

        buildRootLayout();
        cameraScreen.renderGrid(viewerGridMode);
        cameraScreen.renderTimer(viewerTimerSeconds);

        BottomNavView.Section initialSection = BottomNavView.Section.HOME;
        SettingsScreen.Page initialSettingsPage = SettingsScreen.Page.MAIN;
        if (savedInstanceState != null) {
            initialSection = parseSection(savedInstanceState.getString(STATE_SECTION));
            initialSettingsPage = parseSettingsPage(savedInstanceState.getString(STATE_SETTINGS_PAGE));
        }
        settingsScreen.open(initialSettingsPage);

        updateDynamicShortcutsAndQuickTile();
        showSection(initialSection);
        renderAll();
        handleLaunchIntent(getIntent());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SECTION, currentSection.name());
        if (settingsScreen != null) {
            outState.putString(STATE_SETTINGS_PAGE, settingsScreen.getPage().name());
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchIntent(intent);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (cameraScreen != null && lastPreviewWidth > 0 && lastPreviewHeight > 0) {
            cameraScreen.applyPreviewTransform(
                    lastPreviewWidth,
                    lastPreviewHeight,
                    WindowEdgeToEdge.displayRotation(this)
            );
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityInForeground = true;

        boolean installedNow = isSamsungCameraInstalled();
        if (installedNow != samsungCameraInstalled) {
            samsungCameraInstalled = installedNow;
            updateDynamicShortcutsAndQuickTile();
        }

        if (lastRearLaunchTimestampMs > 0L) {
            long launchTs = lastRearLaunchTimestampMs;
            lastRearLaunchTimestampMs = 0L;
            if (CameraRecoveryEngine.isSuspectedCrashReturn(launchTs, System.currentTimeMillis())) {
                recoveryAlert = true;
                if (!recoveryAttemptAdvancedOnLaunch) {
                    recoveryAttemptIndex = CameraRecoveryEngine.nextAttemptIndex(recoveryAttemptIndex, false);
                }
                recoveryAttemptAdvancedOnLaunch = false;
                technicalLog.record("Retorno rápido tras abrir cámara de Samsung (etapa " + recoveryAttemptIndex + ")");
            } else {
                recoveryAlert = false;
                recoveryAttemptIndex = CameraRecoveryEngine.nextAttemptIndex(recoveryAttemptIndex, true);
                recoveryAttemptAdvancedOnLaunch = false;
            }
        }

        renderAll();
        if (pendingRecoveryRunnable == null) {
            startCameraIfVisible();
        }
    }

    @Override
    protected void onPause() {
        activityInForeground = false;
        if (scanPhase == HomeState.ScanPhase.CHECKING || sensorScanner.isScanning()) {
            // En segundo plano Android niega la cámara y las lentes parecerían dañadas
            scanPausedInBackground = true;
        }
        cancelCountdown(false);
        pendingVideoRecordAudioMode = null;
        currentCameraOpenedSuccessfully = false;
        universalCameraController.stop();
        updateRecordingUi(false, 0L, null);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        unregisterBackCallback();
        recoveryHandler.removeCallbacksAndMessages(null);
        countdownHandler.removeCallbacksAndMessages(null);
        pendingRecoveryRunnable = null;
        countdownRunnable = null;
        super.onDestroy();
    }

    private void buildRootLayout() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(UiKit.BG);

        FrameLayout contentContainer = new FrameLayout(this);
        rootLayout.addView(contentContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1.0f
        ));

        homeScreen = new HomeScreen(this, TechnicalLog.displayPhoneName(modelProfile), new HomeScreen.Listener() {
            @Override
            public void onAction(HomeState.Action action) {
                handleHomeAction(action);
            }

            @Override
            public void onRecover() {
                executeQuickRecovery();
            }
        });
        contentContainer.addView(homeScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        cameraScreen = new CameraScreen(this, new CameraScreen.Listener() {
            @Override
            public void onShutter() {
                onCapturePhotoClicked();
            }

            @Override
            public void onToggleVideo() {
                onRecordVideoClicked();
            }

            @Override
            public void onSwitchLens() {
                onSwitchViewerLensClicked();
            }

            @Override
            public void onFlash() {
                onFlashButtonClicked();
            }

            @Override
            public void onTimer() {
                onTimerButtonClicked();
            }

            @Override
            public void onGrid() {
                onGridButtonClicked();
            }

            @Override
            public void onAperture() {
                onApertureButtonClicked();
            }

            @Override
            public void onZoom(float zoom) {
                universalCameraController.setZoomRatio(zoom);
            }

            @Override
            public void onExposure(int delta) {
                universalCameraController.stepEv(delta);
            }

            @Override
            public void onGrantPermission() {
                requestCameraPermission();
            }

            @Override
            public void onOpenLenses() {
                settingsScreen.open(SettingsScreen.Page.LENSES);
                showSection(BottomNavView.Section.SETTINGS);
            }
        });
        cameraScreen.setVisibility(View.GONE);
        contentContainer.addView(cameraScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        settingsScreen = new SettingsScreen(this, new SettingsScreen.Listener() {
            @Override
            public void onStepAction(OneUiAssistantGuide.AssistantStep step) {
                executeAssistantStepAction(step);
            }

            @Override
            public void onStepDone(String stepId, boolean done) {
                if (stepId == null || stepId.trim().isEmpty()) {
                    return;
                }
                if (done) {
                    completedAssistantStepIds.add(stepId);
                } else {
                    completedAssistantStepIds.remove(stepId);
                }
                RescuePreferences.saveAssistantCompletedSteps(MainActivity.this, completedAssistantStepIds);
                renderAll();
            }

            @Override
            public void onPinShortcut() {
                onPinShortcutClicked();
            }

            @Override
            public void onTileActionChosen(String action) {
                String label = FriendlyCopy.actionName(action);
                RescuePreferences.saveQuickTileAction(MainActivity.this, action, label);
                renderAll();
            }

            @Override
            public void onLensToggled(String sensorId, boolean selected) {
                if (sensorId == null || sensorId.trim().isEmpty()) {
                    return;
                }
                if (selected) {
                    selectedSensorIds.add(sensorId);
                } else {
                    selectedSensorIds.remove(sensorId);
                }
                RescuePreferences.saveSelectedSensorIds(MainActivity.this, selectedSensorIds);
                String resolved = resolveCameraId(viewerPreferredCameraId);
                if (resolved != null) {
                    viewerPreferredCameraId = resolved;
                    universalCameraController.setCurrentCameraId(resolved);
                    persistViewerPreferences();
                }
                updateDynamicShortcutsAndQuickTile();
                renderAll();
            }

            @Override
            public void onCheckLenses() {
                triggerSensorScan();
            }

            @Override
            public void onSaveBackup() {
                launchSafExportProfile();
            }

            @Override
            public void onRestoreBackup() {
                launchSafImportProfile();
            }

            @Override
            public void onSupport() {
                ExternalLinkOpener.open(MainActivity.this, ProjectLinks.SUPPORT_URL);
            }

            @Override
            public void onOpenPolicy() {
                ExternalLinkOpener.open(MainActivity.this, CameraConfig.PRIVACY_POLICY_URL);
            }

            @Override
            public void onPageChanged(SettingsScreen.Page page) {
                updateBackCallbackRegistration();
            }
        });
        settingsScreen.setVisibility(View.GONE);
        contentContainer.addView(settingsScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        bottomNavView = new BottomNavView(this);
        bottomNavView.setOnSectionSelected(this::showSection);
        rootLayout.addView(bottomNavView);

        setContentView(rootLayout);
    }

    private void showSection(BottomNavView.Section target) {
        BottomNavView.Section next = (target != null) ? target : BottomNavView.Section.HOME;
        if (currentSection == BottomNavView.Section.CAMERA && next != BottomNavView.Section.CAMERA) {
            cancelCountdown(false);
            pendingVideoRecordAudioMode = null;
            currentCameraOpenedSuccessfully = false;
            universalCameraController.stop();
            updateRecordingUi(false, 0L, null);
        }

        currentSection = next;
        homeScreen.setVisibility(next == BottomNavView.Section.HOME ? View.VISIBLE : View.GONE);
        cameraScreen.setVisibility(next == BottomNavView.Section.CAMERA ? View.VISIBLE : View.GONE);
        settingsScreen.setVisibility(next == BottomNavView.Section.SETTINGS ? View.VISIBLE : View.GONE);

        View visibleView = (next == BottomNavView.Section.CAMERA)
                ? cameraScreen
                : (next == BottomNavView.Section.SETTINGS ? settingsScreen : homeScreen);
        visibleView.requestApplyInsets();

        bottomNavView.setSelected(next);
        updateBackCallbackRegistration();

        if (next == BottomNavView.Section.CAMERA) {
            frontFallbackAttemptedForOpen = false;
            startCameraIfVisible();
        } else {
            renderAll();
        }
    }

    private void renderAll() {
        if (isDestroyed() || homeScreen == null || settingsScreen == null) {
            return;
        }
        List<DiscoveredSensor> homeSensors = (scanPhase == HomeState.ScanPhase.CHECKING)
                ? inProgressScanSensors
                : lastScannedSensors;
        HomeState homeState = HomeState.from(
                hasCameraPermission(),
                scanPhase,
                samsungCameraInstalled,
                homeSensors,
                selectedSensorIds,
                modelProfile
        );
        String recoveryHelp = FriendlyCopy.recoveryHelp(recoveryAttemptIndex, recoveryAlert);
        homeScreen.render(homeState, recoveryHelp, recoveryAlert);

        SettingsScreen.Model settingsModel = new SettingsScreen.Model(
                assistantSteps,
                completedAssistantStepIds,
                QuickTileCatalog.buildOptions(
                        modelProfile, lastScannedSensors, selectedSensorIds, samsungCameraInstalled),
                RescuePreferences.loadQuickTileAction(this),
                lastScannedSensors,
                selectedSensorIds,
                modelProfile,
                scanPhase == HomeState.ScanPhase.CHECKING,
                samsungCameraInstalled,
                technicalLog.buildInfo(modelProfile, oneUiGeneration)
        );
        settingsScreen.render(settingsModel);
    }

    // -------------------------------------------------------------------------
    // Inicio y acciones
    // -------------------------------------------------------------------------

    private void handleHomeAction(HomeState.Action action) {
        if (action == null) {
            return;
        }
        switch (action) {
            case GRANT_PERMISSION:
                requestCameraPermission();
                break;
            case CHECK_LENSES:
                triggerSensorScan();
                break;
            case TAKE_PHOTO:
                launchRearModeViaMap(ShootingModeMap.ModeKind.PRO_PHOTO);
                break;
            case RECORD_VIDEO:
                launchRearModeViaMap(ShootingModeMap.ModeKind.PRO_VIDEO);
                break;
            case READ_QR:
                launchRearQrIsolated();
                break;
            case OPEN_VIEWER:
                openViewerWithPreferredRear();
                break;
            case OPEN_FRONT_CAMERA:
                openViewerWithPreferredFront();
                break;
        }
    }

    private void openViewerWithPreferredRear() {
        List<DiscoveredSensor> publicRear =
                DynamicUiBuilder.getSelectablePublicRearSensors(lastScannedSensors, selectedSensorIds);
        if (!publicRear.isEmpty()) {
            String resolved = resolveCameraId(publicRear.get(0).id);
            if (resolved != null) {
                viewerPreferredCameraId = resolved;
                universalCameraController.setCurrentCameraId(resolved);
                persistViewerPreferences();
            }
        }
        showSection(BottomNavView.Section.CAMERA);
    }

    private void openViewerWithPreferredFront() {
        String frontId = resolveFirstUsableFrontId();
        if (frontId != null) {
            viewerPreferredCameraId = frontId;
            universalCameraController.setCurrentCameraId(frontId);
            persistViewerPreferences();
        }
        showSection(BottomNavView.Section.CAMERA);
    }

    private void handleLaunchIntent(Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (CameraConfig.ACTION_LAUNCH_REAR_PRO.equals(action)) {
            setIntent(new Intent(Intent.ACTION_MAIN));
            launchRearModeViaMap(ShootingModeMap.ModeKind.PRO_PHOTO);
        } else if (CameraConfig.ACTION_LAUNCH_REAR_QR.equals(action)) {
            setIntent(new Intent(Intent.ACTION_MAIN));
            launchRearQrIsolated();
        } else if (CameraConfig.ACTION_LAUNCH_REAR_VIDEO.equals(action)) {
            setIntent(new Intent(Intent.ACTION_MAIN));
            launchRearModeViaMap(ShootingModeMap.ModeKind.PRO_VIDEO);
        } else if (CameraConfig.ACTION_QUICK_RECOVERY.equals(action)) {
            setIntent(new Intent(Intent.ACTION_MAIN));
            executeQuickRecovery();
        } else if (CameraConfig.ACTION_LAUNCH_FRONT.equals(action)
                || CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER.equals(action)) {
            String sensorId = intent.getStringExtra(CameraConfig.EXTRA_SHORTCUT_SENSOR_ID);
            boolean isFrontAction = CameraConfig.ACTION_LAUNCH_FRONT.equals(action);
            setIntent(new Intent(Intent.ACTION_MAIN));

            String desired = (sensorId != null && !sensorId.trim().isEmpty())
                    ? sensorId.trim()
                    : (isFrontAction ? resolveFirstUsableFrontId() : viewerPreferredCameraId);
            String resolved = resolveCameraId(desired);
            boolean alreadyInCamera = (currentSection == BottomNavView.Section.CAMERA);
            if (resolved != null) {
                if (alreadyInCamera) {
                    switchViewerToCameraIdInternal(resolved, true, true);
                    return;
                }
                viewerPreferredCameraId = resolved;
                universalCameraController.setCurrentCameraId(resolved);
                persistViewerPreferences();
            }
            showSection(BottomNavView.Section.CAMERA);
        }
    }

    // -------------------------------------------------------------------------
    // Cámara, resolución de lentes y controles
    // -------------------------------------------------------------------------

    private void startCameraIfVisible() {
        if (isFinishing() || isDestroyed() || currentSection != BottomNavView.Section.CAMERA) {
            return;
        }
        if (!hasCameraPermission()) {
            cameraScreen.renderNoLens(false);
            cameraScreen.renderPermissionNeeded(true);
            return;
        }
        cameraScreen.renderPermissionNeeded(false);

        if (!activityInForeground
                || scanPhase == HomeState.ScanPhase.CHECKING
                || sensorScanner.isScanning()
                || pendingRecoveryRunnable != null) {
            return;
        }

        List<String> candidates = getViewerCandidateCameraIds();
        if (candidates.isEmpty()) {
            universalCameraController.stop();
            cameraScreen.renderNoLens(true);
            cameraScreen.renderLens("", false);
            return;
        }

        String targetId = resolveCameraId(viewerPreferredCameraId);
        if (targetId == null) {
            universalCameraController.stop();
            cameraScreen.renderNoLens(true);
            cameraScreen.renderLens("", false);
            return;
        }

        cameraScreen.renderNoLens(false);
        viewerPreferredCameraId = targetId;
        updateCameraLensPill(targetId, candidates.size() >= 2);
        universalCameraController.setCurrentCameraId(targetId);
        universalCameraController.start(cameraScreen.getPreview(), WindowEdgeToEdge.displayRotation(this));
    }

    private String resolveCameraId(String wanted) {
        return lensResolver.resolveCameraId(wanted, lastScannedSensors, selectedSensorIds);
    }

    private List<String> getViewerCandidateCameraIds() {
        return lensResolver.getCandidateCameraIds(lastScannedSensors, selectedSensorIds);
    }

    private boolean isFrontCandidate(String cameraId) {
        return lensResolver.isFrontCandidate(cameraId, lastScannedSensors);
    }

    private String resolveFirstUsableFrontId() {
        return lensResolver.resolveFirstUsableFrontId(lastScannedSensors, selectedSensorIds);
    }

    private void onSwitchViewerLensClicked() {
        cancelCountdown(false);
        List<String> candidates = getViewerCandidateCameraIds();
        if (candidates.size() < 2) {
            return;
        }
        String currentId = universalCameraController.getCurrentCameraId();
        int idx = candidates.indexOf(currentId);
        String nextId = candidates.get((idx + 1) % candidates.size());
        switchViewerToCameraIdInternal(nextId, true, true);
    }

    private void switchViewerToCameraIdInternal(
            String wantedId,
            boolean persistPreference,
            boolean resetFallback
    ) {
        String targetId = resolveCameraId(wantedId);
        if (targetId == null) {
            if (currentSection == BottomNavView.Section.CAMERA) {
                startCameraIfVisible();
            }
            return;
        }

        cancelCountdown(false);
        pendingVideoRecordAudioMode = null;
        viewerPreferredCameraId = targetId;
        currentCameraOpenedSuccessfully = false;
        pendingApplySavedFlash = true;
        pendingApplySavedAperture = true;
        if (resetFallback) {
            frontFallbackAttemptedForOpen = false;
        }

        List<String> candidates = getViewerCandidateCameraIds();
        updateCameraLensPill(targetId, candidates.size() >= 2);
        if (persistPreference) {
            persistViewerPreferences();
        }

        if (currentSection == BottomNavView.Section.CAMERA
                && activityInForeground
                && hasCameraPermission()
                && scanPhase != HomeState.ScanPhase.CHECKING
                && !sensorScanner.isScanning()) {
            cameraScreen.renderPermissionNeeded(false);
            cameraScreen.renderNoLens(false);
            if (cameraScreen.getPreview().isAvailable()) {
                universalCameraController.switchToCameraId(
                        targetId,
                        cameraScreen.getPreview(),
                        WindowEdgeToEdge.displayRotation(this)
                );
            } else {
                universalCameraController.setCurrentCameraId(targetId);
                universalCameraController.start(cameraScreen.getPreview(), WindowEdgeToEdge.displayRotation(this));
            }
        } else {
            universalCameraController.setCurrentCameraId(targetId);
        }
    }

    private void updateCameraLensPill(String cameraId, boolean canSwitch) {
        if (cameraScreen == null) {
            return;
        }
        cameraScreen.renderLens(resolveLensPillName(cameraId), canSwitch);
    }

    private String resolveLensPillName(String cameraId) {
        return lensResolver.pillNameFor(cameraId, lastScannedSensors, modelProfile);
    }

    private void onFlashButtonClicked() {
        universalCameraController.cycleFlashMode();
        viewerFlashMode = universalCameraController.getCapabilities().activeFlashMode;
        pendingApplySavedFlash = false;
        persistViewerPreferences();
    }

    private void onTimerButtonClicked() {
        if (countdownRemainingSeconds > 0) {
            cancelCountdown(false);
        }
        viewerTimerSeconds = CameraViewerMath.nextTimerSeconds(viewerTimerSeconds);
        cameraScreen.renderTimer(viewerTimerSeconds);
        persistViewerPreferences();
    }

    private void onGridButtonClicked() {
        viewerGridMode = viewerGridMode.next();
        cameraScreen.renderGrid(viewerGridMode);
        persistViewerPreferences();
    }

    private void onApertureButtonClicked() {
        universalCameraController.cycleAperture();
        viewerPreferredAperture = universalCameraController.getCapabilities().activeAperture;
        pendingApplySavedAperture = false;
        persistViewerPreferences();
    }

    private void onCapturePhotoClicked() {
        if (universalCameraController.isRecordingVideo()) {
            return;
        }
        if (countdownRemainingSeconds > 0) {
            cancelCountdown(false);
            return;
        }
        if (viewerTimerSeconds <= 0) {
            universalCameraController.capturePhoto(WindowEdgeToEdge.displayRotation(this));
            return;
        }
        startPhotoCountdown(viewerTimerSeconds);
    }

    private void startPhotoCountdown(int seconds) {
        cancelCountdown(false);
        countdownRemainingSeconds = seconds;
        cameraScreen.renderCountdown(countdownRemainingSeconds);
        updateBackCallbackRegistration();

        countdownRunnable = new Runnable() {
            @Override
            public void run() {
                countdownRemainingSeconds--;
                if (countdownRemainingSeconds > 0) {
                    cameraScreen.renderCountdown(countdownRemainingSeconds);
                    countdownHandler.postDelayed(this, COUNTDOWN_TICK_MS);
                } else {
                    countdownRunnable = null;
                    countdownRemainingSeconds = 0;
                    cameraScreen.renderCountdown(0);
                    updateBackCallbackRegistration();
                    universalCameraController.capturePhoto(WindowEdgeToEdge.displayRotation(MainActivity.this));
                }
            }
        };
        countdownHandler.postDelayed(countdownRunnable, COUNTDOWN_TICK_MS);
    }

    private void cancelCountdown(boolean recordNotice) {
        boolean wasActive = countdownRemainingSeconds > 0 || countdownRunnable != null;
        if (countdownRunnable != null) {
            countdownHandler.removeCallbacks(countdownRunnable);
            countdownRunnable = null;
        }
        countdownRemainingSeconds = 0;
        if (cameraScreen != null) {
            cameraScreen.renderCountdown(0);
        }
        if (wasActive) {
            updateBackCallbackRegistration();
            if (recordNotice) {
                technicalLog.record("Temporizador cancelado");
            }
        }
    }

    private void onRecordVideoClicked() {
        if (universalCameraController.isRecordingVideo()) {
            universalCameraController.stopVideoRecording();
            return;
        }
        cancelCountdown(false);

        boolean hasAudioPerm =
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        VideoRecordingState.StartDecision decision = VideoRecordingState.decideStart(
                hasAudioPerm,
                audioPermissionDeniedThisSession,
                false
        );

        switch (decision) {
            case REQUEST_AUDIO_PERMISSION:
                pendingVideoRecordAfterAudioPrompt = true;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO_PERMISSION);
                break;
            case START_WITH_AUDIO:
                universalCameraController.startVideoRecording(
                        WindowEdgeToEdge.displayRotation(this),
                        VideoRecordingState.AudioMode.WITH_AUDIO
                );
                break;
            case START_VIDEO_ONLY:
                technicalLog.record("Grabando video sin micrófono");
                universalCameraController.startVideoRecording(
                        WindowEdgeToEdge.displayRotation(this),
                        VideoRecordingState.AudioMode.VIDEO_ONLY_NO_MIC_PERMISSION
                );
                break;
        }
    }

    private void updateRecordingUi(boolean recording, long elapsedMs, VideoRecordingState.AudioMode audioMode) {
        if (cameraScreen != null) {
            boolean withAudio = (audioMode == null || audioMode == VideoRecordingState.AudioMode.WITH_AUDIO);
            String elapsed = recording ? VideoRecordingState.formatElapsedDuration(elapsedMs) : null;
            cameraScreen.renderRecording(recording, elapsed, withAudio);
        }
        updateBottomNavLock();
        updateKeepScreenOn();
        updateBackCallbackRegistration();
    }

    private void updateBottomNavLock() {
        if (bottomNavView == null) {
            return;
        }
        boolean recording = universalCameraController != null && universalCameraController.isRecordingVideo();
        boolean scanning = scanPhase == HomeState.ScanPhase.CHECKING || sensorScanner.isScanning();
        bottomNavView.setLocked(recording || scanning);
    }

    private void updateKeepScreenOn() {
        if (rootLayout == null) {
            return;
        }
        boolean recording = universalCameraController != null && universalCameraController.isRecordingVideo();
        boolean scanning = scanPhase == HomeState.ScanPhase.CHECKING || sensorScanner.isScanning();
        rootLayout.setKeepScreenOn(recording || scanning);
    }

    // -------------------------------------------------------------------------
    // Revisión de lentes y persistencia del último diagnóstico
    // -------------------------------------------------------------------------

    private void triggerSensorScan() {
        if (!hasCameraPermission()) {
            requestCameraPermission();
            return;
        }
        if (sensorScanner.isScanning() || scanPhase == HomeState.ScanPhase.CHECKING) {
            return;
        }

        cancelCountdown(false);
        pendingVideoRecordAudioMode = null;
        currentCameraOpenedSuccessfully = false;
        universalCameraController.stop();
        updateRecordingUi(false, 0L, null);

        scanPhase = HomeState.ScanPhase.CHECKING;
        scanPausedInBackground = false;
        inProgressScanSensors.clear();
        updateBottomNavLock();
        updateKeepScreenOn();
        renderAll();

        sensorScanner.startScan(modelProfile, new SensorScanner.ScanCallback() {
            @Override
            public void onScanStarted(int totalSensors) {
                if (isDestroyed()) {
                    return;
                }
                technicalLog.record("Revisando " + totalSensors + " sensores");
                renderAll();
            }

            @Override
            public void onSensorTested(int index, int total, DiscoveredSensor sensor) {
                if (isDestroyed()) {
                    return;
                }
                if (sensor != null) {
                    inProgressScanSensors.add(sensor);
                }
                renderAll();
            }

            @Override
            public void onScanCompleted(List<DiscoveredSensor> results, int healthyCount, int damagedCount) {
                if (isDestroyed()) {
                    return;
                }
                inProgressScanSensors.clear();
                if (scanPausedInBackground) {
                    scanPausedInBackground = false;
                    scanPhase = HomeState.ScanPhase.FAILED;
                    technicalLog.record("Revisión descartada porque la app pasó a segundo plano");
                    updateBottomNavLock();
                    updateKeepScreenOn();
                    renderAll();
                    startCameraIfVisible();
                    return;
                }

                List<DiscoveredSensor> previous = lastScannedSensors;
                lastScannedSensors = (results != null)
                        ? HomeState.filterUsableSensors(new ArrayList<>(results), samsungCameraInstalled)
                        : new ArrayList<>();
                selectedSensorIds = SensorSelectionState.selectionAfterScan(
                        RescuePreferences.loadSelectedSensorIds(MainActivity.this),
                        previous,
                        lastScannedSensors
                );
                RescuePreferences.saveSelectedSensorIds(MainActivity.this, selectedSensorIds);
                scanPhase = HomeState.ScanPhase.DONE;
                saveLastScanToPreferences();
                technicalLog.record("Revisión completa: " + healthyCount + " sanas, " + damagedCount + " dañadas");

                String resolved = resolveCameraId(viewerPreferredCameraId);
                if (resolved != null) {
                    viewerPreferredCameraId = resolved;
                    universalCameraController.setCurrentCameraId(resolved);
                    persistViewerPreferences();
                }

                updateDynamicShortcutsAndQuickTile();
                updateBottomNavLock();
                updateKeepScreenOn();
                renderAll();
                startCameraIfVisible();
            }

            @Override
            public void onScanError(String errorMessage) {
                if (isDestroyed()) {
                    return;
                }
                inProgressScanSensors.clear();
                scanPausedInBackground = false;
                scanPhase = HomeState.ScanPhase.FAILED;
                technicalLog.record("Error en revisión: " + errorMessage);
                updateBottomNavLock();
                updateKeepScreenOn();
                renderAll();
                startCameraIfVisible();
            }
        });
    }

    private void saveLastScanToPreferences() {
        try {
            String json = DiagnosticProfileCodec.encode(buildCurrentDiagnosticProfile());
            RescuePreferences.saveLastScanJson(this, json);
        } catch (RuntimeException e) {
            technicalLog.record("No se pudo guardar la última revisión: " + e.getMessage());
        }
    }

    private void restoreLastScanFromPreferences() {
        String savedJson = RescuePreferences.loadLastScanJson(this);
        if (savedJson == null) {
            scanPhase = HomeState.ScanPhase.NOT_CHECKED;
            return;
        }
        try {
            DiagnosticProfileCodec.DiagnosticProfile decoded = DiagnosticProfileCodec.decode(savedJson);
            if (decoded.discoveredSensors != null && !decoded.discoveredSensors.isEmpty()) {
                lastScannedSensors = HomeState.filterUsableSensors(
                        new ArrayList<>(decoded.discoveredSensors), samsungCameraInstalled);
                Set<String> savedSelection = RescuePreferences.loadSelectedSensorIds(this);
                selectedSensorIds = SensorSelectionState.sanitizeSelection(savedSelection, lastScannedSensors);
                scanPhase = HomeState.ScanPhase.DONE;
            } else {
                scanPhase = HomeState.ScanPhase.NOT_CHECKED;
            }
        } catch (RuntimeException e) {
            RescuePreferences.saveLastScanJson(this, null);
            lastScannedSensors = new ArrayList<>();
            scanPhase = HomeState.ScanPhase.NOT_CHECKED;
        }
    }

    // -------------------------------------------------------------------------
    // Cámara de Samsung, recuperación y asistente One UI
    // -------------------------------------------------------------------------

    private void launchRearModeViaMap(ShootingModeMap.ModeKind kind) {
        cancelCountdown(false);
        pendingVideoRecordAudioMode = null;
        currentCameraOpenedSuccessfully = false;
        universalCameraController.closeCameraOnly();
        updateRecordingUi(false, 0L, null);

        ShootingModeMap.ModeDescriptor descriptor = ShootingModeMap.resolve(modelProfile, oneUiGeneration, kind);
        lastLaunchedRearMode = kind;
        lastRearLaunchTimestampMs = System.currentTimeMillis();
        recoveryAttemptAdvancedOnLaunch = false;
        ShootingModeMap.LaunchVariant launched = OneUiSystemBridge.launchModeWithFallback(this, descriptor);
        if (launched == null) {
            lastRearLaunchTimestampMs = 0L;
            technicalLog.record("No se pudo abrir Samsung Camera en modo " + kind.name());
            notifyUser("No se pudo abrir la cámara de Samsung");
        }
    }

    private void launchRearQrIsolated() {
        cancelCountdown(false);
        pendingVideoRecordAudioMode = null;
        currentCameraOpenedSuccessfully = false;
        universalCameraController.closeCameraOnly();
        updateRecordingUi(false, 0L, null);

        ShootingModeMap.ModeDescriptor descriptor = ShootingModeMap.resolve(
                modelProfile, oneUiGeneration, ShootingModeMap.ModeKind.QR_SCANNER);
        lastLaunchedRearMode = ShootingModeMap.ModeKind.QR_SCANNER;
        lastRearLaunchTimestampMs = System.currentTimeMillis();
        recoveryAttemptAdvancedOnLaunch = false;
        ShootingModeMap.LaunchVariant launched = OneUiSystemBridge.launchModeWithFallback(this, descriptor);
        if (launched == null) {
            lastRearLaunchTimestampMs = 0L;
            technicalLog.record("No se pudo abrir el escáner QR de Samsung Camera");
            notifyUser("No se pudo abrir la cámara de Samsung");
        }
    }

    private void executeQuickRecovery() {
        if (pendingRecoveryRunnable != null) {
            recoveryHandler.removeCallbacks(pendingRecoveryRunnable);
            pendingRecoveryRunnable = null;
        }

        CameraRecoveryEngine.RecoveryPlan plan = CameraRecoveryEngine.buildRecoveryPlan(
                modelProfile, oneUiGeneration, lastLaunchedRearMode, recoveryAttemptIndex);

        if (plan.shouldResetLocalSession) {
            cancelCountdown(false);
            pendingVideoRecordAudioMode = null;
            currentCameraOpenedSuccessfully = false;
            universalCameraController.stop();
            updateRecordingUi(false, 0L, null);
        }

        if (plan.action == CameraRecoveryEngine.RecoveryAction.OPEN_CAMERA_APP_INFO) {
            boolean opened = OneUiSystemBridge.openSamsungCameraAppInfo(this);
            if (!opened) {
                technicalLog.record("No se pudo abrir App Info de Samsung Camera");
                notifyUser("No se pudo abrir la cámara de Samsung");
                return;
            }
            recoveryAttemptIndex = 0;
            recoveryAttemptAdvancedOnLaunch = false;
            recoveryAlert = false;
            technicalLog.record("App Info de Samsung Camera abierta (etapa final)");
            renderAll();
            return;
        }

        technicalLog.record("Ejecutando recuperación: " + plan.title);
        pendingRecoveryRunnable = () -> {
            pendingRecoveryRunnable = null;
            if (isFinishing() || isDestroyed()) {
                return;
            }
            lastRearLaunchTimestampMs = System.currentTimeMillis();
            boolean launched = OneUiSystemBridge.launchVariant(this, plan.launchVariant);
            if (!launched) {
                lastRearLaunchTimestampMs = 0L;
                recoveryAttemptAdvancedOnLaunch = false;
                technicalLog.record("No se pudo ejecutar recuperación: " + plan.title);
                notifyUser("No se pudo abrir la cámara de Samsung");
                return;
            }
            recoveryAttemptIndex = CameraRecoveryEngine.nextAttemptIndex(recoveryAttemptIndex, false);
            recoveryAttemptAdvancedOnLaunch = true;
            renderAll();
        };
        recoveryHandler.postDelayed(pendingRecoveryRunnable, plan.cooldownMs);
    }

    private void executeAssistantStepAction(OneUiAssistantGuide.AssistantStep step) {
        if (step == null) {
            return;
        }
        switch (step.action) {
            case LAUNCH_PRO_MODE:
                launchRearModeViaMap(ShootingModeMap.ModeKind.PRO_PHOTO);
                break;
            case OPEN_CAMERA_SETTINGS:
                ShootingModeMap.ModeDescriptor proDesc = ShootingModeMap.resolve(
                        modelProfile, oneUiGeneration, ShootingModeMap.ModeKind.PRO_PHOTO);
                String camMsg = OneUiSystemBridge.openCameraSettingsOrPro(this, proDesc);
                technicalLog.record(camMsg);
                if (camMsg.startsWith("No se pudo")) {
                    notifyUser("No se pudo abrir la cámara de Samsung");
                }
                break;
            case OPEN_SIDE_KEY_SETTINGS:
                String sideMsg = OneUiSystemBridge.openSideKeySettings(this);
                technicalLog.record(sideMsg);
                if (sideMsg.startsWith("No se pud")) {
                    notifyUser("Abre Ajustes y busca Funciones avanzadas");
                }
                break;
            case VERIFY_RECOVERY:
                executeQuickRecovery();
                break;
        }
    }

    // -------------------------------------------------------------------------
    // Atajos dinámicos y panel rápido
    // -------------------------------------------------------------------------

    private void updateDynamicShortcutsAndQuickTile() {
        QuickTileCatalog.syncShortcutsAndTile(
                this, modelProfile, lastScannedSensors, selectedSensorIds, samsungCameraInstalled);
    }

    private void onPinShortcutClicked() {
        boolean sent = QuickTileCatalog.pinFirstShortcut(
                this, modelProfile, lastScannedSensors, selectedSensorIds, samsungCameraInstalled);
        notifyUser(sent
                ? "Atajo enviado a tu pantalla de inicio"
                : "Tu pantalla de inicio no admite atajos");
    }

    // -------------------------------------------------------------------------
    // Exportar e importar copia (.json vía SAF)
    // -------------------------------------------------------------------------

    private void launchSafExportProfile() {
        try {
            ProfileBackupIo.launchExport(this, REQUEST_EXPORT_PROFILE);
        } catch (RuntimeException e) {
            technicalLog.record("Error abriendo selector SAF para guardar: " + e.getMessage());
            notifyUser("No se pudo guardar la copia");
        }
    }

    private void launchSafImportProfile() {
        try {
            ProfileBackupIo.launchImport(this, REQUEST_IMPORT_PROFILE);
        } catch (RuntimeException e) {
            technicalLog.record("Error abriendo selector SAF para restaurar: " + e.getMessage());
            notifyUser("No se pudo abrir el selector de archivos");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT_PROFILE) {
            handleExportProfileUri(uri);
        } else if (requestCode == REQUEST_IMPORT_PROFILE) {
            handleImportProfileUri(uri);
        }
    }

    private void handleExportProfileUri(Uri uri) {
        try {
            ProfileBackupIo.writeProfile(this, uri, buildCurrentDiagnosticProfile());
            technicalLog.record("Copia guardada (" + lastScannedSensors.size() + " sensores)");
            notifyUser("Copia guardada");
        } catch (IOException | RuntimeException e) {
            technicalLog.record("Error guardando copia: " + e.getMessage());
            notifyUser("No se pudo guardar la copia");
        }
    }

    private void handleImportProfileUri(Uri uri) {
        try {
            DiagnosticProfileCodec.DiagnosticProfile profile = ProfileBackupIo.readProfile(this, uri);

            RescuePreferences.saveQuickTileAction(
                    this,
                    profile.quickTileAction,
                    FriendlyCopy.actionName(profile.quickTileAction)
            );
            completedAssistantStepIds = OneUiAssistantGuide.sanitizeCompletedStepIds(
                    profile.completedAssistantStepIds,
                    assistantSteps
            );
            RescuePreferences.saveAssistantCompletedSteps(this, completedAssistantStepIds);

            applyViewerPreferencesSnapshot(profile.viewerPreferences, true);
            RescuePreferences.saveViewerPreferences(this, profile.viewerPreferences);
            cameraScreen.renderGrid(viewerGridMode);
            cameraScreen.renderTimer(viewerTimerSeconds);

            boolean compatibleModel =
                    DiagnosticProfileCodec.isCompatibleModel(profile.deviceModel, TechnicalLog.safeDeviceModel());

            if (compatibleModel) {
                lastScannedSensors = HomeState.filterUsableSensors(
                        new ArrayList<>(profile.discoveredSensors), samsungCameraInstalled);
                if (!lastScannedSensors.isEmpty()) {
                    selectedSensorIds = SensorSelectionState.sanitizeSelection(
                            profile.selectedSensorIds,
                            lastScannedSensors
                    );
                    scanPhase = HomeState.ScanPhase.DONE;
                    saveLastScanToPreferences();
                } else {
                    selectedSensorIds = new LinkedHashSet<>(profile.selectedSensorIds);
                    scanPhase = HomeState.ScanPhase.NOT_CHECKED;
                    RescuePreferences.saveLastScanJson(this, null);
                }
                RescuePreferences.saveSelectedSensorIds(this, selectedSensorIds);
                String resolved = resolveCameraId(viewerPreferredCameraId);
                if (resolved != null) {
                    viewerPreferredCameraId = resolved;
                    universalCameraController.setCurrentCameraId(resolved);
                }
                updateDynamicShortcutsAndQuickTile();
                renderAll();
                technicalLog.record("Copia restaurada (" + lastScannedSensors.size() + " sensores)");
                notifyUser("Copia restaurada");
            } else {
                // Los sensores de otro modelo no son válidos como revisión de este teléfono
                lastScannedSensors = new ArrayList<>();
                selectedSensorIds = new LinkedHashSet<>(profile.selectedSensorIds);
                RescuePreferences.saveSelectedSensorIds(this, selectedSensorIds);
                RescuePreferences.saveLastScanJson(this, null);
                scanPhase = HomeState.ScanPhase.NOT_CHECKED;
                String resolved = resolveCameraId(viewerPreferredCameraId);
                if (resolved != null) {
                    viewerPreferredCameraId = resolved;
                    universalCameraController.setCurrentCameraId(resolved);
                }
                updateDynamicShortcutsAndQuickTile();
                renderAll();
                technicalLog.record("Copia de otro modelo (" + profile.deviceModel + "): sensores descartados");
                notifyUser("Esa copia es de otro teléfono. Revisa tus lentes.");
            }
        } catch (IOException | RuntimeException e) {
            technicalLog.record("Error importando copia: " + e.getMessage());
            notifyUser("Ese archivo no es una copia de Rescue Cam");
        }
    }

    private DiagnosticProfileCodec.DiagnosticProfile buildCurrentDiagnosticProfile() {
        return new DiagnosticProfileCodec.DiagnosticProfile(
                CameraConfig.PROFILE_SCHEMA_VERSION,
                CameraConfig.APP_VERSION,
                System.currentTimeMillis(),
                TechnicalLog.safeDeviceModel(),
                modelProfile.marketingName,
                oneUiGeneration,
                selectedSensorIds,
                RescuePreferences.loadQuickTileAction(this),
                RescuePreferences.loadQuickTileLabel(this),
                completedAssistantStepIds,
                buildCurrentViewerPreferencesSnapshot(),
                lastScannedSensors
        );
    }

    private void applyViewerPreferencesSnapshot(
            DiagnosticProfileCodec.ViewerPreferencesSnapshot snapshot,
            boolean resetPendingFlags
    ) {
        DiagnosticProfileCodec.ViewerPreferencesSnapshot safe =
                (snapshot != null) ? snapshot : DiagnosticProfileCodec.ViewerPreferencesSnapshot.defaults();
        viewerPreferredCameraId = safe.preferredCameraId;
        viewerGridMode = safe.gridMode;
        viewerTimerSeconds = safe.timerSeconds;
        viewerFlashMode = safe.flashMode;
        viewerPreferredAperture = safe.preferredAperture;
        if (resetPendingFlags) {
            pendingApplySavedFlash = true;
            pendingApplySavedAperture = true;
        }
    }

    private DiagnosticProfileCodec.ViewerPreferencesSnapshot buildCurrentViewerPreferencesSnapshot() {
        String activeId = (viewerPreferredCameraId != null && !viewerPreferredCameraId.trim().isEmpty())
                ? viewerPreferredCameraId
                : CameraConfig.FRONT_CAMERA_WIDE_ID;
        return new DiagnosticProfileCodec.ViewerPreferencesSnapshot(
                activeId,
                viewerGridMode,
                viewerTimerSeconds,
                viewerFlashMode,
                viewerPreferredAperture
        );
    }

    private void persistViewerPreferences() {
        RescuePreferences.saveViewerPreferences(this, buildCurrentViewerPreferencesSnapshot());
    }

    // -------------------------------------------------------------------------
    // Permisos
    // -------------------------------------------------------------------------

    private boolean hasCameraPermission() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        cameraPermissionRequestedAtMs = SystemClock.elapsedRealtime();
        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
    }

    private void openAppDetailsSettings() {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)
            );
            startActivity(intent);
        } catch (RuntimeException e) {
            technicalLog.record("No se pudieron abrir los ajustes de la app: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            long elapsed = SystemClock.elapsedRealtime() - cameraPermissionRequestedAtMs;
            boolean hadTimestamp = cameraPermissionRequestedAtMs > 0L;
            cameraPermissionRequestedAtMs = 0L;

            if (granted) {
                renderAll();
                startCameraIfVisible();
            } else {
                pendingVideoRecordAudioMode = null;
                renderAll();
                startCameraIfVisible();
                // Si el sistema rechaza en < 500 ms sin explicación, el permiso quedó bloqueado para siempre
                // (una respuesta vacía es solo una petición interrumpida, p. ej. por un doble toque)
                if (grantResults.length > 0
                        && hadTimestamp
                        && elapsed < PERMISSION_INSTANT_DENIAL_MS
                        && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                    openAppDetailsSettings();
                }
            }
        } else if (requestCode == REQUEST_AUDIO_PERMISSION) {
            if (!pendingVideoRecordAfterAudioPrompt) {
                return;
            }
            pendingVideoRecordAfterAudioPrompt = false;
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            VideoRecordingState.AudioMode mode =
                    VideoRecordingState.resolveAudioModeAfterPermissionResult(granted, false);
            if (!granted) {
                audioPermissionDeniedThisSession = true;
                technicalLog.record("Micrófono denegado: grabando video sin sonido");
            }
            if (currentSection == BottomNavView.Section.CAMERA) {
                if (currentCameraOpenedSuccessfully) {
                    universalCameraController.startVideoRecording(WindowEdgeToEdge.displayRotation(this), mode);
                } else {
                    pendingVideoRecordAudioMode = mode;
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Navegación Volver (API 33+ predictivo y legado API < 33)
    // -------------------------------------------------------------------------

    private boolean hasInternalBackAction() {
        if (universalCameraController != null && universalCameraController.isRecordingVideo()) {
            return true;
        }
        if (countdownRemainingSeconds > 0 || countdownRunnable != null) {
            return true;
        }
        return currentSection != BottomNavView.Section.HOME;
    }

    private boolean handleBack() {
        if (universalCameraController != null && universalCameraController.isRecordingVideo()) {
            universalCameraController.stopVideoRecording();
            return true;
        }
        if (countdownRemainingSeconds > 0 || countdownRunnable != null) {
            cancelCountdown(false);
            return true;
        }
        if (currentSection == BottomNavView.Section.SETTINGS) {
            if (settingsScreen != null && settingsScreen.goBack()) {
                return true;
            }
            showSection(BottomNavView.Section.HOME);
            return true;
        }
        if (currentSection == BottomNavView.Section.CAMERA) {
            showSection(BottomNavView.Section.HOME);
            return true;
        }
        return false;
    }

    private void updateBackCallbackRegistration() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        boolean shouldRegister = hasInternalBackAction();
        if (shouldRegister && !backCallbackRegistered) {
            if (backInvokedCallback == null) {
                backInvokedCallback = this::handleBack;
            }
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    backInvokedCallback
            );
            backCallbackRegistered = true;
        } else if (!shouldRegister && backCallbackRegistered) {
            unregisterBackCallback();
        }
    }

    private void unregisterBackCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && backCallbackRegistered
                && backInvokedCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backInvokedCallback);
            backCallbackRegistered = false;
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (!handleBack()) {
            super.onBackPressed();
        }
    }

    // -------------------------------------------------------------------------
    // Callbacks de UniversalCameraController.Listener
    // -------------------------------------------------------------------------

    @Override
    public void onPreviewSizeChosen(int width, int height) {
        if (isDestroyed()) {
            return;
        }
        lastPreviewWidth = width;
        lastPreviewHeight = height;
        if (cameraScreen != null) {
            cameraScreen.applyPreviewTransform(width, height, WindowEdgeToEdge.displayRotation(this));
        }
    }

    @Override
    public void onStatusChanged(String message) {
        if (isDestroyed()) {
            return;
        }
        technicalLog.record(message);
        if (message != null && message.startsWith("Activa:")) {
            currentCameraOpenedSuccessfully = true;
            frontFallbackAttemptedForOpen = false;
            if (pendingVideoRecordAudioMode != null) {
                VideoRecordingState.AudioMode mode = pendingVideoRecordAudioMode;
                pendingVideoRecordAudioMode = null;
                universalCameraController.startVideoRecording(WindowEdgeToEdge.displayRotation(this), mode);
            }
        }
    }

    @Override
    public void onCapabilitiesChanged(UniversalCameraController.ViewerCapabilities capabilities) {
        if (isDestroyed() || capabilities == null) {
            return;
        }
        if (pendingApplySavedFlash) {
            pendingApplySavedFlash = false;
            if (capabilities.flashAvailable && viewerFlashMode != capabilities.activeFlashMode) {
                universalCameraController.setFlashMode(viewerFlashMode);
                return;
            }
        }
        if (pendingApplySavedAperture) {
            pendingApplySavedAperture = false;
            if (capabilities.apertureCaps != null
                    && capabilities.apertureCaps.variableApertureSupported
                    && viewerPreferredAperture > 0.0f
                    && Math.abs(capabilities.activeAperture - viewerPreferredAperture) > 0.05f) {
                universalCameraController.setAperture(viewerPreferredAperture);
                return;
            }
        }
        if (cameraScreen != null) {
            cameraScreen.renderCapabilities(capabilities);
            List<String> candidates = getViewerCandidateCameraIds();
            String pillName = !lastScannedSensors.isEmpty()
                    ? resolveLensPillName(capabilities.cameraId)
                    : (capabilities.isFrontFacing ? "Frontal" : "Trasera");
            cameraScreen.renderLens(pillName, candidates.size() >= 2);
        }
    }

    @Override
    public void onPhotoSaved(MediaStoreSaver.SaveResult result) {
        if (isDestroyed()) {
            return;
        }
        technicalLog.record("Foto guardada: " + (result != null ? result.fileName : ""));
        notifyUser("Foto guardada");
    }

    @Override
    public void onVideoRecordingStarted(VideoRecordingState.AudioMode audioMode) {
        if (isDestroyed()) {
            return;
        }
        updateRecordingUi(true, 0L, audioMode);
        if (cameraScreen != null) {
            cameraScreen.renderCapabilities(universalCameraController.getCapabilities());
        }
    }

    @Override
    public void onVideoRecordingTick(long elapsedMs, VideoRecordingState.AudioMode audioMode) {
        if (isDestroyed()) {
            return;
        }
        updateRecordingUi(true, elapsedMs, audioMode);
    }

    @Override
    public void onVideoSaved(
            MediaStoreSaver.SaveResult result,
            long durationMs,
            VideoRecordingState.AudioMode audioMode
    ) {
        if (isDestroyed()) {
            return;
        }
        updateRecordingUi(false, 0L, audioMode);
        String duration = VideoRecordingState.formatElapsedDuration(durationMs);
        technicalLog.record("Video guardado (" + duration + "): " + (result != null ? result.fileName : ""));
        notifyUser("Video guardado");
    }

    @Override
    public void onVideoRecordingAborted(String reason) {
        if (isDestroyed()) {
            return;
        }
        updateRecordingUi(false, 0L, null);
        technicalLog.record("Video abortado: " + reason);
        notifyCameraError(FriendlyCopy.videoAborted(reason));
    }

    @Override
    public void onError(String error) {
        if (isDestroyed()) {
            return;
        }
        technicalLog.record(error);
        pendingVideoRecordAudioMode = null;

        if (CameraRecoveryEngine.isCameraErrorMessageLockup(error)) {
            recoveryAlert = true;
            renderAll();
        }

        String activeId = (universalCameraController != null)
                ? universalCameraController.getCurrentCameraId()
                : viewerPreferredCameraId;
        if (!currentCameraOpenedSuccessfully
                && !frontFallbackAttemptedForOpen
                && currentSection == BottomNavView.Section.CAMERA
                && !isFrontCandidate(activeId)) {
            String frontFallbackId = resolveFirstUsableFrontId();
            if (frontFallbackId != null && !frontFallbackId.equals(activeId)) {
                frontFallbackAttemptedForOpen = true;
                switchViewerToCameraIdInternal(frontFallbackId, true, false);
                notifyCameraError("Esa lente no respondió. Volvimos a la frontal.");
                return;
            }
        }

        notifyCameraError(FriendlyCopy.cameraError(error));
    }

    // -------------------------------------------------------------------------
    // Mensajes, detalles técnicos y utilidades
    // -------------------------------------------------------------------------

    private void notifyUser(String message) {
        if (isDestroyed() || message == null || message.trim().isEmpty()) {
            return;
        }
        if (currentSection == BottomNavView.Section.CAMERA && cameraScreen != null) {
            cameraScreen.showMessage(message);
        } else {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    private void notifyCameraError(String userMessage) {
        if (technicalLog.shouldShowError(userMessage)) {
            notifyUser(userMessage);
        }
    }

    private boolean isSamsungCameraInstalled() {
        try {
            getPackageManager().getPackageInfo(CameraConfig.SAMSUNG_CAMERA_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return false;
        }
    }

    private static BottomNavView.Section parseSection(String name) {
        if (name == null) {
            return BottomNavView.Section.HOME;
        }
        try {
            return BottomNavView.Section.valueOf(name);
        } catch (IllegalArgumentException e) {
            return BottomNavView.Section.HOME;
        }
    }

    private static SettingsScreen.Page parseSettingsPage(String name) {
        if (name == null) {
            return SettingsScreen.Page.MAIN;
        }
        try {
            return SettingsScreen.Page.valueOf(name);
        } catch (IllegalArgumentException e) {
            return SettingsScreen.Page.MAIN;
        }
    }

}
