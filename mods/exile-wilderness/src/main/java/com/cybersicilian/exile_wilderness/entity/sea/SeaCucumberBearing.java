package com.cybersicilian.exile_wilderness.entity.sea;

/** Horizontal facing against a current; still water has a shared northward bearing. */
final class SeaCucumberBearing {
    private SeaCucumberBearing() {}

    static double yaw(double flowX, double flowZ) {
        if (flowX * flowX + flowZ * flowZ <= 1.0E-5) return 180.0;
        return Math.IEEEremainder(Math.toDegrees(Math.atan2(flowZ, flowX)) + 90.0, 360.0);
    }
}
