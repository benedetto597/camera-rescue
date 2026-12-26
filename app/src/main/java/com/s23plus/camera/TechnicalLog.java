package com.s23plus.camera;

import android.os.Build;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * Conserva los últimos 5 avisos técnicos con hora, evita errores duplicados y formatea el modelo.
 */
final class TechnicalLog {

    private static final int MAX_NOTICES = 5;
    private static final long ERROR_DEDUP_WINDOW_MS = 2000L;

    private final ArrayDeque<String> recentNotices = new ArrayDeque<>(MAX_NOTICES);
    private String lastErrorMessage = null;
    private long lastErrorShownAtMs = 0L;

    void record(String technical) {
        if (technical == null || technical.trim().isEmpty()) {
            return;
        }
        String timestamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        while (recentNotices.size() >= MAX_NOTICES) {
            recentNotices.removeFirst();
        }
        recentNotices.addLast("[" + timestamp + "] " + technical.trim());
    }

    boolean shouldShowError(String userMessage) {
        if (userMessage == null || userMessage.trim().isEmpty()) {
            return false;
        }
        long now = SystemClock.elapsedRealtime();
        if (userMessage.equals(lastErrorMessage) && (now - lastErrorShownAtMs) < ERROR_DEDUP_WINDOW_MS) {
            return false;
        }
        lastErrorMessage = userMessage;
        lastErrorShownAtMs = now;
        return true;
    }

    String buildInfo(
            SamsungModelDatabase.ModelProfile profile,
            ShootingModeMap.OneUiGeneration oneUiGeneration
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Modelo: ").append(safeDeviceModel()).append('\n');
        sb.append("Perfil: ").append(profile.marketingName)
                .append(" (").append(profile.modelPrefix).append(")\n");
        sb.append("One UI: ").append(oneUiGeneration.displayName).append('\n');
        sb.append("Versión: ").append(CameraConfig.APP_VERSION)
                .append(" (").append(CameraConfig.APP_VERSION_CODE).append(')');
        if (!recentNotices.isEmpty()) {
            sb.append("\n\nÚltimos avisos:");
            for (String notice : recentNotices) {
                sb.append('\n').append(notice);
            }
        }
        return sb.toString();
    }

    static String displayPhoneName(SamsungModelDatabase.ModelProfile profile) {
        boolean isSamsung = Build.MANUFACTURER != null
                && "samsung".equalsIgnoreCase(Build.MANUFACTURER.trim());
        if (isSamsung
                && profile != null
                && profile.isVerifiedProfile
                && profile.marketingName != null
                && !profile.marketingName.trim().isEmpty()
                && !"Samsung Galaxy (Generico)".equals(profile.marketingName)) {
            return profile.marketingName;
        }
        return (Build.MODEL != null) ? Build.MODEL.trim() : "";
    }

    static String safeDeviceModel() {
        return (Build.MODEL != null && !Build.MODEL.trim().isEmpty())
                ? Build.MODEL.trim()
                : "Desconocido";
    }
}
