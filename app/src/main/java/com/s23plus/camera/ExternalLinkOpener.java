package com.s23plus.camera;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.TypedValue;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Abre direcciones externas https:// en el navegador del dispositivo sin consultar paquetes
 * instalados y ofrece un diálogo de respaldo con copia al portapapeles si no hay navegador.
 */
public final class ExternalLinkOpener {

    private static final String HTTPS_PREFIX = "https://";

    private ExternalLinkOpener() {
        // Clase de utilidad no instanciable
    }

    /**
     * Abre una dirección {@code https://} en el navegador. Si no existe navegador disponible o
     * el lanzamiento es denegado, muestra un diálogo con la dirección seleccionable y la opción
     * de copiarla.
     *
     * @throws IllegalArgumentException si {@code url} es nula o no es una dirección {@code https://} válida.
     */
    public static void open(Activity activity, String url) {
        if (url == null || !url.startsWith(HTTPS_PREFIX) || url.length() <= HTTPS_PREFIX.length()) {
            throw new IllegalArgumentException("Solo se aceptan direcciones https://");
        }
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        Uri uri = Uri.parse(url);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getHost().trim().isEmpty()) {
            throw new IllegalArgumentException("Solo se aceptan direcciones https://");
        }

        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        intent.addCategory(Intent.CATEGORY_BROWSABLE);

        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            showFallbackDialog(activity, url);
        }
    }

    private static void showFallbackDialog(Activity activity, String url) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        TextView urlView = new TextView(builder.getContext());
        urlView.setText(url);
        urlView.setTextIsSelectable(true);
        urlView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);

        int horizontalPadding = dpToPx(builder.getContext(), 24);
        int topPadding = dpToPx(builder.getContext(), 16);
        int bottomPadding = dpToPx(builder.getContext(), 8);
        urlView.setPadding(horizontalPadding, topPadding, horizontalPadding, bottomPadding);

        builder.setTitle("No encontramos un navegador")
                .setView(urlView)
                .setPositiveButton("Copiar", (dialog, which) -> copyToClipboard(activity, url))
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private static void copyToClipboard(Activity activity, String url) {
        ClipboardManager clipboard =
                (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Rescue Cam", url));
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            Toast.makeText(activity, "Dirección copiada", Toast.LENGTH_SHORT).show();
        }
    }

    private static int dpToPx(Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                context.getResources().getDisplayMetrics()
        ));
    }
}
