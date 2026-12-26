package com.s23plus.camera;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Estado inmutable de la pantalla de inicio, calculado solo a partir de los datos del diagnóstico.
 */
public final class HomeState {

    public enum ScanPhase {
        NOT_CHECKED,
        CHECKING,
        DONE,
        FAILED
    }

    public enum Action {
        GRANT_PERMISSION,
        CHECK_LENSES,
        TAKE_PHOTO,
        RECORD_VIDEO,
        READ_QR,
        OPEN_VIEWER,
        OPEN_FRONT_CAMERA
    }

    public enum LensStatus {
        UNCHECKED("Sin revisar"),
        CHECKING("Revisando…"),
        WORKS("Funciona"),
        DAMAGED("Dañada"),
        OFF("No la usas");

        public final String label;

        LensStatus(String label) {
            this.label = label;
        }
    }

    public static final class LensItem {
        public final String sensorId;
        public final String name;
        public final LensStatus status;

        public LensItem(String sensorId, String name, LensStatus status) {
            this.sensorId = sensorId == null ? "" : sensorId;
            this.name = name == null ? "" : name;
            this.status = status == null ? LensStatus.UNCHECKED : status;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof LensItem)) {
                return false;
            }
            LensItem other = (LensItem) o;
            return sensorId.equals(other.sensorId)
                    && name.equals(other.name)
                    && status == other.status;
        }

        @Override
        public int hashCode() {
            return Objects.hash(sensorId, name, status);
        }

        @Override
        public String toString() {
            return "LensItem{" + sensorId + ", " + name + ", " + status + "}";
        }
    }

    public static final class ActionItem {
        public final Action action;
        public final String label;
        public final boolean enabled;

        public ActionItem(Action action, String label, boolean enabled) {
            this.action = action;
            this.label = label == null ? "" : label;
            this.enabled = enabled;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ActionItem)) {
                return false;
            }
            ActionItem other = (ActionItem) o;
            return enabled == other.enabled
                    && action == other.action
                    && label.equals(other.label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(action, label, enabled);
        }

        @Override
        public String toString() {
            return "ActionItem{" + action + ", " + label + ", enabled=" + enabled + "}";
        }
    }

    public final String title;
    public final String help;
    public final ActionItem primaryAction;
    public final List<ActionItem> secondaryActions;
    public final List<LensItem> lenses;
    public final boolean showRecovery;

    private HomeState(
            String title,
            String help,
            ActionItem primaryAction,
            List<ActionItem> secondaryActions,
            List<LensItem> lenses,
            boolean showRecovery
    ) {
        this.title = title;
        this.help = help;
        this.primaryAction = primaryAction;
        this.secondaryActions = secondaryActions == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(secondaryActions));
        this.lenses = lenses == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(lenses));
        this.showRecovery = showRecovery;
    }

    public static HomeState from(
            boolean hasPermission,
            ScanPhase phase,
            boolean samsungCameraInstalled,
            List<DiscoveredSensor> sensors,
            Set<String> selectedIds,
            SamsungModelDatabase.ModelProfile profile
    ) {
        ScanPhase safePhase = phase != null ? phase : ScanPhase.NOT_CHECKED;
        List<DiscoveredSensor> safeSensors = sanitizeSensors(sensors);
        List<DiscoveredSensor> usableSensors = filterUsableSensors(safeSensors, samsungCameraInstalled);
        Set<String> effectiveSelected = SensorSelectionState.sanitizeSelection(selectedIds, usableSensors);
        boolean showRecovery = samsungCameraInstalled
                && safePhase != ScanPhase.NOT_CHECKED
                && safePhase != ScanPhase.CHECKING;

        if (!hasPermission) {
            List<LensItem> lenses = lensesForPhase(
                    safePhase, usableSensors, effectiveSelected, profile);
            List<ActionItem> secondary = samsungCameraInstalled
                    ? Collections.singletonList(new ActionItem(Action.TAKE_PHOTO, "Tomar foto", true))
                    : Collections.emptyList();
            return new HomeState(
                    "Necesitamos permiso para la cámara",
                    "Solo para revisar las lentes y tomar fotos.",
                    new ActionItem(Action.GRANT_PERMISSION, "Dar permiso", true),
                    secondary,
                    lenses,
                    showRecovery
            );
        }

        if (safePhase == ScanPhase.NOT_CHECKED) {
            return new HomeState(
                    "Veamos qué lentes sirven",
                    "Probamos cada una. Tarda unos segundos y no guarda fotos.",
                    new ActionItem(Action.CHECK_LENSES, "Revisar mi cámara", true),
                    Collections.emptyList(),
                    buildExpectedLenses(profile),
                    false
            );
        }

        if (safePhase == ScanPhase.CHECKING) {
            return new HomeState(
                    "Revisando tus lentes",
                    "No cierres la app.",
                    new ActionItem(Action.CHECK_LENSES, "Revisando…", false),
                    Collections.emptyList(),
                    buildCheckingLenses(profile, usableSensors, effectiveSelected),
                    false
            );
        }

        if (safePhase == ScanPhase.FAILED) {
            List<LensItem> reviewed = buildReviewedLenses(usableSensors, effectiveSelected, profile);
            List<LensItem> lenses = reviewed.isEmpty() ? buildExpectedLenses(profile) : reviewed;
            return new HomeState(
                    "No pudimos terminar la revisión",
                    "Cierra otras apps que usen la cámara.",
                    new ActionItem(Action.CHECK_LENSES, "Intentar de nuevo", true),
                    Collections.emptyList(),
                    lenses,
                    showRecovery
            );
        }

        List<LensItem> reviewed = buildReviewedLenses(usableSensors, effectiveSelected, profile);
        int totalRear = reviewed.size();
        int workingRear = 0;
        int activeRear = 0;
        int damagedRear = 0;
        for (LensItem item : reviewed) {
            if (item.status == LensStatus.WORKS) {
                workingRear++;
                activeRear++;
            } else if (item.status == LensStatus.OFF) {
                workingRear++;
            } else if (item.status == LensStatus.DAMAGED) {
                damagedRear++;
            }
        }
        boolean anyFrontWorks = hasWorkingFrontSensor(usableSensors);

        if (workingRear == 0 && !anyFrontWorks) {
            return new HomeState(
                    "Ninguna lente responde",
                    "Reinicia el teléfono y vuelve a intentar.",
                    new ActionItem(Action.CHECK_LENSES, "Intentar de nuevo", true),
                    Collections.emptyList(),
                    reviewed,
                    showRecovery
            );
        }

        if (workingRear == 0) {
            return new HomeState(
                    "Ninguna lente trasera responde",
                    "Puedes usar la frontal mientras tanto.",
                    new ActionItem(Action.OPEN_FRONT_CAMERA, "Usar la cámara frontal", true),
                    Collections.emptyList(),
                    reviewed,
                    showRecovery
            );
        }

        if (activeRear == 0) {
            return new HomeState(
                    "No elegiste lentes traseras",
                    "Actívalas en Ajustes, en Lentes.",
                    new ActionItem(Action.OPEN_FRONT_CAMERA, "Usar la cámara frontal", true),
                    Collections.emptyList(),
                    reviewed,
                    showRecovery
            );
        }

        String title;
        String help;
        if (workingRear == totalRear) {
            title = totalRear == 1
                    ? "Tu lente funciona"
                    : "Tus " + totalRear + " lentes funcionan";
            help = "Elige qué quieres hacer.";
        } else {
            title = workingRear == 1
                    ? "1 de " + totalRear + " lentes funciona"
                    : workingRear + " de " + totalRear + " lentes funcionan";
            if (damagedRear == 1) {
                help = "Abrimos la cámara sin tocar la dañada.";
            } else if (damagedRear > 1) {
                help = "Abrimos la cámara sin tocar las dañadas.";
            } else {
                help = "Elige qué quieres hacer.";
            }
        }

        ActionItem primary;
        List<ActionItem> secondary;
        if (samsungCameraInstalled) {
            primary = new ActionItem(Action.TAKE_PHOTO, "Tomar foto", true);
            List<ActionItem> sec = new ArrayList<>(2);
            sec.add(new ActionItem(Action.RECORD_VIDEO, "Grabar video", true));
            if (includesQrAction(profile, safeSensors, selectedIds)) {
                sec.add(new ActionItem(Action.READ_QR, "Leer un QR", true));
            }
            secondary = sec;
        } else {
            primary = new ActionItem(Action.OPEN_VIEWER, "Abrir la cámara de Rescue Cam", true);
            secondary = Collections.emptyList();
        }

        return new HomeState(title, help, primary, secondary, reviewed, showRecovery);
    }

    private static List<LensItem> lensesForPhase(
            ScanPhase phase,
            List<DiscoveredSensor> usableSensors,
            Set<String> effectiveSelected,
            SamsungModelDatabase.ModelProfile profile
    ) {
        if (phase == ScanPhase.DONE) {
            return buildReviewedLenses(usableSensors, effectiveSelected, profile);
        }
        if (phase == ScanPhase.CHECKING) {
            return buildCheckingLenses(profile, usableSensors, effectiveSelected);
        }
        if (phase == ScanPhase.FAILED) {
            List<LensItem> reviewed = buildReviewedLenses(usableSensors, effectiveSelected, profile);
            return reviewed.isEmpty() ? buildExpectedLenses(profile) : reviewed;
        }
        return buildExpectedLenses(profile);
    }

    private static List<LensItem> buildExpectedLenses(SamsungModelDatabase.ModelProfile profile) {
        List<LensItem> expected = new ArrayList<>(3);
        String mainId = (profile != null && isNonBlank(profile.rearMainStandaloneId))
                ? profile.rearMainStandaloneId
                : "0";
        expected.add(new LensItem(mainId, "Principal", LensStatus.UNCHECKED));

        if (profile != null && isNonBlank(profile.rearTeleStandaloneId)
                && !profile.rearTeleStandaloneId.equals(mainId)) {
            expected.add(new LensItem(profile.rearTeleStandaloneId, "Zoom", LensStatus.UNCHECKED));
        }
        if (profile != null && profile.hasUltraWideFaultProneHistory && !"2".equals(mainId)) {
            expected.add(new LensItem("2", "Gran angular", LensStatus.UNCHECKED));
        }
        return expected;
    }

    private static List<LensItem> buildCheckingLenses(
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> testedSensors,
            Set<String> effectiveSelected
    ) {
        List<LensItem> expected = buildExpectedLenses(profile);
        List<LensItem> result = new ArrayList<>(expected.size());
        boolean markedChecking = false;
        for (LensItem item : expected) {
            DiscoveredSensor tested = findById(testedSensors, item.sensorId);
            if (tested != null) {
                result.add(new LensItem(item.sensorId, item.name, statusFor(tested, effectiveSelected)));
            } else if (!markedChecking) {
                result.add(new LensItem(item.sensorId, item.name, LensStatus.CHECKING));
                markedChecking = true;
            } else {
                result.add(new LensItem(item.sensorId, item.name, LensStatus.UNCHECKED));
            }
        }
        return result;
    }

    private static List<LensItem> buildReviewedLenses(
            List<DiscoveredSensor> usableSensors,
            Set<String> effectiveSelected,
            SamsungModelDatabase.ModelProfile profile
    ) {
        List<LensItem> items = new ArrayList<>();
        for (DiscoveredSensor sensor : usableSensors) {
            if (sensor.facing != 0) {
                continue;
            }
            String name = LensNames.nameFor(sensor, profile, usableSensors);
            if (LensNames.GROUP_NAME.equals(name)) {
                continue;
            }
            items.add(new LensItem(sensor.id, name, statusFor(sensor, effectiveSelected)));
        }
        items.sort(Comparator.comparingInt(item -> nameOrder(item.name)));
        return items;
    }

    private static int nameOrder(String name) {
        if ("Principal".equals(name)) {
            return 0;
        }
        if ("Zoom".equals(name)) {
            return 1;
        }
        if ("Gran angular".equals(name)) {
            return 2;
        }
        return 3;
    }

    private static LensStatus statusFor(DiscoveredSensor sensor, Set<String> effectiveSelected) {
        if (sensor.health == SensorHealth.HEALTHY || sensor.health == SensorHealth.HAL_PRIVATE) {
            return (sensor.id != null && effectiveSelected.contains(sensor.id))
                    ? LensStatus.WORKS
                    : LensStatus.OFF;
        }
        if (sensor.health == SensorHealth.DAMAGED) {
            return LensStatus.DAMAGED;
        }
        return LensStatus.UNCHECKED;
    }

    private static boolean hasWorkingFrontSensor(List<DiscoveredSensor> sensors) {
        for (DiscoveredSensor sensor : sensors) {
            if (sensor.facing == 1 && SensorSelectionState.isSelectable(sensor)) {
                return true;
            }
        }
        return false;
    }

    private static boolean includesQrAction(
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> sensors,
            Set<String> selectedIds
    ) {
        List<RescueActionSpec> specs = DynamicUiBuilder.buildRearActionSpecs(profile, sensors, selectedIds);
        for (RescueActionSpec spec : specs) {
            if (spec != null && spec.actionType == RescueActionSpec.ActionType.REAR_QR_DIRECT) {
                return true;
            }
        }
        return false;
    }

    private static List<DiscoveredSensor> sanitizeSensors(List<DiscoveredSensor> sensors) {
        if (sensors == null || sensors.isEmpty()) {
            return Collections.emptyList();
        }
        List<DiscoveredSensor> clean = new ArrayList<>(sensors.size());
        for (DiscoveredSensor sensor : sensors) {
            if (sensor != null) {
                clean.add(sensor);
            }
        }
        return clean;
    }

    /** Sin la cámara de Samsung, las lentes que solo ella puede abrir no existen para la persona. */
    static List<DiscoveredSensor> filterUsableSensors(
            List<DiscoveredSensor> sensors,
            boolean samsungCameraInstalled
    ) {
        if (samsungCameraInstalled || sensors.isEmpty()) {
            return sensors;
        }
        List<DiscoveredSensor> filtered = new ArrayList<>(sensors.size());
        for (DiscoveredSensor sensor : sensors) {
            if (sensor.health != SensorHealth.HAL_PRIVATE) {
                filtered.add(sensor);
            }
        }
        return filtered;
    }

    private static DiscoveredSensor findById(List<DiscoveredSensor> sensors, String id) {
        if (id == null) {
            return null;
        }
        for (DiscoveredSensor sensor : sensors) {
            if (id.equals(sensor.id)) {
                return sensor;
            }
        }
        return null;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
