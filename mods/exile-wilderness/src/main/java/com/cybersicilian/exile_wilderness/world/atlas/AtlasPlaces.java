package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The places an atlas's sheets letter, as one list (#1814): a place on several sheets is listed once, where the finest
 * sheet puts it. Sheets letter only ground they have drawn and sites their holder has found, so the list grows as they
 * explore. Pure, so it is tested without a client.
 */
public final class AtlasPlaces {
    /** One place: what it is, its name and the block it stands at. */
    public record Place(Label label, String name, int x, int z) {
    }

    /** A place as one sheet letters it; a sheet places it to within a map pixel, {@code 1 << scale} blocks. */
    public record Seen(Label label, String name, double x, double z, int scale) {
    }

    /** Where a point falls on the plate: itself, or where the line to it from the middle meets the edge. */
    public record Mark(float x, float y, boolean inside) {
    }

    private AtlasPlaces() {
    }

    /** Whether a label names a place to list; regions, seas, lands and waters have no one spot to point at. */
    public static boolean listed(Label label) {
        return label == Label.PEAK || label == Label.VILLAGE || label == Label.CAVERN || label == Label.LANDMARK || label == Label.SITE;
    }

    /** Each place once, by name. */
    public static List<Place> merge(List<Seen> seen) {
        List<Seen> finest = new ArrayList<>(seen);
        finest.sort(Comparator.comparingInt(Seen::scale));
        List<Seen> kept = new ArrayList<>();
        for (Seen s : finest) {
            if (kept.stream().noneMatch(k -> same(k, s))) {
                kept.add(s);
            }
        }
        return kept.stream().map(s -> new Place(s.label(), s.name(), (int) Math.floor(s.x()), (int) Math.floor(s.z())))
                .sorted(Comparator.comparing(Place::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static boolean same(Seen a, Seen b) {
        int slack = (1 << a.scale()) + (1 << b.scale());
        return a.label() == b.label() && a.name().equals(b.name()) && Math.abs(a.x() - b.x()) <= slack && Math.abs(a.z() - b.z()) <= slack;
    }

    /** Puts a point on the plate {x0, y0, x1, y1}, {@code inset} pixels within its edge. */
    public static Mark onPlate(int[] plate, double x, double y, int inset) {
        double mx = (plate[0] + plate[2]) / 2.0;
        double my = (plate[1] + plate[3]) / 2.0;
        double dx = x - mx;
        double dy = y - my;
        double over = Math.max(Math.abs(dx) / ((plate[2] - plate[0]) / 2.0 - inset), Math.abs(dy) / ((plate[3] - plate[1]) / 2.0 - inset));
        return over <= 1 ? new Mark((float) x, (float) y, true) : new Mark((float) (mx + dx / over), (float) (my + dy / over), false);
    }
}
