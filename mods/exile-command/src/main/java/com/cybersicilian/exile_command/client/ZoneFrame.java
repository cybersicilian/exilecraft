package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.BirdsEye;
import java.util.List;

/** North-up framing in the area left of the open sheet. Only explicit map actions change the view. */
record ZoneFrame(double x, double z, double lift, float yaw, float pitch) {
    static final int TOP = TownGrid.TOP, BOTTOM = TableWindow.STRIP + 4, RESTORE = 108;
    static boolean compact(int screenWidth) { return TownGrid.fit(screenWidth).left(screenWidth) < 196; }

    static ZoneFrame fit(List<ZoneShape> plots, int w, int h, double projection) {
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE, top = left, bottom = right;
        for (var plot : plots) for (var s : plot.sides()) {
            left = Math.min(left, s.x());
            right = Math.max(right, s.x());
            top = Math.min(top, s.z());
            bottom = Math.max(bottom, s.z());
        }
        if (right <= left || bottom <= top) return null;
        int mapW = compact(w) ? w : TownGrid.fit(w).left(w);
        int mapTop = TOP + (compact(w) ? TownGrid.ROW : 0);
        double mapH = Math.max(1, h - mapTop - BOTTOM);
        double pixels = Math.max(1, h * projection * 0.5);
        double span = Math.max((right - left + 4.0) / (mapW - 24), (bottom - top + 4.0) / Math.max(1, mapH - 16));
        // Allow for raised ground and the slight tilt at the camera's highest pitch.
        double lift = BirdsEye.clampLift(pixels * span + 6);
        double x = ((double) left + right + (w - mapW) * lift / pixels) / 2;
        double z = ((double) top + bottom + (BOTTOM - mapTop) * lift / pixels) / 2;
        return new ZoneFrame(x, z, lift, 180, BirdsEye.MAX_PITCH);
    }
}
