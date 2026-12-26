package com.s23plus.camera;

/**
 * Pruebas unitarias para LensProbe: una lente solo funciona si llega a entregar una imagen.
 */
public final class LensProbeTest {

    private static final long SHORT_MS = 40L;
    private static final long LONG_MS = 2000L;

    public static void main(String[] args) {
        testOpeningIsNotEnough();
        testFrameMeansHealthy();
        testConfigureFailureMeansDamaged();
        testNoResponseMeansDamaged();
        testBusyCameraIsNotDamaged();
        testFirstOutcomeWins();
        testLateOpenIsRejected();
        testFrameFromAnotherThread();
        System.out.println("PASS: Todas las pruebas unitarias de LensProbeTest finalizaron con exito (8/8).");
    }

    /** Caso real del S23+: la gran angular dañada abre, pero nunca entrega imagen. */
    private static void testOpeningIsNotEnough() {
        LensProbe probe = new LensProbe();
        assertTrue(probe.markOpened(), "Una lente que abre a tiempo debe seguir a la prueba de imagen");
        probe.await(LONG_MS, SHORT_MS);
        assertEquals(SensorHealth.DAMAGED, probe.health(), "Abrir sin entregar imagen no es funcionar");
    }

    private static void testFrameMeansHealthy() {
        LensProbe probe = new LensProbe();
        probe.markOpened();
        probe.markFrame();
        probe.await(LONG_MS, LONG_MS);
        assertEquals(SensorHealth.HEALTHY, probe.health(), "Con una imagen la lente funciona");
    }

    private static void testConfigureFailureMeansDamaged() {
        LensProbe probe = new LensProbe();
        probe.markOpened();
        probe.markFailed("No aceptó la sesión");
        probe.await(LONG_MS, LONG_MS);
        assertEquals(SensorHealth.DAMAGED, probe.health(), "Si no acepta la sesión está dañada");
        assertEquals("No aceptó la sesión", probe.detail(), "Debe conservar el motivo");
    }

    private static void testNoResponseMeansDamaged() {
        LensProbe probe = new LensProbe();
        probe.await(SHORT_MS, LONG_MS);
        assertEquals(SensorHealth.DAMAGED, probe.health(), "Sin respuesta al abrir está dañada");
    }

    /** Otra app usando la cámara no dice nada de la lente. */
    private static void testBusyCameraIsNotDamaged() {
        LensProbe probe = new LensProbe();
        probe.markUnknown("Otra app está usando la cámara");
        probe.await(LONG_MS, LONG_MS);
        assertEquals(SensorHealth.UNKNOWN, probe.health(), "Una lente ocupada queda sin revisar, no dañada");
    }

    private static void testFirstOutcomeWins() {
        LensProbe failed = new LensProbe();
        failed.markOpened();
        failed.markFailed("Fallo");
        failed.markFrame();
        failed.await(LONG_MS, LONG_MS);
        assertEquals(SensorHealth.DAMAGED, failed.health(), "Una imagen tardía no tapa un fallo");

        LensProbe healthy = new LensProbe();
        healthy.markOpened();
        healthy.markFrame();
        healthy.markFailed("Desconexión al cerrar");
        healthy.await(LONG_MS, LONG_MS);
        assertEquals(SensorHealth.HEALTHY, healthy.health(), "Un aviso al cerrar no tapa una imagen recibida");
    }

    private static void testLateOpenIsRejected() {
        LensProbe probe = new LensProbe();
        probe.await(SHORT_MS, SHORT_MS);
        assertTrue(!probe.markOpened(), "Si ya se dio por terminada, quien abra tarde debe cerrar la cámara");
    }

    private static void testFrameFromAnotherThread() {
        LensProbe probe = new LensProbe();
        Thread camera = new Thread(() -> {
            probe.markOpened();
            sleep(SHORT_MS);
            probe.markFrame();
        });
        camera.start();
        long start = System.nanoTime();
        probe.await(LONG_MS, LONG_MS);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertEquals(SensorHealth.HEALTHY, probe.health(), "La imagen llega por el hilo de la cámara");
        assertTrue(elapsedMs < LONG_MS, "No debe agotar la espera si la imagen ya llegó: " + elapsedMs + " ms");
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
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
