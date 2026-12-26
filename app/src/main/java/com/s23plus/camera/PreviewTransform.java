package com.s23plus.camera;

/**
 * Calcula escala y rotación center-crop para evitar deformación en la vista previa de cámara.
 */
public final class PreviewTransform {

    public final float scaleX;
    public final float scaleY;
    public final int rotationDegrees;

    public PreviewTransform(float scaleX, float scaleY, int rotationDegrees) {
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.rotationDegrees = rotationDegrees;
    }

    public static PreviewTransform centerCrop(
            int viewW,
            int viewH,
            int previewW,
            int previewH,
            int displayRotation
    ) {
        if (viewW <= 0 || viewH <= 0 || previewW <= 0 || previewH <= 0) {
            return new PreviewTransform(1f, 1f, 0);
        }

        int rotationDegrees;
        boolean rotated90;
        switch (displayRotation) {
            case 1:
                rotationDegrees = -90;
                rotated90 = true;
                break;
            case 2:
                rotationDegrees = 180;
                rotated90 = false;
                break;
            case 3:
                rotationDegrees = 90;
                rotated90 = true;
                break;
            case 0:
            default:
                rotationDegrees = 0;
                rotated90 = false;
                break;
        }

        double scale = rotated90
                ? Math.max((double) viewH / previewH, (double) viewW / previewW)
                : Math.max((double) viewW / previewH, (double) viewH / previewW);
        float scaleX = (float) ((previewH * scale) / viewW);
        float scaleY = (float) ((previewW * scale) / viewH);
        return new PreviewTransform(scaleX, scaleY, rotationDegrees);
    }
}
