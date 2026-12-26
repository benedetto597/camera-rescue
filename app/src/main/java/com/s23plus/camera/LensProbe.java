package com.s23plus.camera;

/**
 * Resultado de probar una lente. Abrirla no basta: una lente dañada puede abrir y no entregar nunca una imagen.
 *
 * El hilo de la revisión espera en {@link #await} y los avisos de la cámara llegan por otro hilo.
 */
final class LensProbe {

    private boolean opened;
    private boolean finished;
    private SensorHealth health = SensorHealth.UNKNOWN;
    private String detail = "";

    /**
     * La cámara abrió. Devuelve {@code false} si la prueba ya había terminado: quien llama debe cerrarla.
     */
    synchronized boolean markOpened() {
        if (finished) {
            return false;
        }
        opened = true;
        notifyAll();
        return true;
    }

    synchronized void markFrame() {
        finish(SensorHealth.HEALTHY, "Entregó una imagen");
    }

    synchronized void markFailed(String reason) {
        finish(SensorHealth.DAMAGED, reason);
    }

    /** Falta el permiso o no hay forma de probarla: no se puede decir nada de la lente. */
    synchronized void markUnknown(String reason) {
        finish(SensorHealth.UNKNOWN, reason);
    }

    /**
     * Espera a que abra y después a que entregue una imagen; si se agota cualquiera de los dos márgenes, está dañada.
     */
    synchronized void await(long openTimeoutMs, long frameTimeoutMs) {
        try {
            long deadline = nowMs() + openTimeoutMs;
            while (!opened && !finished && nowMs() < deadline) {
                wait(Math.max(1L, deadline - nowMs()));
            }
            if (!opened) {
                finish(SensorHealth.DAMAGED, "No respondió al abrirla");
                return;
            }
            deadline = nowMs() + frameTimeoutMs;
            while (!finished && nowMs() < deadline) {
                wait(Math.max(1L, deadline - nowMs()));
            }
            finish(SensorHealth.DAMAGED, "Abrió, pero no entregó ninguna imagen");
        } catch (InterruptedException e) {
            finish(SensorHealth.UNKNOWN, "Revisión interrumpida");
            Thread.currentThread().interrupt();
        }
    }

    synchronized SensorHealth health() {
        return health;
    }

    synchronized String detail() {
        return detail;
    }

    private void finish(SensorHealth result, String reason) {
        if (finished) {
            return;
        }
        finished = true;
        health = result;
        detail = reason != null ? reason : "";
        notifyAll();
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }
}
