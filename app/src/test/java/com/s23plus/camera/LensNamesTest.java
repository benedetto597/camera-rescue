package com.s23plus.camera;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pruebas unitarias para LensNames.
 */
public final class LensNamesTest {

    public static void main(String[] args) {
        testRearKnownIdsWithStandaloneMainPresent();
        testRearZeroWithoutStandaloneMainAndOnS9Profile();
        testRearUnknownPositions();
        testFrontSingleAndMultiple();
        testPhoneWithoutSamsungCamera();
        testNullTolerance();
        System.out.println("PASS: Todas las pruebas unitarias de LensNamesTest finalizaron con exito (6/6).");
    }

    private static DiscoveredSensor sensor(String id, int facing, SensorHealth health) {
        return new DiscoveredSensor(id, "Sensor " + id, facing, 4000, 3000, 4.0f, 1.8f, health, "");
    }

    private static void testRearKnownIdsWithStandaloneMainPresent() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        DiscoveredSensor s0 = sensor("0", 0, SensorHealth.DAMAGED);
        DiscoveredSensor s2 = sensor("2", 0, SensorHealth.DAMAGED);
        DiscoveredSensor s1 = sensor("1", 1, SensorHealth.HEALTHY);
        DiscoveredSensor s3 = sensor("3", 1, SensorHealth.HEALTHY);
        DiscoveredSensor s56 = sensor("56", 0, SensorHealth.HAL_PRIVATE);
        DiscoveredSensor s52 = sensor("52", 0, SensorHealth.HAL_PRIVATE);
        List<DiscoveredSensor> all = Arrays.asList(s0, s2, s1, s3, s56, s52);

        assertEquals("Principal", LensNames.nameFor(s56, s23, all), "rearMainStandaloneId debe ser Principal");
        assertEquals("Zoom", LensNames.nameFor(s52, s23, all), "rearTeleStandaloneId debe ser Zoom");
        assertEquals("Gran angular", LensNames.nameFor(s2, s23, all), "ID 2 debe ser Gran angular");
        assertEquals("Grupo de lentes", LensNames.nameFor(s0, s23, all),
                "ID 0 debe ser Grupo de lentes cuando la principal independiente esta en all");
    }

    private static void testPhoneWithoutSamsungCamera() {
        SamsungModelDatabase.ModelProfile generic = SamsungModelDatabase.lookup("Pixel 9");
        List<DiscoveredSensor> scanned = Arrays.asList(
                sensor("0", 0, SensorHealth.HEALTHY),
                sensor("1", 1, SensorHealth.HEALTHY),
                sensor(generic.rearMainStandaloneId, 0, SensorHealth.HAL_PRIVATE));
        List<DiscoveredSensor> usable = HomeState.filterUsableSensors(scanned, false);

        assertEquals("2", String.valueOf(usable.size()), "Sin camara de Samsung se omiten las lentes que solo ella abre");
        assertEquals("Principal", LensNames.nameFor(usable.get(0), generic, usable), "La trasera publica es la Principal");
        assertEquals("3", String.valueOf(HomeState.filterUsableSensors(scanned, true).size()), "Con ella se conservan todas");
    }

    private static void testRearZeroWithoutStandaloneMainAndOnS9Profile() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        DiscoveredSensor s0 = sensor("0", 0, SensorHealth.HEALTHY);
        DiscoveredSensor s2 = sensor("2", 0, SensorHealth.HEALTHY);
        List<DiscoveredSensor> withoutStandalone = Arrays.asList(s0, s2);

        assertEquals("Principal", LensNames.nameFor(s0, s23, withoutStandalone),
                "ID 0 debe ser Principal si la principal independiente no esta en all");

        // En Galaxy S9, rearMainStandaloneId es "0": debe ser Principal incluso estando en all
        SamsungModelDatabase.ModelProfile s9 = SamsungModelDatabase.lookup("SM-G960U");
        assertEquals("Principal", LensNames.nameFor(s0, s9, Collections.singletonList(s0)),
                "Cuando rearMainStandaloneId es 0, ID 0 debe seguir siendo Principal");
    }

    private static void testRearUnknownPositions() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        DiscoveredSensor front = sensor("1", 1, SensorHealth.HEALTHY);
        DiscoveredSensor r0 = sensor("0", 0, SensorHealth.DAMAGED);
        DiscoveredSensor r2 = sensor("2", 0, SensorHealth.DAMAGED);
        DiscoveredSensor r56 = sensor("56", 0, SensorHealth.HAL_PRIVATE);
        DiscoveredSensor r52 = sensor("52", 0, SensorHealth.HAL_PRIVATE);
        DiscoveredSensor r54 = sensor("54", 0, SensorHealth.HEALTHY);
        DiscoveredSensor r60 = sensor("60", 0, SensorHealth.HEALTHY);
        List<DiscoveredSensor> all = Arrays.asList(front, r0, r2, r56, r52, r54, r60);

        // Posiciones entre traseras (1-based): r0=1, r2=2, r56=3, r52=4, r54=5, r60=6
        assertEquals("Lente 5", LensNames.nameFor(r54, s23, all),
                "Otra trasera debe usar su posicion entre las traseras (ignorando frontales)");
        assertEquals("Lente 6", LensNames.nameFor(r60, s23, all),
                "Sexta trasera debe ser Lente 6");
    }

    private static void testFrontSingleAndMultiple() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        DiscoveredSensor f1 = sensor("1", 1, SensorHealth.HEALTHY);
        DiscoveredSensor f3 = sensor("3", 1, SensorHealth.HEALTHY);
        DiscoveredSensor f4 = sensor("4", 1, SensorHealth.HEALTHY);
        DiscoveredSensor rear = sensor("56", 0, SensorHealth.HAL_PRIVATE);

        // Una sola frontal: siempre "Frontal", aunque su ID sea frontWideId
        assertEquals("Frontal", LensNames.nameFor(f1, s23, Arrays.asList(rear, f1)),
                "Con una sola frontal debe devolverse Frontal");

        // Varias frontales: frontWideId -> Frontal amplia, siguiente -> Frontal, repetida -> Frontal 2
        List<DiscoveredSensor> multi = Arrays.asList(rear, f1, f3, f4);
        assertEquals("Frontal amplia", LensNames.nameFor(f1, s23, multi),
                "Con varias frontales, frontWideId debe ser Frontal amplia");
        assertEquals("Frontal", LensNames.nameFor(f3, s23, multi),
                "Primera frontal no amplia debe ser Frontal");
        assertEquals("Frontal 2", LensNames.nameFor(f4, s23, multi),
                "Segunda frontal no amplia debe ser Frontal 2");

        // Varias frontales sin coincidencia con frontWideId
        List<DiscoveredSensor> noWide = Arrays.asList(f3, f4);
        assertEquals("Frontal", LensNames.nameFor(f3, s23, noWide),
                "Primera frontal sin wide debe ser Frontal");
        assertEquals("Frontal 2", LensNames.nameFor(f4, s23, noWide),
                "Segunda frontal sin wide debe ser Frontal 2");
    }

    private static void testNullTolerance() {
        DiscoveredSensor r0 = sensor("0", 0, SensorHealth.HEALTHY);
        DiscoveredSensor r2 = sensor("2", 0, SensorHealth.HEALTHY);
        DiscoveredSensor r9 = sensor("9", 0, SensorHealth.HEALTHY);
        DiscoveredSensor f1 = sensor("1", 1, SensorHealth.HEALTHY);
        DiscoveredSensor nullId = sensor(null, 0, SensorHealth.HEALTHY);

        assertEquals("Principal", LensNames.nameFor(r0, null, null), "profile y all nulos con ID 0");
        assertEquals("Gran angular", LensNames.nameFor(r2, null, null), "profile y all nulos con ID 2");
        assertEquals("Lente 1", LensNames.nameFor(r9, null, null), "otra trasera con all nulo debe ser Lente 1");
        assertEquals("Frontal", LensNames.nameFor(f1, null, null), "frontal con profile y all nulos");
        assertEquals("Lente 2", LensNames.nameFor(nullId, null, Arrays.asList(null, r0, nullId)),
                "sensor con id nulo y lista con nulos no debe fallar");
        assertTrue(LensNames.nameFor(null, null, null) != null, "sensor nulo no debe devolver null");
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
}
