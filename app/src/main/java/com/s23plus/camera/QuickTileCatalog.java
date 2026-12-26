package com.s23plus.camera;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Construye opciones del panel rápido, publica atajos dinámicos y corrige acciones obsoletas.
 */
final class QuickTileCatalog {

    private QuickTileCatalog() {
    }

    static List<SettingsScreen.TileOption> buildOptions(
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> scanned,
            Set<String> selectedIds,
            boolean samsungCameraInstalled
    ) {
        List<RescueActionSpec> specs = DynamicUiBuilder.buildShortcutSpecs(profile, scanned, selectedIds);
        Set<String> seenActions = new LinkedHashSet<>();
        List<SettingsScreen.TileOption> options = new ArrayList<>();

        for (RescueActionSpec spec : specs) {
            if (!samsungCameraInstalled && spec.isRearAction()) {
                continue;
            }
            if (seenActions.add(spec.intentAction)) {
                options.add(new SettingsScreen.TileOption(
                        spec.intentAction,
                        FriendlyCopy.actionName(spec.intentAction)
                ));
            }
        }
        if (seenActions.add(CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER)) {
            options.add(new SettingsScreen.TileOption(
                    CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER,
                    FriendlyCopy.actionName(CameraConfig.ACTION_OPEN_INTEGRATED_VIEWER)
            ));
        }
        if (samsungCameraInstalled && seenActions.add(CameraConfig.ACTION_QUICK_RECOVERY)) {
            options.add(new SettingsScreen.TileOption(
                    CameraConfig.ACTION_QUICK_RECOVERY,
                    FriendlyCopy.actionName(CameraConfig.ACTION_QUICK_RECOVERY)
            ));
        }
        return options;
    }

    static void syncShortcutsAndTile(
            Context context,
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> scanned,
            Set<String> selectedIds,
            boolean samsungCameraInstalled
    ) {
        List<RescueActionSpec> rawSpecs = DynamicUiBuilder.buildShortcutSpecs(profile, scanned, selectedIds);
        List<RescueActionSpec> activeSpecs = new ArrayList<>();
        for (RescueActionSpec spec : rawSpecs) {
            if (samsungCameraInstalled || !spec.isRearAction()) {
                activeSpecs.add(spec);
            }
        }
        RescueShortcutManager.updateDynamicShortcuts(context, activeSpecs);

        List<SettingsScreen.TileOption> tileOptions =
                buildOptions(profile, scanned, selectedIds, samsungCameraInstalled);
        if (tileOptions.isEmpty()) {
            return;
        }
        String savedTileAction = RescuePreferences.loadQuickTileAction(context);
        for (SettingsScreen.TileOption option : tileOptions) {
            if (option.action.equals(savedTileAction)) {
                return;
            }
        }
        SettingsScreen.TileOption fallback = tileOptions.get(0);
        RescuePreferences.saveQuickTileAction(
                context,
                fallback.action,
                FriendlyCopy.actionName(fallback.action)
        );
    }

    static boolean pinFirstShortcut(
            Context context,
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> scanned,
            Set<String> selectedIds,
            boolean samsungCameraInstalled
    ) {
        List<RescueActionSpec> specs = DynamicUiBuilder.buildShortcutSpecs(profile, scanned, selectedIds);
        for (RescueActionSpec spec : specs) {
            if (samsungCameraInstalled || !spec.isRearAction()) {
                return RescueShortcutManager.requestPinShortcut(context, spec);
            }
        }
        return false;
    }
}
