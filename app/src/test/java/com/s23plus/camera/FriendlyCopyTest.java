package com.s23plus.camera;

import java.util.List;

/**
 * Pruebas unitarias para FriendlyCopy.
 */
public final class FriendlyCopyTest {

    public static void main(String[] args) {
        testActionNames();
        testRecoveryHelp();
        testStepTitles();
        testStepHelpAndEmojiRemoval();
        testStepButtons();
        testCameraErrorAndVideoAborted();
        System.out.println("PASS: Todas las pruebas unitarias de FriendlyCopyTest finalizaron con exito (6/6).");
    }

    private static void testActionNames() {
        assertEquals("Tomar foto", FriendlyCopy.actionName(CameraConfig.ACTION_LAUNCH_REAR_PRO), "REAR_PRO");
        assertEquals("Leer un QR", FriendlyCopy.actionName(CameraConfig.ACTION_LAUNCH_REAR_QR), "REAR_QR");
        assertEquals("Grabar video", FriendlyCopy.actionName(CameraConfig.ACTION_LAUNCH_REAR_VIDEO), "REAR_VIDEO");
        assertEquals("Cámara frontal", FriendlyCopy.actionName(CameraConfig.ACTION_LAUNCH_FRONT), "FRONT");
        assertEquals("Cámara de Rescue Cam", FriendlyCopy.actionName(CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER), "VIEWER");
        assertEquals("Destrabar la cámara", FriendlyCopy.actionName(CameraConfig.ACTION_QUICK_RECOVERY), "RECOVERY");
        assertEquals("Tomar foto", FriendlyCopy.actionName("com.unknown.ACTION"), "desconocida cae en Tomar foto");
        assertEquals("Tomar foto", FriendlyCopy.actionName(null), "null cae en Tomar foto");
    }

    private static void testRecoveryHelp() {
        assertEquals("Si se congela o se cierra sola", FriendlyCopy.recoveryHelp(0, false), "etapa 0");
        assertEquals("Siguiente: abrirla de otra forma", FriendlyCopy.recoveryHelp(1, false), "etapa 1");
        assertEquals("Siguiente: solo la lente principal", FriendlyCopy.recoveryHelp(2, false), "etapa 2");
        assertEquals("Siguiente: forzar su cierre", FriendlyCopy.recoveryHelp(3, false), "etapa 3");

        assertEquals("Se cerró sola. Si se congela o se cierra sola", FriendlyCopy.recoveryHelp(0, true), "alerta etapa 0");
        assertEquals("Se cerró sola. Siguiente: abrirla de otra forma", FriendlyCopy.recoveryHelp(1, true), "alerta etapa 1");
        assertEquals("Se cerró sola. Siguiente: solo la lente principal", FriendlyCopy.recoveryHelp(2, true), "alerta etapa 2");
        assertEquals("Se cerró sola. Siguiente: forzar su cierre", FriendlyCopy.recoveryHelp(3, true), "alerta etapa 3");

        // Fuera de rango se acota a 0..3
        assertEquals("Si se congela o se cierra sola", FriendlyCopy.recoveryHelp(-2, false), "negativo acota a 0");
        assertEquals("Siguiente: forzar su cierre", FriendlyCopy.recoveryHelp(9, false), "mayor que 3 acota a 3");
    }

    private static void testStepTitles() {
        assertEquals("Abre el modo Pro", FriendlyCopy.stepTitle(OneUiAssistantGuide.STEP_OPEN_PRO), "paso 1");
        assertEquals("Guarda ese modo", FriendlyCopy.stepTitle(OneUiAssistantGuide.STEP_SETTINGS_TO_KEEP), "paso 2");
        assertEquals("Deja todo en automático", FriendlyCopy.stepTitle(OneUiAssistantGuide.STEP_PRO_AUTO_MODE), "paso 3");
        assertEquals("Elige el doble toque", FriendlyCopy.stepTitle(OneUiAssistantGuide.STEP_SIDE_KEY_DOUBLE_PRESS), "paso 4");
        assertEquals("", FriendlyCopy.stepTitle("desconocido"), "desconocido");
        assertEquals("", FriendlyCopy.stepTitle(null), "null");
    }

    private static void testStepHelpAndEmojiRemoval() {
        SamsungModelDatabase.ModelProfile s23 = SamsungModelDatabase.lookup("SM-S916U1");
        List<OneUiAssistantGuide.AssistantStep> steps = OneUiAssistantGuide.buildSteps(
                s23, ShootingModeMap.OneUiGeneration.ONE_UI_6);

        assertEquals("Así no se usa la lente dañada.", FriendlyCopy.stepHelp(steps.get(0)), "ayuda paso 1");
        assertEquals(
                "Cámara → Ajustes → Ajustes para conservar → Modo de cámara (ON)",
                FriendlyCopy.stepHelp(steps.get(1)),
                "ayuda paso 2 debe limpiar emoji y espacios dobles"
        );
        assertEquals("ISO, velocidad y blancos en Auto.", FriendlyCopy.stepHelp(steps.get(2)), "ayuda paso 3");
        assertEquals(steps.get(3).menuPathEs, FriendlyCopy.stepHelp(steps.get(3)), "ayuda paso 4 usa menuPathEs");
        assertEquals("", FriendlyCopy.stepHelp(null), "paso null devuelve vacio");
    }

    private static void testStepButtons() {
        assertEquals("Abrir", FriendlyCopy.stepButton(OneUiAssistantGuide.STEP_OPEN_PRO), "boton paso 1");
        assertEquals("Abrir ajustes", FriendlyCopy.stepButton(OneUiAssistantGuide.STEP_SETTINGS_TO_KEEP), "boton paso 2");
        assertEquals("Abrir", FriendlyCopy.stepButton(OneUiAssistantGuide.STEP_PRO_AUTO_MODE), "boton paso 3");
        assertEquals("Abrir ajustes", FriendlyCopy.stepButton(OneUiAssistantGuide.STEP_SIDE_KEY_DOUBLE_PRESS), "boton paso 4");
        assertEquals("Abrir", FriendlyCopy.stepButton(null), "boton null");
    }

    private static void testCameraErrorAndVideoAborted() {
        assertEquals("Falta el permiso de cámara",
                FriendlyCopy.cameraError("Falta PERMISO de camara"), "permiso sin distincion de mayusculas");
        assertEquals("No se pudo guardar la foto",
                FriendlyCopy.cameraError("Error guardando fotografía JPEG: disco lleno"), "guardando fotografia con tilde");
        assertEquals("La cámara aún no está lista",
                FriendlyCopy.cameraError("El visor Camera2 aún NO ESTÁ LISTO."), "no esta listo con tildes y mayusculas");
        assertEquals("Detén el video para tomar una foto",
                FriendlyCopy.cameraError("No se puede capturar mientras hay una grabación MP4 activa."), "grabacion MP4 activa con tilde");
        assertEquals("Ese ajuste no se pudo cambiar",
                FriendlyCopy.cameraError("No se pudo actualizar CONTROLES Camera2"), "controles");
        assertEquals("La cámara no respondió. Intenta de nuevo.",
                FriendlyCopy.cameraError("Error al abrir camara ID 2 (codigo 4)"), "resto generico");
        assertEquals("La cámara no respondió. Intenta de nuevo.",
                FriendlyCopy.cameraError(null), "nulo");
        assertEquals("La cámara no respondió. Intenta de nuevo.",
                FriendlyCopy.cameraError("   "), "blanco");

        assertEquals("El video no se guardó. Intenta de nuevo.",
                FriendlyCopy.videoAborted("Video demasiado corto"), "videoAborted con motivo");
        assertEquals("El video no se guardó. Intenta de nuevo.",
                FriendlyCopy.videoAborted(null), "videoAborted nulo");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " | Esperado: " + expected + ", Actual: " + actual);
        }
    }
}
