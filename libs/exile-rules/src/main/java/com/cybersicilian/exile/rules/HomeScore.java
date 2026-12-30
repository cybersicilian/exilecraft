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

    /** The furniture category of glass in a room's walls and roof: finer glass, finer looks. */
    public static final String WINDOW = "window";

    /** The furniture category of garbage placed in a room: it never adds value, it costs {@link #GARBAGE_PENALTY} each. */
    public static final String GARBAGE_CATEGORY = "garbage";
    public static final double GARBAGE_PENALTY = 2.0;

    /**
     * Score of one room: its quality and its looks together ({@link RoomScore}). Garbage is the {@code garbageItems}
     * given plus the value of every piece of furniture in the {@link #GARBAGE_CATEGORY} (heaps standing in the room,
     * from the furniture table).
     */
    public static double roomScore(RoomScan.Room room, int garbageItems) {
        if (!valid(room)) return 0;
        return RoomScore.of(room, garbageItems).total();
    }

    /**
     * Score of one room of a house: the same sum, for any room that passes the base rule. A kitchen needs no seat;
     * the house as a whole needs a bed ({@link #houseScore}).
     */
    public static double houseRoomScore(RoomScan.Room room, int garbageItems) {
        if (!problems(room).isEmpty()) return 0;
        return RoomScore.of(room, garbageItems).total();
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
        double[] shares = houseShares(rooms);
        double s = 0;
        for (int i = 0; i < shares.length; i++) s += rooms.get(i).score() * shares[i];
        return s;
    }

    /** How much of each room's score the house counts (1, {@link #DUPLICATE_SHARE} or 0), in the order given. */
    public static double[] houseShares(List<HouseRoom> rooms) {
        double[] shares = new double[rooms.size()];
        if (rooms.stream().noneMatch(HouseRoom::bed)) return shares;
        List<Integer> best = java.util.stream.IntStream.range(0, rooms.size()).boxed()
                .filter(i -> rooms.get(i).score() > 0)
                .sorted(Comparator.comparingDouble((Integer i) -> rooms.get(i).score()).reversed())
                .limit(HOUSE_ROOMS_COUNTED).toList();
        Map<String, Integer> seen = new HashMap<>();
        for (int i : best) {
            String type = rooms.get(i).type();
            int n = seen.merge(type == null ? "unknown" : type, 1, Integer::sum);
            shares[i] = n == 1 ? 1 : n == 2 ? DUPLICATE_SHARE : 0;
        }
        return shares;
    }

    /**
     * What bedroom {@code j} of a house is worth to its sleeper: the house's score counting that bedroom and the rooms
     * the house shares (kitchen, hall, workshop...), not the other bedrooms (#3249). No bedroom of theirs ({@code j}
     * outside the list) leaves only shared rooms, which are no home.
     */
    public static double ownValue(List<HouseRoom> rooms, int j) {
        List<HouseRoom> mine = new java.util.ArrayList<>();
        for (int k = 0; k < rooms.size(); k++) if (k == j || !rooms.get(k).bed()) mine.add(rooms.get(k));
        return houseScore(mine);
    }

    /** The same survey object identifies a hall already in this home. Never count it twice.
     * A shared hall cannot lower a score by displacing a more useful room at the room limit. */
    public static double withHall(List<HouseRoom> rooms, int bedroom, HouseRoom hall) {
        double own=ownValue(rooms,bedroom);
        if(hall.bed() || rooms.stream().anyMatch(room->room==hall))return own;
        var shared=new java.util.ArrayList<>(rooms);
        shared.add(hall);
        return Math.max(own,ownValue(shared,bedroom));
    }

    /** A room offered is turned down when it is worth less than this share of the one its sleeper has (#3249). */
    public static final double WORSE_ROOM = 0.9;

    /**
     * Whether a townsperson turns down a room offered: a grown child at home, the unhoused and the bedless take any
     * room of their own; anyone else refuses a room worth less than {@link #WORSE_ROOM} of the one they have.
     */
    public static boolean turnsDown(boolean atHome, boolean housed, boolean hasBed, double offered, double current) {
        return !atHome && housed && hasBed && offered < current * WORSE_ROOM;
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
