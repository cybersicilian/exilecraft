package com.cybersicilian.exile.rules;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Room and home scores and the home half of the XP multiplier (design bible: Content design spec, Skill XP).
 * Furniture value has diminishing returns per category: the k-th piece of a category counts value * 0.5^k.
 * Decoration ({@link #DECORATION}: chiseled blocks, Chipped variants) is detail work instead: every piece counts in
 * full, but the room's decoration together never adds more than {@link #DECORATION_CAP} (#921).
 */
public final class HomeScore {
    private HomeScore() {}

    public static final int MIN_VOLUME = 24;
    public static final int MAX_VOLUME = 750;
    public static final int MIN_HEADROOM = 2;

    /**
     * What a room lacks, as codes the Ledger turns into advice: not_enclosed, too_small, too_big, too_low, no_door,
     * no_light. This is the one room rule for the whole pack: player homes, town bedrooms and Frontier specialists
     * all start from it (#49).
     */
    public static java.util.List<String> problems(RoomScan.Room room) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (!room.enclosed()) {
            out.add("not_enclosed");
            return out;
        }
        if (room.volume() < MIN_VOLUME) out.add("too_small");
        if (room.volume() > MAX_VOLUME) out.add("too_big");
        if (headroom(room) < MIN_HEADROOM) out.add("too_low");
        if (room.doors().isEmpty()) out.add("no_door");
        if (room.lights() == 0 && room.windows() == 0) out.add("no_light");
        return out;
    }

    /** A bedroom someone can live in: the base rule plus a bed (adds no_bed). */
    public static java.util.List<String> bedroomProblems(RoomScan.Room room) {
        java.util.List<String> out = problems(room);
        if (room.enclosed() && !has(room, "bed")) out.add("no_bed");
        return out;
    }

    /** A room counts toward a player's home when it passes the base rule and has a bed or a seat. */
    public static boolean valid(RoomScan.Room room) {
        return problems(room).isEmpty() && (has(room, "bed") || has(room, "seat"));
    }

    static boolean has(RoomScan.Room room, String category) {
        return room.furniture().stream().anyMatch(p -> p.spec().category().equals(category));
    }

    /** The tallest open column inside the room. */
    static int headroom(RoomScan.Room room) {
        java.util.Map<Long, int[]> cols = new java.util.HashMap<>();
        for (Pos p : room.interior()) {
            long k = ((long) p.x() << 32) ^ (p.z() & 0xffffffffL);
            int[] mm = cols.computeIfAbsent(k, x -> new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE});
            mm[0] = Math.min(mm[0], p.y());
            mm[1] = Math.max(mm[1], p.y());
        }
        int best = 0;
        for (int[] mm : cols.values()) best = Math.max(best, mm[1] - mm[0] + 1);
        return best;
    }

    /** The furniture category of detail work in a room's walls and floor: chiseled blocks and Chipped variants. */
    public static final String DECORATION = "decoration";
    /** The most a room's decoration adds, all pieces together: a bookshelf's worth, so it never stands in for furniture. */
    public static final double DECORATION_CAP = 4.0;

    /** The furniture category of garbage placed in a room: it never adds value, it costs {@link #GARBAGE_PENALTY} each. */
    public static final String GARBAGE_CATEGORY = "garbage";
    public static final double GARBAGE_PENALTY = 2.0;

    /**
     * Score of one room: diminishing furniture value x size factor x light factor, minus garbage. Garbage is the
     * {@code garbageItems} given plus the value of every piece of furniture in the {@link #GARBAGE_CATEGORY}
     * (heaps standing in the room, from the furniture table).
     */
    public static double roomScore(RoomScan.Room room, int garbageItems) {
        if (!valid(room)) return 0;
        return furnishedScore(room, garbageItems);
    }

    /**
     * Score of one room of a house: the same sum, for any room that passes the base rule. A kitchen needs no seat;
     * the house as a whole needs a bed ({@link #houseScore}).
     */
    public static double houseRoomScore(RoomScan.Room room, int garbageItems) {
        if (!problems(room).isEmpty()) return 0;
        return furnishedScore(room, garbageItems);
    }

    private static double furnishedScore(RoomScan.Room room, int garbageItems) {
        Map<String, List<Double>> byCat = new HashMap<>();
        double garbage = garbageItems;
        for (RoomScan.Placed p : room.furniture()) {
            if (GARBAGE_CATEGORY.equals(p.spec().category())) {
                garbage += p.spec().value();
                continue;
            }
            byCat.computeIfAbsent(p.spec().category(), k -> new java.util.ArrayList<>()).add(p.spec().value());
        }
        double furniture = 0;
        for (Map.Entry<String, List<Double>> cat : byCat.entrySet()) {
            List<Double> values = cat.getValue();
            if (DECORATION.equals(cat.getKey())) {
                furniture += decoration(values);
                continue;
            }
            values.sort(Comparator.reverseOrder());
            for (int k = 0; k < values.size(); k++) furniture += values.get(k) * Math.pow(0.5, k);
        }
        double size = Math.min(1.25, 0.5 + room.floorArea() / 48.0);
        double light = Math.min(1.0, 0.6 + 0.1 * (room.lights() + room.windows()));
        return Math.max(0, furniture * size * light - GARBAGE_PENALTY * garbage);
    }

    /** What a room's decoration pieces add together: their sum, up to {@link #DECORATION_CAP}. */
    public static double decoration(List<Double> values) {
        double sum = 0;
        for (double v : values) sum += v;
        return Math.min(DECORATION_CAP, sum);
    }

    /** A home's score: its best three rooms, the best counted fully, the next two at half. */
    public static double homeScore(List<Double> roomScores) {
        List<Double> sorted = roomScores.stream().sorted(Comparator.reverseOrder()).toList();
        double s = 0;
        for (int i = 0; i < Math.min(3, sorted.size()); i++) s += sorted.get(i) * (i == 0 ? 1.0 : 0.5);
        return s;
    }

    /** One scored room of a house: what it is for ({@link RoomTyper}) and its {@link #houseRoomScore}. */
    public record HouseRoom(String type, double score, boolean bed) {}

    /** Duplicate rooms of a type already counted add this share; further duplicates add nothing. */
    public static final double DUPLICATE_SHARE = 0.25;
    /** Rooms past this many (best first) add nothing. */
    public static final int HOUSE_ROOMS_COUNTED = 8;

    /**
     * A house's score (Design tab: home runs to 3.0 for "a large, varied, well-lit home"): the best room of each
     * kind counts in full, a second room of a kind already counted adds a quarter, more add nothing. A house with
     * no bed anywhere is not a home and scores 0. Rooms of unknown kind count as one kind.
     */
    public static double houseScore(List<HouseRoom> rooms) {
        if (rooms.stream().noneMatch(HouseRoom::bed)) return 0;
        List<HouseRoom> sorted = rooms.stream().filter(r -> r.score() > 0)
                .sorted(Comparator.comparingDouble(HouseRoom::score).reversed()).limit(HOUSE_ROOMS_COUNTED).toList();
        Map<String, Integer> seen = new HashMap<>();
        double s = 0;
        for (HouseRoom r : sorted) {
            int n = seen.merge(r.type() == null ? "unknown" : r.type(), 1, Integer::sum);
            s += n == 1 ? r.score() : n == 2 ? r.score() * DUPLICATE_SHARE : 0;
        }
        return s;
    }

    /** A room's tier for the Ledger's hearth marks, 0 to 5. */
    public static int tier(double roomScore) {
        if (roomScore <= 0) return 0;
        return (int) Math.min(5, 1 + Math.floor(roomScore / 12.0));
    }

    /** The home multiplier: 1.0 with no valid room, rising toward homeMax with a saturating curve. */
    public static double homeMultiplier(double homeScore, RulesConfig cfg) {
        if (homeScore <= 0) return 1.0;
        return 1.0 + (cfg.homeMax() - 1.0) * homeScore / (homeScore + cfg.homeHalfScore());
    }
}
