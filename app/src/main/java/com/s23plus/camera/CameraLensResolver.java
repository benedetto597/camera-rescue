package com.s23plus.camera;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Resuelve lentes seguras y existentes para el visor Camera2 sin abrir nunca lentes dañadas.
 */
final class CameraLensResolver {

    private final CameraManager cameraManager;

    CameraLensResolver(CameraManager cameraManager) {
        this.cameraManager = cameraManager;
    }

    List<String> getCandidateCameraIds(List<DiscoveredSensor> scanned, Set<String> selectedIds) {
        List<String> existingList = getExistingCameraIds();
        if (existingList.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> existingSet = new LinkedHashSet<>(existingList);

        if (scanned != null && !scanned.isEmpty()) {
            List<DiscoveredSensor> selectable =
                    DynamicUiBuilder.getSelectablePublicViewerSensors(scanned, selectedIds);
            List<String> result = new ArrayList<>();
            for (DiscoveredSensor sensor : selectable) {
                if (sensor != null && existingSet.contains(sensor.id)) {
                    result.add(sensor.id);
                }
            }
            return result;
        }

        List<String> frontIds = new ArrayList<>();
        for (String id : existingList) {
            if (isDeviceFrontCamera(id)) {
                frontIds.add(id);
            }
        }
        if (!frontIds.isEmpty()) {
            return frontIds;
        }
        return Collections.singletonList(existingList.get(0));
    }

    String resolveCameraId(String wanted, List<DiscoveredSensor> scanned, Set<String> selectedIds) {
        String trimmedWanted = (wanted != null && !wanted.trim().isEmpty()) ? wanted.trim() : null;
        List<String> candidates = getCandidateCameraIds(scanned, selectedIds);
        if (candidates.isEmpty()) {
            return null;
        }
        if (trimmedWanted != null && candidates.contains(trimmedWanted)) {
            return trimmedWanted;
        }
        if (scanned != null && !scanned.isEmpty()) {
            for (String candidate : candidates) {
                if (isFrontCandidate(candidate, scanned)) {
                    return candidate;
                }
            }
            return candidates.get(0);
        }
        if (candidates.contains(CameraConfig.FRONT_CAMERA_WIDE_ID)) {
            return CameraConfig.FRONT_CAMERA_WIDE_ID;
        }
        return candidates.get(0);
    }

    String resolveFirstUsableFrontId(List<DiscoveredSensor> scanned, Set<String> selectedIds) {
        for (String id : getCandidateCameraIds(scanned, selectedIds)) {
            if (isFrontCandidate(id, scanned)) {
                return id;
            }
        }
        return null;
    }

    boolean isFrontCandidate(String cameraId, List<DiscoveredSensor> scanned) {
        if (cameraId == null) {
            return false;
        }
        if (scanned != null) {
            for (DiscoveredSensor sensor : scanned) {
                if (cameraId.equals(sensor.id)) {
                    return sensor.facing == 1;
                }
            }
        }
        return isDeviceFrontCamera(cameraId);
    }

    String pillNameFor(
            String cameraId,
            List<DiscoveredSensor> scanned,
            SamsungModelDatabase.ModelProfile profile
    ) {
        if (cameraId == null || cameraId.trim().isEmpty()) {
            return "";
        }
        if (scanned != null && !scanned.isEmpty()) {
            for (DiscoveredSensor sensor : scanned) {
                if (cameraId.equals(sensor.id)) {
                    return LensNames.nameFor(sensor, profile, scanned);
                }
            }
        }
        return isDeviceFrontCamera(cameraId) ? "Frontal" : "Trasera";
    }

    private List<String> getExistingCameraIds() {
        if (cameraManager == null) {
            return Collections.emptyList();
        }
        try {
            String[] ids = cameraManager.getCameraIdList();
            if (ids == null || ids.length == 0) {
                return Collections.emptyList();
            }
            List<String> list = new ArrayList<>(ids.length);
            for (String id : ids) {
                if (id != null && !id.trim().isEmpty()) {
                    list.add(id);
                }
            }
            return list;
        } catch (CameraAccessException | RuntimeException e) {
            return Collections.emptyList();
        }
    }

    private boolean isDeviceFrontCamera(String cameraId) {
        if (cameraManager == null || cameraId == null) {
            return false;
        }
        try {
            CameraCharacteristics chars = cameraManager.getCameraCharacteristics(cameraId);
            Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
            return facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT;
        } catch (CameraAccessException | RuntimeException e) {
            return false;
        }
    }
}
