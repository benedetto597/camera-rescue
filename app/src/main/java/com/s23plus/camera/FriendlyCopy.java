package com.s23plus.camera;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Textos claros y sin jerga técnica para acciones, recuperación y asistente de One UI.
 */
public final class FriendlyCopy {

    private FriendlyCopy() {
    }

    public static String actionName(String intentAction) {
        if (CameraConfig.ACTION_LAUNCH_REAR_QR.equals(intentAction)) {
            return "Leer un QR";
        }
        if (CameraConfig.ACTION_LAUNCH_REAR_VIDEO.equals(intentAction)) {
            return "Grabar video";
        }
        if (CameraConfig.ACTION_LAUNCH_FRONT.equals(intentAction)) {
            return "Cámara frontal";
        }
        if (CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER.equals(intentAction)) {
            return "Cámara de Rescue Cam";
        }
        if (CameraConfig.ACTION_QUICK_RECOVERY.equals(intentAction)) {
            return "Destrabar la cámara";
        }
        return "Tomar foto";
    }

    public static String recoveryHelp(int attemptIndex, boolean alert) {
        int stage = Math.max(0, Math.min(attemptIndex, 3));
        String base;
        switch (stage) {
            case 1:
                base = "Siguiente: abrirla de otra forma";
                break;
            case 2:
                base = "Siguiente: solo la lente principal";
                break;
            case 3:
                base = "Siguiente: forzar su cierre";
                break;
            case 0:
            default:
                base = "Si se congela o se cierra sola";
                break;
        }
        return alert ? "Se cerró sola. " + base : base;
    }

    public static String stepTitle(String stepId) {
        if (OneUiAssistantGuide.STEP_OPEN_PRO.equals(stepId)) {
            return "Abre el modo Pro";
        }
        if (OneUiAssistantGuide.STEP_SETTINGS_TO_KEEP.equals(stepId)) {
            return "Guarda ese modo";
        }
        if (OneUiAssistantGuide.STEP_PRO_AUTO_MODE.equals(stepId)) {
            return "Deja todo en automático";
        }
        if (OneUiAssistantGuide.STEP_SIDE_KEY_DOUBLE_PRESS.equals(stepId)) {
            return "Elige el doble toque";
        }
        return "";
    }

    public static String stepHelp(OneUiAssistantGuide.AssistantStep step) {
        if (step == null) {
            return "";
        }
        if (OneUiAssistantGuide.STEP_OPEN_PRO.equals(step.id)) {
            return "Así no se usa la lente dañada.";
        }
        if (OneUiAssistantGuide.STEP_PRO_AUTO_MODE.equals(step.id)) {
            return "ISO, velocidad y blancos en Auto.";
        }
        return stripEmojis(step.menuPathEs);
    }

    public static String stepButton(String stepId) {
        if (OneUiAssistantGuide.STEP_SETTINGS_TO_KEEP.equals(stepId)
                || OneUiAssistantGuide.STEP_SIDE_KEY_DOUBLE_PRESS.equals(stepId)) {
            return "Abrir ajustes";
        }
        return "Abrir";
    }

    public static String cameraError(String technical) {
        if (technical == null || technical.trim().isEmpty()) {
            return "La cámara no respondió. Intenta de nuevo.";
        }
        String norm = normalizeForMatch(technical);
        if (norm.contains("permiso")) {
            return "Falta el permiso de cámara";
        }
        if (norm.contains("guardando fotografia")) {
            return "No se pudo guardar la foto";
        }
        if (norm.contains("no esta listo")) {
            return "La cámara aún no está lista";
        }
        if (norm.contains("grabacion mp4 activa")) {
            return "Detén el video para tomar una foto";
        }
        if (norm.contains("controles")) {
            return "Ese ajuste no se pudo cambiar";
        }
        return "La cámara no respondió. Intenta de nuevo.";
    }

    public static String videoAborted(String technical) {
        return "El video no se guardó. Intenta de nuevo.";
    }

    private static String normalizeForMatch(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                sb.append(c);
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static String stripEmojis(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        boolean lastWasSpace = false;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (isEmojiCodePoint(cp)) {
                continue;
            }
            if (Character.isWhitespace(cp)) {
                if (!lastWasSpace && sb.length() > 0) {
                    sb.append(' ');
                    lastWasSpace = true;
                }
            } else {
                sb.appendCodePoint(cp);
                lastWasSpace = false;
            }
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == ' ') {
            end--;
        }
        return sb.substring(0, end);
    }

    private static boolean isEmojiCodePoint(int cp) {
        return Character.getType(cp) == Character.OTHER_SYMBOL
                || cp == 0xFE0E
                || cp == 0xFE0F
                || cp == 0x200D
                || cp == 0x20E3;
    }
}
