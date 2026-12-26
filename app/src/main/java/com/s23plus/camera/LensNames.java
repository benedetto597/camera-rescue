package com.s23plus.camera;

import java.util.List;

/**
 * Traduce cada sensor descubierto a un nombre sencillo y comprensible para la persona usuaria.
 */
public final class LensNames {

    public static final String GROUP_NAME = "Grupo de lentes";

    private LensNames() {
    }

    public static String nameFor(
            DiscoveredSensor sensor,
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> all
    ) {
        if (sensor == null) {
            return "Lente";
        }
        if (sensor.facing == 1) {
            return frontNameFor(sensor, profile, all);
        }
        return rearNameFor(sensor, profile, all);
    }

    private static String rearNameFor(
            DiscoveredSensor sensor,
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> all
    ) {
        String id = sensor.id;
        String rearMainId = profile != null ? profile.rearMainStandaloneId : null;
        String rearTeleId = profile != null ? profile.rearTeleStandaloneId : null;

        if (isNonBlank(rearMainId) && rearMainId.equals(id)) {
            return "Principal";
        }
        if (isNonBlank(rearTeleId) && rearTeleId.equals(id)) {
            return "Zoom";
        }
        if ("2".equals(id)) {
            return "Gran angular";
        }
        if ("0".equals(id)) {
            if (isNonBlank(rearMainId) && containsSensorId(all, rearMainId)) {
                return GROUP_NAME;
            }
            return "Principal";
        }
        return "Lente " + rearPosition(sensor, all);
    }

    private static String frontNameFor(
            DiscoveredSensor sensor,
            SamsungModelDatabase.ModelProfile profile,
            List<DiscoveredSensor> all
    ) {
        int frontCount = countFrontSensors(all);
        if (frontCount <= 1) {
            return "Frontal";
        }

        String frontWideId = profile != null ? profile.frontWideId : null;
        if (isNonBlank(frontWideId) && frontWideId.equals(sensor.id)) {
            return "Frontal amplia";
        }

        int plainIndex = 0;
        for (DiscoveredSensor item : all) {
            if (item == null || item.facing != 1) {
                continue;
            }
            if (isNonBlank(frontWideId) && frontWideId.equals(item.id)) {
                continue;
            }
            plainIndex++;
            if (sameSensor(item, sensor)) {
                return plainIndex == 1 ? "Frontal" : "Frontal " + plainIndex;
            }
        }
        return "Frontal";
    }

    private static int countFrontSensors(List<DiscoveredSensor> all) {
        if (all == null) {
            return 0;
        }
        int count = 0;
        for (DiscoveredSensor item : all) {
            if (item != null && item.facing == 1) {
                count++;
            }
        }
        return count;
    }

    private static int rearPosition(DiscoveredSensor sensor, List<DiscoveredSensor> all) {
        if (all == null) {
            return 1;
        }
        int position = 0;
        for (DiscoveredSensor item : all) {
            if (item == null || item.facing == 1) {
                continue;
            }
            position++;
            if (sameSensor(item, sensor)) {
                return position;
            }
        }
        return position + 1;
    }

    private static boolean containsSensorId(List<DiscoveredSensor> all, String targetId) {
        if (all == null || targetId == null) {
            return false;
        }
        for (DiscoveredSensor item : all) {
            if (item != null && targetId.equals(item.id)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameSensor(DiscoveredSensor a, DiscoveredSensor b) {
        if (a == b) {
            return true;
        }
        return a.id != null && a.id.equals(b.id) && a.facing == b.facing;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
