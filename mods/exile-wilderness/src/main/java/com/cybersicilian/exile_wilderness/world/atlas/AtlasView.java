package com.cybersicilian.exile_wilderness.world.atlas;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** North-up projection shared by the open book, Ledger and HUD. Plate edges are in GUI pixels. */
public record AtlasView(int[] plate, double cx, double cz, float ppb) {
    private double midX() { return (plate[0] + plate[2]) / 2.0; }
    private double midY() { return (plate[1] + plate[3]) / 2.0; }
    public double x(double worldX) { return midX() + (worldX - cx) * ppb; }
    public double y(double worldZ) { return midY() + (worldZ - cz) * ppb; }
    public int blockX(double x) { return (int) Math.floor(cx + (x - midX()) / ppb); }
    public int blockZ(double y) { return (int) Math.floor(cz + (y - midY()) / ppb); }

    public AtlasPlaces.Mark locate(double worldX, double worldZ, int inset) {
        return AtlasPlaces.onPlate(plate, x(worldX), y(worldZ), inset);
    }

    public AtlasPin hit(List<AtlasPin> pins, String dim, double mx, double my) {
        AtlasPin closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (AtlasPin pin : pins) {
            if (!pin.dimension().equals(dim)) continue;
            double dx = x(pin.x() + 0.5) - mx, dy = y(pin.z() + 0.5) - my;
            // Accept both the ground point and the fabric above it. Prefer the closest actual point.
            if (dx < -6 || dx > 6 || dy < -3 || dy > 8) continue;
            double d = dx * dx + dy * dy;
            if (d <= best) {
                closest = pin;
                best = d;
            }
        }
        return closest;
    }

    /** One symbol at the first point. Keep every member and the original order for the hover list. */
    public record Group<T>(AtlasPlaces.Mark at, List<T> members) {}

    public <T> List<Group<T>> groups(List<T> points, ToDoubleFunction<T> x, ToDoubleFunction<T> z, int inset) {
        if (points.isEmpty()) return List.of();
        List<Group<T>> groups = new ArrayList<>();
        next: for (T point : points) {
            var at = locate(x.applyAsDouble(point), z.applyAsDouble(point), inset);
            for (var group : groups) {
                var other = group.at();
                if (Math.abs(at.x() - other.x()) <= inset && Math.abs(at.y() - other.y()) <= inset) {
                    group.members().add(point);
                    continue next;
                }
            }
            var members = new ArrayList<T>(1);
            members.add(point);
            groups.add(new Group<>(at, members));
        }
        return groups;
    }

    /** Largest available scale fitting the bounds with room for the edge symbols. */
    public static int fit(int[] plate, double width, double depth, float[] scales) {
        int i = scales.length - 1;
        while (i > 0 && (width * scales[i] > plate[2] - plate[0] - 24
                || depth * scales[i] > plate[3] - plate[1] - 24)) i--;
        return i;
    }
}
