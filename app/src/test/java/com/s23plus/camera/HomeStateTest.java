package com.s23plus.camera;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pruebas unitarias para HomeState.
 */
public final class HomeStateTest {

    public static void main(String[] args) {
        testLensStatusLabels();
        testNoPermissionWithAndWithoutSamsungCamera();
        testNotCheckedExpectedLenses();
        testCheckingInitialAndPartialProgress();
        testFailedPhase();
        testNoLensesWorkAndZeroLenses();
        testNoRearLensesWorkButFrontWorks();
        testWorkingRearButNoneSelected();
        testAllWorkSingularAndPluralIncludingSixLenses();
        testSomeWorkSingularPluralDamagedAndUnknown();
        testRealS23PlusCase();
        testOneLensOffAndQrOmittedWhenOnlyZoomSelected();
        testUnknownModelWithoutSamsungCamera();
        testImmutabilityAndNullTolerance();
        System.out.println("PASS: Todas las pruebas unitarias de HomeStateTest finalizaron con exito (14/14).");
    }

    private static DiscoveredSensor sensor(String id, int facing, SensorHealth health) {
        return new DiscoveredSensor(id, "Sensor " + id, facing, 4000, 3000, 4.0f, 1.8f, health, "");
    }

    private static Set<String> setOf(String... ids) {
        return new LinkedHashSet<>(Arrays.asList(ids));
    }

    private static void testLensStatusLabels() {
        assertEquals("Sin revisar", HomeState.LensStatus.UNCHECKED.label, "UNCHECKED label");
        assertEquals("Revisando…", HomeState.LensStatus.CHECKING.label, "CHECKING label");
        assertEquals("Funciona", HomeState.LensStatus.WORKS.label, "WORKS label");
        assertEquals("Dañada", HomeState.LensStatus.DAMAGED.label, "DAMAGED label");
        assertEquals("No la usas", HomeState.LensStatus.OFF.label, "OFF label");
    }

    private static void testNoPermissionWithAndWithoutSamsungCamera() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");

        HomeState withSamsung = HomeState.from(
                false, HomeState.ScanPhase.NOT_CHECKED, true, null, null, s23);
        assertEquals("Necesitamos permiso para la cámara", withSamsung.title, "titulo sin permiso");
        assertEquals("Solo para revisar las lentes y tomar fotos.", withSamsung.help, "ayuda sin permiso");
        assertAction(withSamsung.primaryAction, HomeState.Action.GRANT_PERMISSION, "Dar permiso", true);
        assertEquals(1, withSamsung.secondaryActions.size(), "secundaria con Samsung");
        assertAction(withSamsung.secondaryActions.get(0), HomeState.Action.TAKE_PHOTO, "Tomar foto", true);
        assertFalse(withSamsung.showRecovery, "showRecovery false en NOT_CHECKED");
        assertEquals(3, withSamsung.lenses.size(), "S23+ espera 3 lentes");

        HomeState withoutSamsung = HomeState.from(
                false, HomeState.ScanPhase.NOT_CHECKED, false, null, null, s23);
        assertEquals("Necesitamos permiso para la cámara", withoutSamsung.title, "titulo sin permiso sin Samsung");
        assertTrue(withoutSamsung.secondaryActions.isEmpty(), "sin secundaria cuando falta Samsung Camera");
        assertFalse(withoutSamsung.showRecovery, "showRecovery false sin Samsung");

        // Sin permiso pero con fase DONE y Samsung instalada -> showRecovery true
        HomeState doneNoPerm = HomeState.from(
                false, HomeState.ScanPhase.DONE, true, Collections.emptyList(), null, s23);
        assertEquals("Necesitamos permiso para la cámara", doneNoPerm.title, "prioridad de sin permiso");
        assertTrue(doneNoPerm.showRecovery, "showRecovery true con Samsung y fase DONE");
    }

    private static void testNotCheckedExpectedLenses() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        HomeState state = HomeState.from(true, HomeState.ScanPhase.NOT_CHECKED, true, null, null, s23);

        assertEquals("Veamos qué lentes sirven", state.title, "titulo NOT_CHECKED");
        assertEquals("Probamos cada una. Tarda unos segundos y no guarda fotos.", state.help, "ayuda NOT_CHECKED");
        assertAction(state.primaryAction, HomeState.Action.CHECK_LENSES, "Revisar mi cámara", true);
        assertTrue(state.secondaryActions.isEmpty(), "sin secundarias en NOT_CHECKED");
        assertFalse(state.showRecovery, "showRecovery false en NOT_CHECKED");
        assertEquals(3, state.lenses.size(), "S23+ espera 3 lentes");
        assertLens(state.lenses.get(0), "56", "Principal", HomeState.LensStatus.UNCHECKED);
        assertLens(state.lenses.get(1), "52", "Zoom", HomeState.LensStatus.UNCHECKED);
        assertLens(state.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.UNCHECKED);

        // Modelo sin telefoto y sin historial de ultra-wide: solo Principal
        SamsungModelDatabase.ModelProfile s9 = SamsungModelDatabase.lookup("SM-G960U");
        HomeState s9State = HomeState.from(true, HomeState.ScanPhase.NOT_CHECKED, true, null, null, s9);
        assertEquals(1, s9State.lenses.size(), "S9 espera 1 lente");
        assertLens(s9State.lenses.get(0), "0", "Principal", HomeState.LensStatus.UNCHECKED);
    }

    private static void testCheckingInitialAndPartialProgress() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");

        // Inicio de revision (sin sensores probados todavia)
        HomeState initial = HomeState.from(
                true, HomeState.ScanPhase.CHECKING, true, Collections.emptyList(), null, s23);
        assertEquals("Revisando tus lentes", initial.title, "titulo CHECKING");
        assertEquals("No cierres la app.", initial.help, "ayuda CHECKING");
        assertAction(initial.primaryAction, HomeState.Action.CHECK_LENSES, "Revisando…", false);
        assertTrue(initial.secondaryActions.isEmpty(), "sin secundarias en CHECKING");
        assertFalse(initial.showRecovery, "showRecovery false en CHECKING");
        assertEquals(3, initial.lenses.size(), "3 lentes esperadas");
        assertLens(initial.lenses.get(0), "56", "Principal", HomeState.LensStatus.CHECKING);
        assertLens(initial.lenses.get(1), "52", "Zoom", HomeState.LensStatus.UNCHECKED);
        assertLens(initial.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.UNCHECKED);

        // Revision a medias: Principal probada (funciona), Zoom pendiente (CHECKING), Gran angular sin probar
        List<DiscoveredSensor> partial = Collections.singletonList(
                sensor("56", 0, SensorHealth.HAL_PRIVATE)
        );
        HomeState mid = HomeState.from(true, HomeState.ScanPhase.CHECKING, true, partial, null, s23);
        assertLens(mid.lenses.get(0), "56", "Principal", HomeState.LensStatus.WORKS);
        assertLens(mid.lenses.get(1), "52", "Zoom", HomeState.LensStatus.CHECKING);
        assertLens(mid.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.UNCHECKED);

        // Revision a medias fuera de orden (0 y 2 probados primero en Camera2): 2 DAMAGED, 56 CHECKING, 52 UNCHECKED
        List<DiscoveredSensor> outOfOrder = Arrays.asList(
                sensor("0", 0, SensorHealth.DAMAGED),
                sensor("2", 0, SensorHealth.DAMAGED)
        );
        HomeState midOutOfOrder = HomeState.from(true, HomeState.ScanPhase.CHECKING, true, outOfOrder, null, s23);
        assertLens(midOutOfOrder.lenses.get(0), "56", "Principal", HomeState.LensStatus.CHECKING);
        assertLens(midOutOfOrder.lenses.get(1), "52", "Zoom", HomeState.LensStatus.UNCHECKED);
        assertLens(midOutOfOrder.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.DAMAGED);
    }

    private static void testFailedPhase() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        HomeState failedWithSamsung = HomeState.from(
                true, HomeState.ScanPhase.FAILED, true, Collections.emptyList(), null, s23);

        assertEquals("No pudimos terminar la revisión", failedWithSamsung.title, "titulo FAILED");
        assertEquals("Cierra otras apps que usen la cámara.", failedWithSamsung.help, "ayuda FAILED");
        assertAction(failedWithSamsung.primaryAction, HomeState.Action.CHECK_LENSES, "Intentar de nuevo", true);
        assertTrue(failedWithSamsung.secondaryActions.isEmpty(), "sin secundarias en FAILED");
        assertTrue(failedWithSamsung.showRecovery, "showRecovery true en FAILED con Samsung");

        HomeState failedNoSamsung = HomeState.from(
                true, HomeState.ScanPhase.FAILED, false, Collections.emptyList(), null, s23);
        assertFalse(failedNoSamsung.showRecovery, "showRecovery false en FAILED sin Samsung");
    }

    private static void testNoLensesWorkAndZeroLenses() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");

        // 0 lentes descubiertas
        HomeState zero = HomeState.from(
                true, HomeState.ScanPhase.DONE, true, Collections.emptyList(), null, s23);
        assertEquals("Ninguna lente responde", zero.title, "titulo con 0 lentes");
        assertEquals("Reinicia el teléfono y vuelve a intentar.", zero.help, "ayuda con 0 lentes");
        assertAction(zero.primaryAction, HomeState.Action.CHECK_LENSES, "Intentar de nuevo", true);
        assertTrue(zero.secondaryActions.isEmpty(), "sin secundarias cuando ninguna responde");
        assertTrue(zero.lenses.isEmpty(), "0 lentes revisadas");
        assertTrue(zero.showRecovery, "showRecovery true con Samsung y DONE");

        // Todas dañadas, incluida la frontal
        List<DiscoveredSensor> allDamaged = Arrays.asList(
                sensor("56", 0, SensorHealth.DAMAGED),
                sensor("1", 1, SensorHealth.DAMAGED)
        );
        HomeState noneWorks = HomeState.from(
                true, HomeState.ScanPhase.DONE, true, allDamaged, null, s23);
        assertEquals("Ninguna lente responde", noneWorks.title, "titulo todas dañadas");
        assertEquals("Reinicia el teléfono y vuelve a intentar.", noneWorks.help, "ayuda todas dañadas");
        assertAction(noneWorks.primaryAction, HomeState.Action.CHECK_LENSES, "Intentar de nuevo", true);
        assertEquals(1, noneWorks.lenses.size(), "1 lente trasera dañada");
        assertLens(noneWorks.lenses.get(0), "56", "Principal", HomeState.LensStatus.DAMAGED);
    }

    private static void testNoRearLensesWorkButFrontWorks() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        List<DiscoveredSensor> sensors = Arrays.asList(
                sensor("56", 0, SensorHealth.DAMAGED),
                sensor("2", 0, SensorHealth.DAMAGED),
                sensor("1", 1, SensorHealth.HEALTHY)
        );
        HomeState state = HomeState.from(true, HomeState.ScanPhase.DONE, true, sensors, null, s23);

        assertEquals("Ninguna lente trasera responde", state.title, "titulo sin traseras");
        assertEquals("Puedes usar la frontal mientras tanto.", state.help, "ayuda sin traseras");
        assertAction(state.primaryAction, HomeState.Action.OPEN_FRONT_CAMERA, "Usar la cámara frontal", true);
        assertTrue(state.secondaryActions.isEmpty(), "sin secundarias");
        assertEquals(2, state.lenses.size(), "2 lentes traseras mostradas");
        assertTrue(state.showRecovery, "showRecovery true");
    }

    private static void testWorkingRearButNoneSelected() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        List<DiscoveredSensor> sensors = Arrays.asList(
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.HAL_PRIVATE),
                sensor("1", 1, SensorHealth.HEALTHY)
        );
        HomeState state = HomeState.from(
                true, HomeState.ScanPhase.DONE, true, sensors, Collections.singleton("1"), s23);

        assertEquals("No elegiste lentes traseras", state.title, "titulo ninguna elegida");
        assertEquals("Actívalas en Ajustes, en Lentes.", state.help, "ayuda ninguna elegida");
        assertAction(state.primaryAction, HomeState.Action.OPEN_FRONT_CAMERA, "Usar la cámara frontal", true);
        assertTrue(state.secondaryActions.isEmpty(), "sin secundarias");
        assertEquals(2, state.lenses.size(), "2 traseras en estado OFF");
        assertLens(state.lenses.get(0), "56", "Principal", HomeState.LensStatus.OFF);
        assertLens(state.lenses.get(1), "52", "Zoom", HomeState.LensStatus.OFF);
        assertTrue(state.showRecovery, "showRecovery true");
    }

    private static void testAllWorkSingularAndPluralIncludingSixLenses() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");

        // 1 lente (singular)
        HomeState one = HomeState.from(
                true,
                HomeState.ScanPhase.DONE,
                true,
                Collections.singletonList(sensor("56", 0, SensorHealth.HAL_PRIVATE)),
                null,
                s23
        );
        assertEquals("Tu lente funciona", one.title, "singular todas sirven");
        assertEquals("Elige qué quieres hacer.", one.help, "ayuda todas sirven");
        assertAction(one.primaryAction, HomeState.Action.TAKE_PHOTO, "Tomar foto", true);
        assertEquals(2, one.secondaryActions.size(), "2 secundarias");
        assertAction(one.secondaryActions.get(0), HomeState.Action.RECORD_VIDEO, "Grabar video", true);
        assertAction(one.secondaryActions.get(1), HomeState.Action.READ_QR, "Leer un QR", true);
        assertEquals(1, one.lenses.size(), "1 lente");
        assertTrue(one.showRecovery, "showRecovery true");

        // 3 lentes (plural)
        List<DiscoveredSensor> threeSensors = Arrays.asList(
                sensor("2", 0, SensorHealth.HEALTHY),
                sensor("52", 0, SensorHealth.HAL_PRIVATE),
                sensor("56", 0, SensorHealth.HAL_PRIVATE)
        );
        HomeState three = HomeState.from(true, HomeState.ScanPhase.DONE, true, threeSensors, null, s23);
        assertEquals("Tus 3 lentes funcionan", three.title, "plural 3 lentes");
        assertEquals("Elige qué quieres hacer.", three.help, "ayuda 3 lentes");
        assertLens(three.lenses.get(0), "56", "Principal", HomeState.LensStatus.WORKS);
        assertLens(three.lenses.get(1), "52", "Zoom", HomeState.LensStatus.WORKS);
        assertLens(three.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.WORKS);

        // 6 lentes (plural)
        List<DiscoveredSensor> sixSensors = Arrays.asList(
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.HAL_PRIVATE),
                sensor("2", 0, SensorHealth.HEALTHY),
                sensor("54", 0, SensorHealth.HEALTHY),
                sensor("58", 0, SensorHealth.HEALTHY),
                sensor("60", 0, SensorHealth.HEALTHY)
        );
        HomeState six = HomeState.from(true, HomeState.ScanPhase.DONE, true, sixSensors, null, s23);
        assertEquals("Tus 6 lentes funcionan", six.title, "plural 6 lentes");
        assertEquals("Elige qué quieres hacer.", six.help, "ayuda 6 lentes");
        assertEquals(6, six.lenses.size(), "6 lentes revisadas");
        assertLens(six.lenses.get(0), "56", "Principal", HomeState.LensStatus.WORKS);
        assertLens(six.lenses.get(1), "52", "Zoom", HomeState.LensStatus.WORKS);
        assertLens(six.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.WORKS);
        assertLens(six.lenses.get(3), "54", "Lente 4", HomeState.LensStatus.WORKS);
        assertLens(six.lenses.get(4), "58", "Lente 5", HomeState.LensStatus.WORKS);
        assertLens(six.lenses.get(5), "60", "Lente 6", HomeState.LensStatus.WORKS);
    }

    private static void testSomeWorkSingularPluralDamagedAndUnknown() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");

        // 1 de 3 con 2 dañadas (singular en titulo, plural en dañadas)
        List<DiscoveredSensor> oneOfThree = Arrays.asList(
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.DAMAGED),
                sensor("2", 0, SensorHealth.DAMAGED)
        );
        HomeState state1 = HomeState.from(true, HomeState.ScanPhase.DONE, true, oneOfThree, null, s23);
        assertEquals("1 de 3 lentes funciona", state1.title, "singular 1 de 3");
        assertEquals("Abrimos la cámara sin tocar las dañadas.", state1.help, "plural dañadas");
        assertAction(state1.primaryAction, HomeState.Action.TAKE_PHOTO, "Tomar foto", true);
        assertEquals(2, state1.secondaryActions.size(), "secundarias con principal sana");

        // 1 de 2 sin dañadas (una UNKNOWN -> UNCHECKED)
        List<DiscoveredSensor> oneWithUnknown = Arrays.asList(
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.UNKNOWN)
        );
        HomeState stateUnknown = HomeState.from(true, HomeState.ScanPhase.DONE, true, oneWithUnknown, null, s23);
        assertEquals("1 de 2 lentes funciona", stateUnknown.title, "1 de 2 con desconocida");
        assertEquals("Elige qué quieres hacer.", stateUnknown.help, "sin dañadas usa ayuda generica");
        assertLens(stateUnknown.lenses.get(1), "52", "Zoom", HomeState.LensStatus.UNCHECKED);
    }

    private static void testRealS23PlusCase() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        List<DiscoveredSensor> sensors = Arrays.asList(
                sensor("0", 0, SensorHealth.DAMAGED),
                sensor("2", 0, SensorHealth.DAMAGED),
                sensor("1", 1, SensorHealth.HEALTHY),
                sensor("3", 1, SensorHealth.HEALTHY),
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.HAL_PRIVATE)
        );
        HomeState state = HomeState.from(true, HomeState.ScanPhase.DONE, true, sensors, null, s23);

        assertEquals("2 de 3 lentes funcionan", state.title, "S23+ titulo");
        assertEquals("Abrimos la cámara sin tocar la dañada.", state.help, "S23+ ayuda");
        assertAction(state.primaryAction, HomeState.Action.TAKE_PHOTO, "Tomar foto", true);
        assertEquals(2, state.secondaryActions.size(), "S23+ 2 secundarias");
        assertAction(state.secondaryActions.get(0), HomeState.Action.RECORD_VIDEO, "Grabar video", true);
        assertAction(state.secondaryActions.get(1), HomeState.Action.READ_QR, "Leer un QR", true);
        assertEquals(3, state.lenses.size(), "S23+ 3 lentes (omite Grupo de lentes y frontales)");
        assertLens(state.lenses.get(0), "56", "Principal", HomeState.LensStatus.WORKS);
        assertLens(state.lenses.get(1), "52", "Zoom", HomeState.LensStatus.WORKS);
        assertLens(state.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.DAMAGED);
        assertTrue(state.showRecovery, "S23+ showRecovery true");
    }

    private static void testOneLensOffAndQrOmittedWhenOnlyZoomSelected() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        List<DiscoveredSensor> sensors = Arrays.asList(
                sensor("0", 0, SensorHealth.DAMAGED),
                sensor("2", 0, SensorHealth.DAMAGED),
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("52", 0, SensorHealth.HAL_PRIVATE)
        );

        // Usuario apaga la principal (56) y deja solo Zoom (52): W sigue contando WORKS + OFF = 2
        HomeState onlyZoom = HomeState.from(
                true, HomeState.ScanPhase.DONE, true, sensors, setOf("52"), s23);
        assertEquals("2 de 3 lentes funcionan", onlyZoom.title, "W debe contar WORKS y OFF");
        assertEquals("Abrimos la cámara sin tocar la dañada.", onlyZoom.help, "1 dañada");
        assertLens(onlyZoom.lenses.get(0), "56", "Principal", HomeState.LensStatus.OFF);
        assertLens(onlyZoom.lenses.get(1), "52", "Zoom", HomeState.LensStatus.WORKS);
        assertLens(onlyZoom.lenses.get(2), "2", "Gran angular", HomeState.LensStatus.DAMAGED);
        assertEquals(1, onlyZoom.secondaryActions.size(),
                "Leer un QR debe omitirse cuando solo Zoom esta elegida");
        assertAction(onlyZoom.secondaryActions.get(0), HomeState.Action.RECORD_VIDEO, "Grabar video", true);
    }

    private static void testUnknownModelWithoutSamsungCamera() {
        SamsungModelDatabase.ModelProfile unknown = SamsungModelDatabase.lookup("Pixel 8");
        List<DiscoveredSensor> sensors = Arrays.asList(
                sensor("0", 0, SensorHealth.HEALTHY),
                sensor("2", 0, SensorHealth.DAMAGED),
                sensor("56", 0, SensorHealth.HAL_PRIVATE),
                sensor("1", 1, SensorHealth.HEALTHY)
        );
        HomeState partial = HomeState.from(true, HomeState.ScanPhase.DONE, false, sensors, null, unknown);

        assertEquals("1 de 2 lentes funciona", partial.title, "sin Samsung se omite HAL_PRIVATE");
        assertEquals("Abrimos la cámara sin tocar la dañada.", partial.help, "ayuda con 1 dañada");
        assertAction(partial.primaryAction, HomeState.Action.OPEN_VIEWER, "Abrir la cámara de Rescue Cam", true);
        assertTrue(partial.secondaryActions.isEmpty(), "sin secundarias sin Samsung Camera");
        assertFalse(partial.showRecovery, "showRecovery false sin Samsung Camera");
        assertEquals(2, partial.lenses.size(), "solo lentes publicas 0 y 2");
        assertLens(partial.lenses.get(0), "0", "Principal", HomeState.LensStatus.WORKS);
        assertLens(partial.lenses.get(1), "2", "Gran angular", HomeState.LensStatus.DAMAGED);

        // Todas sirven sin Samsung Camera
        List<DiscoveredSensor> allHealthy = Arrays.asList(
                sensor("0", 0, SensorHealth.HEALTHY),
                sensor("2", 0, SensorHealth.HEALTHY)
        );
        HomeState allOk = HomeState.from(true, HomeState.ScanPhase.DONE, false, allHealthy, null, unknown);
        assertEquals("Tus 2 lentes funcionan", allOk.title, "todas sirven sin Samsung");
        assertAction(allOk.primaryAction, HomeState.Action.OPEN_VIEWER, "Abrir la cámara de Rescue Cam", true);
        assertTrue(allOk.secondaryActions.isEmpty(), "sin secundarias sin Samsung");
    }

    private static void testImmutabilityAndNullTolerance() {
        List<DiscoveredSensor> withNulls = Arrays.asList(
                null,
                sensor("0", 0, SensorHealth.HEALTHY),
                null
        );
        HomeState state = HomeState.from(true, null, false, null, null, null);
        assertEquals("Veamos qué lentes sirven", state.title, "phase null cae en NOT_CHECKED");
        assertEquals(1, state.lenses.size(), "profile null espera Principal");

        HomeState doneWithNulls = HomeState.from(true, HomeState.ScanPhase.DONE, true, withNulls, null, null);
        assertEquals("Tu lente funciona", doneWithNulls.title, "tolera nulos en lista de sensores y profile");

        assertUnmodifiable(doneWithNulls.lenses, "lenses debe ser inmutable");
        assertUnmodifiable(doneWithNulls.secondaryActions, "secondaryActions debe ser inmutable");
    }

    private static void assertUnmodifiable(List<?> list, String message) {
        boolean threw = false;
        try {
            list.clear();
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        assertTrue(threw, message);
    }

    private static void assertAction(HomeState.ActionItem item, HomeState.Action action, String label, boolean enabled) {
        assertTrue(item != null, "ActionItem no debe ser null");
        assertEquals(action, item.action, "Action incorrecta");
        assertEquals(label, item.label, "Label de ActionItem incorrecto");
        assertEquals(enabled, item.enabled, "enabled de ActionItem incorrecto");
    }

    private static void assertLens(HomeState.LensItem item, String id, String name, HomeState.LensStatus status) {
        assertTrue(item != null, "LensItem no debe ser null");
        assertEquals(id, item.sensorId, "sensorId de LensItem incorrecto");
        assertEquals(name, item.name, "name de LensItem incorrecto");
        assertEquals(status, item.status, "status de LensItem incorrecto");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " | Esperado: " + expected + ", Actual: " + actual);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }
}
