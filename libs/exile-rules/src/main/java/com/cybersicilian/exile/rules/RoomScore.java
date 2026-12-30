package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One room's score, taken apart (docs/houses.md): what it is furnished with ({@link #quality}) and how it looks
 * ({@link #aesthetics}). Quality is its useful pieces' value with diminishing returns per category, times the room's
 * size and light. Aesthetics is what its decoration counts for on the same terms, times the walls' {@link #finish},
 * until someone assesses the room ({@link #assessed}, {@link Aesthetics}). Litter comes off the looks first, then off
 * the quality, so the two always add up to the room's score.
 */
public record RoomScore(double quality, double aesthetics, double size, double light, double finish, double litter,
                        List<Part> parts) {
    /** Categories that are looked at rather than used; every other category is furnishing. */
    public static final Set<String> AESTHETIC = Set.of("decor", HomeScore.DECORATION, HomeScore.WINDOW, "plant", "picture", "rug", "banner",
            "carving", "trophy", "fish_mount", "fossil", "photo", "candle", "patterned_cloth", "tooled_leather", "tapestry");

    /** The share of a room's looks that bare ground on every side leaves it. */
    public static final double BARE_FINISH = 0.6;

    /**
     * One category of piece in the room.
     *
     * @param value what its pieces are worth together, before size, light and finish
     * @param next  what one more piece, as good as the best here, would add on the same terms
     * @param best  the best piece here
     */
    public record Part(String category, int count, double value, double next, RoomScan.Placed best) {
        public boolean aesthetic() { return AESTHETIC.contains(category); }
    }

    public double total() { return quality + aesthetics; }

    /** What a part's value comes to in the room's score, before litter. */
    public double share(Part p, double value) { return value * size * light * (p.aesthetic() ? finish : 1.0); }

    /**
     * A room's reading, whether or not it passes the room rule ({@link HomeScore#problems}): the Ledger shows what a
     * room that does not count yet would be worth. {@code litterItems} are loose ones; heaps in the furniture table's
     * garbage category are counted here.
     */
    public static RoomScore of(RoomScan.Room room, int litterItems) {
        Map<String, List<RoomScan.Placed>> byCategory = new LinkedHashMap<>();
        double litter = litterItems;
        for (RoomScan.Placed p : room.furniture()) {
            if (HomeScore.GARBAGE_CATEGORY.equals(p.spec().category())) litter += p.spec().value();
            else byCategory.computeIfAbsent(p.spec().category(), k -> new ArrayList<>()).add(p);
        }
        double size = sizeFor(room.floorArea());
        double light = lightFor(room.lights() + room.windows());
        double finish = room.walls() == 0 ? 1.0 : 1.0 - (1.0 - BARE_FINISH) * room.unworked() / room.walls();
        List<Part> parts = new ArrayList<>();
        for (Map.Entry<String, List<RoomScan.Placed>> e : byCategory.entrySet()) parts.add(part(e.getKey(), e.getValue()));
        parts.sort(Comparator.comparingDouble(Part::value).reversed().thenComparing(Part::category));
        RoomScore raw = new RoomScore(0, 0, size, light, finish, litter, List.copyOf(parts));
        return raw.assessed(raw.looks());
    }

    private static double sizeFor(int floor) { return Math.min(1.25, 0.5 + floor / 48.0); }
    private static double lightFor(int lights) { return Math.min(1.0, 0.6 + 0.1 * lights); }

    /** A shelter with one furnishing and no decoration or litter. */
    public static double shelter(int floor, int lights, double value) {
        return sizeFor(floor) * lightFor(lights) * value;
    }

    /** Count a room's best decoration once in its own additional category. */
    public RoomScore withTapestry() {
        Part best = null;
        for (Part p : parts) {
            if (p.category().equals("tapestry")) return this;
            if (!p.aesthetic() || p.category().equals(HomeScore.WINDOW)) continue;
            if (best == null || p.best().spec().value() > best.best().spec().value()) best = p;
        }
        if (best == null) return this;
        var more = new ArrayList<>(parts);
        more.add(new Part("tapestry", 1, best.best().spec().value(), 0, best.best()));
        var result = new RoomScore(quality, aesthetics, size, light, finish, litter, List.copyOf(more));
        return result.assessed(result.looks());
    }

    /** What its useful pieces come to, before litter. */
    public double furnishing() { return sum(false); }

    /** What its decoration counts for, before litter and whatever anyone thinks of it. */
    public double looks() { return sum(true); }

    private double sum(boolean aesthetic) {
        double s = 0;
        for (Part p : parts) if (p.aesthetic() == aesthetic) s += share(p, p.value());
        return s;
    }

    /** The same room with its looks valued at {@code aesthetics} before litter. */
    public RoomScore assessed(double aesthetics) {
        double cost = HomeScore.GARBAGE_PENALTY * litter, offLooks = Math.min(aesthetics, cost);
        return new RoomScore(Math.max(0, furnishing() - (cost - offLooks)), aesthetics - offLooks, size, light, finish, litter, parts);
    }

    private static Part part(String category, List<RoomScan.Placed> pieces) {
        List<RoomScan.Placed> sorted = pieces.stream()
                .sorted(Comparator.comparingDouble((RoomScan.Placed p) -> p.spec().value()).reversed()).toList();
        RoomScan.Placed best = sorted.get(0);
        if (HomeScore.DECORATION.equals(category)) {
            double value = HomeScore.decoration(sorted.stream().map(p -> p.spec().value()).toList());
            return new Part(category, sorted.size(), value,
                    Math.min(best.spec().value(), HomeScore.DECORATION_CAP - value), best);
        }
        double value = 0;
        for (int k = 0; k < sorted.size(); k++) value += sorted.get(k).spec().value() * Math.pow(0.5, k);
        // one more as good as the best goes in behind it and pushes the rest down a place
        double next = best.spec().value() - value / 2;
        return new Part(category, sorted.size(), value, next, best);
    }
}
