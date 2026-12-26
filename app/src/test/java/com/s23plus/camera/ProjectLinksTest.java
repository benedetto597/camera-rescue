package com.s23plus.camera;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Suite de pruebas unitarias para verificar los enlaces fijos del proyecto,
 * la página estática de apoyo y la mención en la política de privacidad.
 */
public final class ProjectLinksTest {

    private static final String EXPECTED_SUPPORT_URL =
            "https://benedetto597.github.io/camera-rescue/support.html?lang=es";
    private static final String EXPECTED_PAGES_PREFIX =
            "https://benedetto597.github.io/camera-rescue/";
    private static final String EXPECTED_TARGET_ES =
            "https://bscode-gifts.bscodehn.workers.dev/apoyar?app=rescue-cam&amp;lang=es";
    private static final String EXPECTED_TARGET_EN =
            "https://bscode-gifts.bscodehn.workers.dev/apoyar?app=rescue-cam&amp;lang=en";

    public static void main(String[] args) {
        testSupportUrlConstant();
        testSupportHtmlPage();
        testPrivacyPolicyMentionsSupportButton();
        System.out.println("PASS: Todas las pruebas unitarias de ProjectLinksTest finalizaron con exito (3/3).");
    }

    private static void testSupportUrlConstant() {
        assertEquals(EXPECTED_SUPPORT_URL, ProjectLinks.SUPPORT_URL,
                "SUPPORT_URL debe apuntar a la dirección fija en GitHub Pages con lang=es");
        assertTrue(ProjectLinks.SUPPORT_URL.startsWith(EXPECTED_PAGES_PREFIX),
                "SUPPORT_URL debe empezar con " + EXPECTED_PAGES_PREFIX);

        String lower = ProjectLinks.SUPPORT_URL.toLowerCase(Locale.ROOT);
        assertFalse(lower.contains("workers.dev"),
                "SUPPORT_URL no debe apuntar directamente a workers.dev");
        assertFalse(lower.contains("ko-fi"),
                "SUPPORT_URL no debe apuntar a ko-fi");
        assertFalse(lower.contains("paypal"),
                "SUPPORT_URL no debe apuntar a paypal");
    }

    private static void testSupportHtmlPage() {
        Path repoRoot = resolveRepoRoot();
        assertTrue(repoRoot != null,
                "No se pudo localizar la raiz del repositorio con app/src/main/AndroidManifest.xml");

        Path supportHtmlPath = repoRoot.resolve("docs/support.html");
        assertTrue(Files.exists(supportHtmlPath), "Debe existir docs/support.html");

        String html = readUtf8(supportHtmlPath);
        assertTrue(html.contains("noindex"), "docs/support.html debe contener noindex");
        assertTrue(html.contains(EXPECTED_TARGET_ES),
                "docs/support.html debe incluir el destino completo en español");
        assertTrue(html.contains(EXPECTED_TARGET_EN),
                "docs/support.html debe incluir el destino completo en inglés");

        int workersLinks = countMatches(html,
                Pattern.compile("https?://[^\"'\\s<>]*workers\\.dev[^\"'\\s<>]*", Pattern.CASE_INSENSITIVE));
        assertEquals(2, workersLinks,
                "docs/support.html debe contener exactamente dos enlaces a workers.dev");

        String lower = html.toLowerCase(Locale.ROOT);
        assertFalse(lower.contains("ko-fi"), "docs/support.html no debe contener ko-fi");
        assertFalse(lower.contains("paypal"), "docs/support.html no debe contener paypal");
        assertFalse(Pattern.compile("\\d{6,}").matcher(html).find(),
                "docs/support.html no debe contener secuencias de 6 o más dígitos");
    }

    private static void testPrivacyPolicyMentionsSupportButton() {
        Path repoRoot = resolveRepoRoot();
        assertTrue(repoRoot != null,
                "No se pudo localizar la raiz del repositorio con app/src/main/AndroidManifest.xml");

        Path privacyPolicyPath = repoRoot.resolve("docs/privacy-policy.html");
        assertTrue(Files.exists(privacyPolicyPath), "Debe existir docs/privacy-policy.html");

        String privacyPolicy = readUtf8(privacyPolicyPath);
        assertTrue(privacyPolicy.contains("Apoyar el proyecto"),
                "docs/privacy-policy.html debe mencionar «Apoyar el proyecto»");
        assertTrue(privacyPolicy.contains("Support the project"),
                "docs/privacy-policy.html debe mencionar «Support the project»");
    }

    private static int countMatches(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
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
