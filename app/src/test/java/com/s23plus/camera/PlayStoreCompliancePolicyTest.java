package com.s23plus.camera;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pruebas unitarias TDD para PlayStoreCompliancePolicy (cumplimiento Play Store v2.1.0).
 */
public final class PlayStoreCompliancePolicyTest {

    public static void main(String[] args) {
        testPolicyConstantsAndImmutableSets();
        testValidBaselineSnapshotPasses();
        testNullSnapshotFailsSafely();
        testAppTitleValidation();
        testApplicationIdValidation();
        testSdkAndBackupAndAccessibilityValidation();
        testForbiddenAndUnknownPermissionsValidation();
        testPrivacyUrlAndDisclaimerValidation();
        testLegacyMediaPathsRejected();
        testOfflineDataSafetySummaryInvariants();
        testWorkspaceArtifactsMeetPlayStorePolicy();
        testMinSdkConsistencyAcrossBuildFiles();
        testVersionConsistencyAcrossBuildFiles();
        System.out.println("PASS: Todas las pruebas unitarias de PlayStoreCompliancePolicyTest finalizaron con exito (13/13).");
    }

    private static PlayStoreCompliancePolicy.ManifestSnapshot validBaselineSnapshot() {
        return new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID,
                CameraConfig.APP_TITLE,
                PlayStoreCompliancePolicy.MIN_SUPPORTED_SDK,
                CameraConfig.TARGET_PLAY_SDK,
                CameraConfig.APP_VERSION_CODE,
                CameraConfig.APP_VERSION,
                false,
                false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL,
                CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH,
                CameraConfig.VIDEO_RELATIVE_PATH
        );
    }

    private static void testPolicyConstantsAndImmutableSets() {
        assertEquals(30, PlayStoreCompliancePolicy.MAX_PLAY_TITLE_LENGTH, "MAX_PLAY_TITLE_LENGTH debe ser 30");
        assertEquals(36, PlayStoreCompliancePolicy.MIN_REQUIRED_PLAY_TARGET_SDK, "MIN_REQUIRED_PLAY_TARGET_SDK debe ser 36");
        assertEquals(29, PlayStoreCompliancePolicy.MIN_SUPPORTED_SDK, "MIN_SUPPORTED_SDK debe ser 29");

        assertTrue(PlayStoreCompliancePolicy.FORBIDDEN_PERMISSIONS.contains("android.permission.INTERNET"),
                "FORBIDDEN_PERMISSIONS debe incluir INTERNET");
        assertTrue(PlayStoreCompliancePolicy.FORBIDDEN_PERMISSIONS.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"),
                "FORBIDDEN_PERMISSIONS debe incluir BIND_ACCESSIBILITY_SERVICE");
        assertTrue(PlayStoreCompliancePolicy.FORBIDDEN_PERMISSIONS.contains("android.permission.MANAGE_EXTERNAL_STORAGE"),
                "FORBIDDEN_PERMISSIONS debe incluir MANAGE_EXTERNAL_STORAGE");
        assertTrue(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS.contains("android.permission.CAMERA"),
                "ALLOWED_PERMISSIONS debe incluir CAMERA");
        assertTrue(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS.contains("android.permission.RECORD_AUDIO"),
                "ALLOWED_PERMISSIONS debe incluir RECORD_AUDIO");
        assertTrue(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS.contains("android.permission.BIND_QUICK_SETTINGS_TILE"),
                "ALLOWED_PERMISSIONS debe incluir BIND_QUICK_SETTINGS_TILE");

        assertUnmodifiableSet(PlayStoreCompliancePolicy.FORBIDDEN_PERMISSIONS, "FORBIDDEN_PERMISSIONS debe ser inmutable");
        assertUnmodifiableSet(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS, "ALLOWED_PERMISSIONS debe ser inmutable");
    }

    private static void testValidBaselineSnapshotPasses() {
        PlayStoreCompliancePolicy.ComplianceReport report =
                PlayStoreCompliancePolicy.audit(validBaselineSnapshot());
        assertTrue(report.compliant, "Baseline " + CameraConfig.APP_VERSION + " debe cumplir sin violaciones: " + report.violations);
        assertEquals(0, report.violations.size(), "Baseline no debe tener violaciones");
        assertUnmodifiableList(report.violations, "violations debe ser inmodificable");
    }

    private static void testNullSnapshotFailsSafely() {
        PlayStoreCompliancePolicy.ComplianceReport report = PlayStoreCompliancePolicy.audit(null);
        assertFalse(report.compliant, "Snapshot null no debe ser compliant");
        assertTrue(!report.violations.isEmpty(), "Snapshot null debe reportar al menos una violacion");
    }

    private static void testAppTitleValidation() {
        assertTrue(PlayStoreCompliancePolicy.validateAppTitle(CameraConfig.APP_TITLE).isEmpty(),
                "APP_TITLE oficial debe ser valido");
        assertFalse(PlayStoreCompliancePolicy.validateAppTitle(null).isEmpty(),
                "Titulo null debe rechazarse");
        assertFalse(PlayStoreCompliancePolicy.validateAppTitle("   ").isEmpty(),
                "Titulo en blanco debe rechazarse");
        assertFalse(PlayStoreCompliancePolicy.validateAppTitle("1234567890123456789012345678901").isEmpty(),
                "Titulo > 30 caracteres debe rechazarse");

        List<String> trademarkTitles = Arrays.asList(
                "Samsung Camera",
                "Galaxy Fix",
                "Android Cam",
                "Google Cam",
                "Official Rescue"
        );
        for (String badTitle : trademarkTitles) {
            assertFalse(PlayStoreCompliancePolicy.validateAppTitle(badTitle).isEmpty(),
                    "Titulo con marca registrada debe rechazarse: " + badTitle);
        }
    }

    private static void testApplicationIdValidation() {
        assertTrue(PlayStoreCompliancePolicy.validateApplicationId(CameraConfig.PLAY_APPLICATION_ID).isEmpty(),
                "PLAY_APPLICATION_ID oficial debe ser valido");

        List<String> invalidIds = Arrays.asList(
                null,
                "",
                "io.github.Benedetto597.rescuecam",
                "io.rescuecam",
                "com.s23plus.camera",
                "com.samsung.cam",
                "com.galaxy.rescue",
                "com.android.rescuecam",
                "com.google.rescuecam"
        );
        for (String badId : invalidIds) {
            assertFalse(PlayStoreCompliancePolicy.validateApplicationId(badId).isEmpty(),
                    "applicationId invalido debe rechazarse: " + badId);
        }
    }

    private static void testSdkAndBackupAndAccessibilityValidation() {
        PlayStoreCompliancePolicy.ManifestSnapshot lowTargetSdk = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                29, 35, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(lowTargetSdk).compliant, "targetSdk < 36 debe fallar");

        PlayStoreCompliancePolicy.ManifestSnapshot lowMinSdk = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                28, 36, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(lowMinSdk).compliant, "minSdk = 28 (< 29) debe fallar");

        PlayStoreCompliancePolicy.ManifestSnapshot minSupportedSdk = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                29, 36, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        PlayStoreCompliancePolicy.ComplianceReport minSdkReport = PlayStoreCompliancePolicy.audit(minSupportedSdk);
        assertTrue(minSdkReport.compliant, "minSdk = 29 debe ser conforme: " + minSdkReport.violations);

        PlayStoreCompliancePolicy.ManifestSnapshot invertedSdk = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                37, 36, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(invertedSdk).compliant, "minSdk > targetSdk debe fallar");

        PlayStoreCompliancePolicy.ManifestSnapshot backupEnabled = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                29, 36, 7, "2.1.0", true, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(backupEnabled).compliant, "allowBackup = true debe fallar");

        PlayStoreCompliancePolicy.ManifestSnapshot accessibilityEnabled = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                29, 36, 7, "2.1.0", false, true,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(accessibilityEnabled).compliant,
                "hasAccessibilityService = true debe fallar");
    }

    private static void testForbiddenAndUnknownPermissionsValidation() {
        for (String forbidden : PlayStoreCompliancePolicy.FORBIDDEN_PERMISSIONS) {
            Set<String> perms = new LinkedHashSet<>(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS);
            perms.add(forbidden);
            PlayStoreCompliancePolicy.ManifestSnapshot snapshot = new PlayStoreCompliancePolicy.ManifestSnapshot(
                    CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                    30, 36, 7, "2.1.0", false, false,
                    perms,
                    CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                    CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
            );
            PlayStoreCompliancePolicy.ComplianceReport report = PlayStoreCompliancePolicy.audit(snapshot);
            assertFalse(report.compliant, "Permiso prohibido debe fallar auditoria: " + forbidden);
        }

        Set<String> unknownPerms = new LinkedHashSet<>(PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS);
        unknownPerms.add("android.permission.READ_CONTACTS");
        PlayStoreCompliancePolicy.ManifestSnapshot unknownSnapshot = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                30, 36, 7, "2.1.0", false, false,
                unknownPerms,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(unknownSnapshot).compliant,
                "Permiso desconocido fuera de ALLOWED_PERMISSIONS debe fallar");
    }

    private static void testPrivacyUrlAndDisclaimerValidation() {
        assertTrue(PlayStoreCompliancePolicy.validatePrivacyPolicyUrl(CameraConfig.PRIVACY_POLICY_URL).isEmpty(),
                "PRIVACY_POLICY_URL oficial debe ser valida");
        assertFalse(PlayStoreCompliancePolicy.validatePrivacyPolicyUrl(null).isEmpty(),
                "URL null debe fallar");
        assertFalse(PlayStoreCompliancePolicy.validatePrivacyPolicyUrl("http://benedetto597.github.io/camera-rescue/privacy-policy.html").isEmpty(),
                "URL HTTP no segura debe fallar");
        assertFalse(PlayStoreCompliancePolicy.validatePrivacyPolicyUrl("https://").isEmpty(),
                "URL sin host debe fallar");

        assertTrue(PlayStoreCompliancePolicy.validateDisclaimer(CameraConfig.TRADEMARK_DISCLAIMER).isEmpty(),
                "TRADEMARK_DISCLAIMER oficial debe ser valido");
        assertFalse(PlayStoreCompliancePolicy.validateDisclaimer(null).isEmpty(),
                "Disclaimer null debe fallar");
        assertFalse(PlayStoreCompliancePolicy.validateDisclaimer("").isEmpty(),
                "Disclaimer vacio debe fallar");
        assertFalse(PlayStoreCompliancePolicy.validateDisclaimer("App de cámara independiente.").isEmpty(),
                "Disclaimer incompleto sin Samsung ni compatibilidad debe fallar");
    }

    private static void testLegacyMediaPathsRejected() {
        PlayStoreCompliancePolicy.ManifestSnapshot legacyImagePath = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                30, 36, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                "Pictures/S23Camera", CameraConfig.VIDEO_RELATIVE_PATH
        );
        assertFalse(PlayStoreCompliancePolicy.audit(legacyImagePath).compliant,
                "Ruta legada Pictures/S23Camera debe rechazarse");

        PlayStoreCompliancePolicy.ManifestSnapshot legacyVideoPath = new PlayStoreCompliancePolicy.ManifestSnapshot(
                CameraConfig.PLAY_APPLICATION_ID, CameraConfig.APP_TITLE,
                30, 36, 7, "2.1.0", false, false,
                PlayStoreCompliancePolicy.ALLOWED_PERMISSIONS,
                CameraConfig.PRIVACY_POLICY_URL, CameraConfig.TRADEMARK_DISCLAIMER,
                CameraConfig.MEDIA_RELATIVE_PATH, "Movies/S23Camera"
        );
        assertFalse(PlayStoreCompliancePolicy.audit(legacyVideoPath).compliant,
                "Ruta legada Movies/S23Camera debe rechazarse");
    }

    private static void testOfflineDataSafetySummaryInvariants() {
        PlayStoreCompliancePolicy.DataSafetySummary summary =
                PlayStoreCompliancePolicy.buildOfflineDataSafetySummary();
        assertFalse(summary.collectsUserData, "collectsUserData debe ser false");
        assertFalse(summary.sharesDataWithThirdParties, "sharesDataWithThirdParties debe ser false");
        assertFalse(summary.usesInternetPermission, "usesInternetPermission debe ser false");
        assertFalse(summary.usesAccessibilityApi, "usesAccessibilityApi debe ser false");
        assertTrue(summary.localMediaPaths.contains("Pictures/RescueCam")
                        && summary.localMediaPaths.contains("Movies/RescueCam"),
                "localMediaPaths debe incluir Pictures/RescueCam y Movies/RescueCam");
        assertTrue(summary.permissionsSummary.contains("CAMERA")
                        && summary.permissionsSummary.contains("RECORD_AUDIO")
                        && summary.permissionsSummary.contains("BIND_QUICK_SETTINGS_TILE"),
                "permissionsSummary debe listar los 3 permisos permitidos");
        assertEquals(CameraConfig.PRIVACY_POLICY_URL, summary.privacyPolicyUrl,
                "privacyPolicyUrl debe coincidir con CameraConfig");
        assertEquals(CameraConfig.TRADEMARK_DISCLAIMER, summary.trademarkDisclaimer,
                "trademarkDisclaimer debe coincidir con CameraConfig");
    }

    private static void testWorkspaceArtifactsMeetPlayStorePolicy() {
        Path repoRoot = resolveRepoRoot();
        assertTrue(repoRoot != null, "No se pudo localizar la raiz del repositorio con app/src/main/AndroidManifest.xml");

        Path manifestPath = repoRoot.resolve("app/src/main/AndroidManifest.xml");
        Path gradlePath = repoRoot.resolve("app/build.gradle.kts");
        Path privacyPolicyPath = repoRoot.resolve("docs/privacy-policy.html");

        assertTrue(Files.exists(manifestPath), "Debe existir app/src/main/AndroidManifest.xml");
        assertTrue(Files.exists(gradlePath), "Debe existir app/build.gradle.kts");
        assertTrue(Files.exists(privacyPolicyPath), "Debe existir docs/privacy-policy.html");

        String manifest = readUtf8(manifestPath);
        assertFalse(manifest.contains("BIND_ACCESSIBILITY_SERVICE"),
                "AndroidManifest.xml no debe declarar BIND_ACCESSIBILITY_SERVICE");
        assertFalse(manifest.contains("RearCaptureService"),
                "AndroidManifest.xml no debe referenciar RearCaptureService");
        assertFalse(manifest.contains("android.permission.INTERNET"),
                "AndroidManifest.xml no debe declarar android.permission.INTERNET");
        assertFalse(manifest.contains("READ_EXTERNAL_STORAGE"),
                "AndroidManifest.xml no debe declarar READ_EXTERNAL_STORAGE");
        assertFalse(manifest.contains("WRITE_EXTERNAL_STORAGE"),
                "AndroidManifest.xml no debe declarar WRITE_EXTERNAL_STORAGE");
        assertFalse(manifest.contains("MANAGE_EXTERNAL_STORAGE"),
                "AndroidManifest.xml no debe declarar MANAGE_EXTERNAL_STORAGE");
        assertFalse(manifest.contains("screenOrientation=\"portrait\""),
                "AndroidManifest.xml no debe bloquear screenOrientation=\"portrait\"");
        assertFalse(manifest.contains("Samsung Camera Rescue"),
                "AndroidManifest.xml no debe contener la marca heredada Samsung Camera Rescue");

        assertTrue(manifest.contains("android:allowBackup=\"false\""),
                "AndroidManifest.xml debe declarar android:allowBackup=\"false\"");
        assertTrue(manifest.contains("Rescue Cam: Sensor Recovery"),
                "AndroidManifest.xml debe declarar la etiqueta Rescue Cam: Sensor Recovery");
        assertTrue(manifest.contains("android.permission.CAMERA"),
                "AndroidManifest.xml debe declarar android.permission.CAMERA");
        assertTrue(manifest.contains("com.s23plus.camera.MainActivity"),
                "AndroidManifest.xml debe declarar com.s23plus.camera.MainActivity");

        String gradle = readUtf8(gradlePath);
        assertTrue(gradle.contains("applicationId = \"io.github.benedetto597.rescuecam\""),
                "app/build.gradle.kts debe configurar applicationId = \"io.github.benedetto597.rescuecam\"");
        assertTrue(gradle.contains("compileSdk = 36"),
                "app/build.gradle.kts debe configurar compileSdk = 36");
        assertTrue(gradle.contains("targetSdk = 36"),
                "app/build.gradle.kts debe configurar targetSdk = 36");
        assertTrue(gradle.contains("versionCode = " + CameraConfig.APP_VERSION_CODE),
                "app/build.gradle.kts debe configurar versionCode = " + CameraConfig.APP_VERSION_CODE);
        assertTrue(gradle.contains("versionName = \"" + CameraConfig.APP_VERSION + "\""),
                "app/build.gradle.kts debe configurar versionName = \"" + CameraConfig.APP_VERSION + "\"");
        assertTrue(gradle.contains("isMinifyEnabled = true"),
                "app/build.gradle.kts debe habilitar isMinifyEnabled = true");
        assertTrue(gradle.contains("isShrinkResources = true"),
                "app/build.gradle.kts debe habilitar isShrinkResources = true");
        assertFalse(gradle.contains("signingConfigs.getByName(\"debug\")"),
                "app/build.gradle.kts no debe usar signingConfigs.getByName(\"debug\") en release");

        String privacyPolicy = readUtf8(privacyPolicyPath);
        assertTrue(!privacyPolicy.trim().isEmpty(), "docs/privacy-policy.html no debe estar vacio");
        assertTrue(privacyPolicy.contains("io.github.benedetto597.rescuecam"),
                "docs/privacy-policy.html debe incluir io.github.benedetto597.rescuecam");
        assertTrue(privacyPolicy.contains("Rescue Cam: Sensor Recovery"),
                "docs/privacy-policy.html debe incluir Rescue Cam: Sensor Recovery");
        assertTrue(privacyPolicy.contains("Samsung Electronics Co., Ltd."),
                "docs/privacy-policy.html debe incluir Samsung Electronics Co., Ltd.");
        assertTrue(privacyPolicy.contains("100% offline"),
                "docs/privacy-policy.html debe declarar 100% offline");
        assertTrue(privacyPolicy.contains("No data collected"),
                "docs/privacy-policy.html debe declarar No data collected");
    }

    private static void testMinSdkConsistencyAcrossBuildFiles() {
        Path repoRoot = resolveRepoRoot();
        assertTrue(repoRoot != null, "No se pudo localizar la raiz del repositorio para validar minSdk");

        Path gradlePath = repoRoot.resolve("app/build.gradle.kts");
        Path buildLocalPath = repoRoot.resolve("scripts/build-local.ps1");
        Path releaseWorkflowPath = repoRoot.resolve(".github/workflows/release-apk.yml");

        assertTrue(Files.exists(gradlePath), "Debe existir app/build.gradle.kts");
        assertTrue(Files.exists(buildLocalPath), "Debe existir scripts/build-local.ps1");
        assertTrue(Files.exists(releaseWorkflowPath), "Debe existir .github/workflows/release-apk.yml");

        int expectedMinSdk = PlayStoreCompliancePolicy.MIN_SUPPORTED_SDK;

        String gradle = readUtf8(gradlePath);
        int gradleMinSdk = extractSingleInt(gradle, "\\bminSdk\\s*=\\s*(\\d+)", "minSdk en app/build.gradle.kts");
        assertEquals(expectedMinSdk, gradleMinSdk,
                "minSdk en app/build.gradle.kts debe coincidir con PlayStoreCompliancePolicy.MIN_SUPPORTED_SDK");

        String buildLocal = readUtf8(buildLocalPath);
        int localAaptMinSdk = extractSingleInt(buildLocal, "--min-sdk-version\\s+(\\d+)", "--min-sdk-version en scripts/build-local.ps1");
        int localD8MinApi = extractSingleInt(buildLocal, "--min-api\\s+(\\d+)", "--min-api en scripts/build-local.ps1");
        assertEquals(expectedMinSdk, localAaptMinSdk,
                "--min-sdk-version en scripts/build-local.ps1 debe coincidir con MIN_SUPPORTED_SDK");
        assertEquals(expectedMinSdk, localD8MinApi,
                "--min-api en scripts/build-local.ps1 debe coincidir con MIN_SUPPORTED_SDK");

        String releaseWorkflow = readUtf8(releaseWorkflowPath);
        int ciAaptMinSdk = extractSingleInt(releaseWorkflow, "--min-sdk-version\\s+(\\d+)", "--min-sdk-version en .github/workflows/release-apk.yml");
        int ciD8MinApi = extractSingleInt(releaseWorkflow, "--min-api\\s+(\\d+)", "--min-api en .github/workflows/release-apk.yml");
        assertEquals(expectedMinSdk, ciAaptMinSdk,
                "--min-sdk-version en .github/workflows/release-apk.yml debe coincidir con MIN_SUPPORTED_SDK");
        assertEquals(expectedMinSdk, ciD8MinApi,
                "--min-api en .github/workflows/release-apk.yml debe coincidir con MIN_SUPPORTED_SDK");
    }

    private static void testVersionConsistencyAcrossBuildFiles() {
        Path repoRoot = resolveRepoRoot();
        assertTrue(repoRoot != null, "No se pudo localizar la raiz del repositorio para validar version");

        Path gradlePath = repoRoot.resolve("app/build.gradle.kts");
        Path buildLocalPath = repoRoot.resolve("scripts/build-local.ps1");
        Path releaseWorkflowPath = repoRoot.resolve(".github/workflows/release-apk.yml");

        assertTrue(Files.exists(gradlePath), "Debe existir app/build.gradle.kts");
        assertTrue(Files.exists(buildLocalPath), "Debe existir scripts/build-local.ps1");
        assertTrue(Files.exists(releaseWorkflowPath), "Debe existir .github/workflows/release-apk.yml");

        int expectedVersionCode = CameraConfig.APP_VERSION_CODE;
        String expectedVersionName = CameraConfig.APP_VERSION;

        String gradle = readUtf8(gradlePath);
        int gradleVersionCode = extractSingleInt(gradle, "\\bversionCode\\s*=\\s*(\\d+)",
                "versionCode en app/build.gradle.kts");
        String gradleVersionName = extractSingleString(gradle, "\\bversionName\\s*=\\s*\"([^\"]+)\"",
                "versionName en app/build.gradle.kts");
        assertEquals(expectedVersionCode, gradleVersionCode,
                "versionCode en app/build.gradle.kts debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, gradleVersionName,
                "versionName en app/build.gradle.kts debe coincidir con CameraConfig.APP_VERSION");

        String buildLocal = readUtf8(buildLocalPath);
        int localAaptVersionCode = extractSingleInt(buildLocal, "--version-code\\s+(\\d+)",
                "--version-code en scripts/build-local.ps1");
        String localAaptVersionName = extractSingleString(buildLocal, "--version-name\\s+\"([^\"]+)\"",
                "--version-name en scripts/build-local.ps1");
        String localApkVersion = extractSingleString(buildLocal, "camera-rescue-v([0-9]+\\.[0-9]+\\.[0-9]+)\\.apk",
                "nombre del APK en scripts/build-local.ps1");
        int localBadgingVersionCode = extractSingleInt(buildLocal, "versionCode='(\\d+)'",
                "token badging versionCode en scripts/build-local.ps1");
        String localBadgingVersionName = extractSingleString(buildLocal, "versionName='([^']+)'",
                "token badging versionName en scripts/build-local.ps1");
        int localLogVersionCode = extractSingleInt(buildLocal, "versionCode=(\\d+)",
                "mensaje versionCode en scripts/build-local.ps1");
        String localLogVersionName = extractSingleString(buildLocal, "versionName=([0-9]+\\.[0-9]+\\.[0-9]+)",
                "mensaje versionName en scripts/build-local.ps1");
        assertEquals(expectedVersionCode, localAaptVersionCode,
                "--version-code en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, localAaptVersionName,
                "--version-name en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION");
        assertEquals(expectedVersionName, localApkVersion,
                "nombre del APK en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION");
        assertEquals(expectedVersionCode, localBadgingVersionCode,
                "token versionCode en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, localBadgingVersionName,
                "token versionName en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION");
        assertEquals(expectedVersionCode, localLogVersionCode,
                "mensaje versionCode en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, localLogVersionName,
                "mensaje versionName en scripts/build-local.ps1 debe coincidir con CameraConfig.APP_VERSION");

        String releaseWorkflow = readUtf8(releaseWorkflowPath);
        int ciAaptVersionCode = extractSingleInt(releaseWorkflow, "--version-code\\s+(\\d+)",
                "--version-code en .github/workflows/release-apk.yml");
        String ciAaptVersionName = extractSingleString(releaseWorkflow, "--version-name\\s+\"([^\"]+)\"",
                "--version-name en .github/workflows/release-apk.yml");
        int ciBadgingVersionCode = extractSingleInt(releaseWorkflow, "versionCode='(\\d+)'",
                "badging versionCode en .github/workflows/release-apk.yml");
        String ciBadgingVersionName = extractSingleString(releaseWorkflow, "versionName='([^']+)'",
                "badging versionName en .github/workflows/release-apk.yml");
        assertEquals(expectedVersionCode, ciAaptVersionCode,
                "--version-code en .github/workflows/release-apk.yml debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, ciAaptVersionName,
                "--version-name en .github/workflows/release-apk.yml debe coincidir con CameraConfig.APP_VERSION");
        assertEquals(expectedVersionCode, ciBadgingVersionCode,
                "badging versionCode en .github/workflows/release-apk.yml debe coincidir con CameraConfig.APP_VERSION_CODE");
        assertEquals(expectedVersionName, ciBadgingVersionName,
                "badging versionName en .github/workflows/release-apk.yml debe coincidir con CameraConfig.APP_VERSION");
    }

    private static int extractSingleInt(String content, String regex, String label) {
        Matcher matcher = Pattern.compile(regex).matcher(content);
        assertTrue(matcher.find(), "No se encontro " + label);
        int value = Integer.parseInt(matcher.group(1));
        assertFalse(matcher.find(), "Se encontraron multiples coincidencias para " + label);
        return value;
    }

    private static String extractSingleString(String content, String regex, String label) {
        Matcher matcher = Pattern.compile(regex).matcher(content);
        assertTrue(matcher.find(), "No se encontro " + label);
        String value = matcher.group(1);
        assertFalse(matcher.find(), "Se encontraron multiples coincidencias para " + label);
        return value;
    }

    private static Path resolveRepoRoot() {
        Path current = Paths.get("").toAbsolutePath().normalize();
        for (int i = 0; i < 5 && current != null; i++) {
            if (Files.exists(current.resolve("app/src/main/AndroidManifest.xml"))) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    private static String readUtf8(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("No se pudo leer archivo requerido: " + path, e);
        }
    }

    private static void assertUnmodifiableSet(Set<String> set, String message) {
        boolean threw = false;
        try {
            set.clear();
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        assertTrue(threw, message);
    }

    private static void assertUnmodifiableList(List<String> list, String message) {
        boolean threw = false;
        try {
            list.add("x");
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        assertTrue(threw, message);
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
