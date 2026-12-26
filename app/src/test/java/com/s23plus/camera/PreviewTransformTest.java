package com.s23plus.camera;

/**
 * Pruebas unitarias para PreviewTransform.
 */
public final class PreviewTransformTest {

    private static final float EPS = 1e-4f;

    public static void main(String[] args) {
        testAllFourRotationsCoverageAndAspect();
        testWideAndTallViewsAndFourByThreePreview();
        testNonPositiveDimensionsReturnIdentity();
        testUnknownRotationFallsBackSafely();
        System.out.println("PASS: Todas las pruebas unitarias de PreviewTransformTest finalizaron con exito (4/4).");
    }

    private static void testAllFourRotationsCoverageAndAspect() {
        int previewW = 1920;
        int previewH = 1080;

        // Rotacion 0 y 2: vista vertical (S23+ 1080x2340)
        verifyTransform(1080, 2340, previewW, previewH, 0, 0);
        verifyTransform(1080, 2340, previewW, previewH, 2, 180);

        // Rotacion 1 y 3: vista horizontal (S23+ 2340x1080)
        verifyTransform(2340, 1080, previewW, previewH, 1, -90);
        verifyTransform(2340, 1080, previewW, previewH, 3, 90);
    }

    private static void testWideAndTallViewsAndFourByThreePreview() {
        int previewW = 1440;
        int previewH = 1080; // 4:3

        // Todas las rotaciones sobre vista cuadrada y rectangular
        verifyTransform(1080, 1080, previewW, previewH, 0, 0);
        verifyTransform(1080, 1080, previewW, previewH, 1, -90);
        verifyTransform(1080, 1080, previewW, previewH, 2, 180);
        verifyTransform(1080, 1080, previewW, previewH, 3, 90);

        // Vista mas ancha que 4:3 en portrait (ej. 1200x1000) y mas alta en landscape (1200x1000)
        verifyTransform(1200, 1000, previewW, previewH, 0, 0);
        verifyTransform(1200, 1000, previewW, previewH, 1, -90);
        verifyTransform(1200, 1000, previewW, previewH, 2, 180);
        verifyTransform(1200, 1000, previewW, previewH, 3, 90);
    }

    private static void testNonPositiveDimensionsReturnIdentity() {
        assertIdentity(PreviewTransform.centerCrop(0, 1080, 1920, 1080, 0), "viewW=0");
        assertIdentity(PreviewTransform.centerCrop(1080, 0, 1920, 1080, 1), "viewH=0");
        assertIdentity(PreviewTransform.centerCrop(1080, 2340, 0, 1080, 2), "previewW=0");
        assertIdentity(PreviewTransform.centerCrop(1080, 2340, 1920, -10, 3), "previewH<0");
        assertIdentity(PreviewTransform.centerCrop(-5, -5, 1920, 1080, 1), "negativos");
    }

    private static void testUnknownRotationFallsBackSafely() {
        PreviewTransform t = PreviewTransform.centerCrop(1080, 2340, 1920, 1080, 99);
        assertEquals(0, t.rotationDegrees, "rotacion desconocida cae en 0 grados");
        assertTrue(Float.isFinite(t.scaleX) && t.scaleX > 0f, "scaleX valido");
        assertTrue(Float.isFinite(t.scaleY) && t.scaleY > 0f, "scaleY valido");
    }

    private static void verifyTransform(
            int viewW, int viewH, int previewW, int previewH, int displayRotation, int expectedDegrees) {
        PreviewTransform t = PreviewTransform.centerCrop(viewW, viewH, previewW, previewH, displayRotation);
        assertEquals(expectedDegrees, t.rotationDegrees, "grados para rotacion " + displayRotation);

        float scaledX = viewW * t.scaleX;
        float scaledY = viewH * t.scaleY;

        boolean swapped = (displayRotation == 1 || displayRotation == 3);
        // Al rotar +/-90 grados, el eje X escalado pasa a ser la altura en pantalla y el eje Y la anchura
        float drawnW = swapped ? scaledY : scaledX;
        float drawnH = swapped ? scaledX : scaledY;

        assertTrue(drawnW >= viewW - EPS,
                "La imagen debe cubrir todo el ancho en rotacion " + displayRotation
                        + " (drawnW=" + drawnW + ", viewW=" + viewW + ")");
        assertTrue(drawnH >= viewH - EPS,
                "La imagen debe cubrir todo el alto en rotacion " + displayRotation
                        + " (drawnH=" + drawnH + ", viewH=" + viewH + ")");

        // Al menos un borde debe ajustar exacto (center-crop sin sobre-escalar)
        boolean touchesW = Math.abs(drawnW - viewW) <= 1e-2f;
        boolean touchesH = Math.abs(drawnH - viewH) <= 1e-2f;
        assertTrue(touchesW || touchesH,
                "Center-crop debe ajustar exacto al menos una dimension en rotacion " + displayRotation);

        // Proporcion resultante coincide con previewW/previewH (en 0 y 2 el preview viene rotado 90 grados)
        float expectedAspect = (float) previewW / (float) previewH;
        float actualAspect = swapped ? (drawnW / drawnH) : (drawnH / drawnW);
        assertTrue(Math.abs(actualAspect - expectedAspect) <= EPS,
                "La proporcion no debe deformarse en rotacion " + displayRotation
                        + " (esperado=" + expectedAspect + ", actual=" + actualAspect + ")");
    }

    private static void assertIdentity(PreviewTransform t, String label) {
        assertTrue(Math.abs(t.scaleX - 1f) <= EPS, label + " scaleX debe ser 1");
        assertTrue(Math.abs(t.scaleY - 1f) <= EPS, label + " scaleY debe ser 1");
        assertEquals(0, t.rotationDegrees, label + " rotationDegrees debe ser 0");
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
