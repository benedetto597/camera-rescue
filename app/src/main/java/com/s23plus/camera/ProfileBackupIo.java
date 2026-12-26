package com.s23plus.camera;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Lectura y escritura SAF de copias de diagnóstico (.json) con límite de tamaño.
 */
final class ProfileBackupIo {

    private ProfileBackupIo() {
    }

    static void launchExport(Activity activity, int requestCode) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(
                Intent.EXTRA_TITLE,
                DiagnosticProfileCodec.buildSuggestedFileName(Build.MODEL, System.currentTimeMillis())
        );
        activity.startActivityForResult(intent, requestCode);
    }

    static void launchImport(Activity activity, int requestCode) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain"});
        activity.startActivityForResult(intent, requestCode);
    }

    static void writeProfile(
            Context context,
            Uri uri,
            DiagnosticProfileCodec.DiagnosticProfile profile
    ) throws IOException {
        String json = DiagnosticProfileCodec.encode(profile);
        try (OutputStream os = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException("Flujo de escritura SAF nulo");
            }
            os.write(json.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
    }

    static DiagnosticProfileCodec.DiagnosticProfile readProfile(Context context, Uri uri) throws IOException {
        String json = readUtf8Bounded(context, uri, DiagnosticProfileCodec.MAX_JSON_BYTES);
        return DiagnosticProfileCodec.decode(json);
    }

    private static String readUtf8Bounded(Context context, Uri uri, int maxBytes) throws IOException {
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                throw new IOException("No se pudo abrir el archivo seleccionado");
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int totalBytes = 0;
            int read;
            while ((read = is.read(buffer)) != -1) {
                totalBytes += read;
                if (totalBytes > maxBytes) {
                    throw new IOException("Archivo excede el límite permitido");
                }
                baos.write(buffer, 0, read);
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
