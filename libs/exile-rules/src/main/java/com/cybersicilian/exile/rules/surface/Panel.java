package com.cybersicilian.exile.rules.surface;

import java.util.List;
import java.util.Optional;

/**
 * A lit panel set into a face: a pixel grid of {@code width x height} laid on a rectangle of the face
 * ({@code u0..u1}, {@code v0..v1} in the face's 0..1 coordinates, v down), carrying widgets and a style.
 * Pure geometry: {@link #pick} turns a view ray into the pressable under it, and {@link #reach} bounds how far a
 * press may come from, so a server can re-run the same pick and trust nothing the client says.
 */
public record Panel(int width, int height, double u0, double v0, double u1, double v1, List<Widget> widgets) {
    /** How far from the panel's centre a press counts, in blocks (survival reach plus a little slack). */
    public static final double REACH = 5.0;

    public Panel {
        widgets = List.copyOf(widgets);
    }

    /** The panel pixel at face coordinates (u, v), or empty when outside the panel's rectangle. */
    public Optional<int[]> pixel(double u, double v) {
        if (u < u0 || u >= u1 || v < v0 || v >= v1) return Optional.empty();
        int px = (int) ((u - u0) / (u1 - u0) * width);
        int py = (int) ((v - v0) / (v1 - v0) * height);
        return Optional.of(new int[] {Math.min(px, width - 1), Math.min(py, height - 1)});
    }

    /** The topmost (last-listed) pressable containing the panel pixel, if any. */
    public Optional<Widget.Pressable> pressableAt(int px, int py) {
        for (int i = widgets.size() - 1; i >= 0; i--) {
            if (widgets.get(i) instanceof Widget.Pressable p
                    && px >= p.x() && px < p.x() + p.w() && py >= p.y() && py < p.y() + p.h()) return Optional.of(p);
        }
        return Optional.empty();
    }

    /**
     * Picks along a ray against a face. The face is the plane through {@code origin} (its top-left corner) spanned by
     * {@code uAxis} (right, one face-width long) and {@code vAxis} (down, one face-height long); coordinates are
     * block-space doubles. Returns empty for a ray that is parallel, points away, comes from farther than
     * {@link #REACH}, or lands outside every pressable.
     */
    public Optional<Widget.Pressable> pick(double[] origin, double[] uAxis, double[] vAxis, double[] eye, double[] dir) {
        double[] n = cross(uAxis, vAxis);
        double denom = dot(n, dir);
        if (Math.abs(denom) < 1e-9) return Optional.empty();
        double t = dot(n, sub(origin, eye)) / denom;
        if (t < 0 || t > REACH) return Optional.empty();
        double[] hit = {eye[0] + dir[0] * t - origin[0], eye[1] + dir[1] * t - origin[1], eye[2] + dir[2] * t - origin[2]};
        double u = dot(hit, uAxis) / dot(uAxis, uAxis), v = dot(hit, vAxis) / dot(vAxis, vAxis);
        return pixel(u, v).flatMap(p -> pressableAt(p[0], p[1]));
    }

    private static double[] sub(double[] a, double[] b) { return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] cross(double[] a, double[] b) {
        return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
}
