package com.cybersicilian.exile.rules.crime;

import java.util.List;

/**
 * The law above a town (docs/crime/realm.md, Ian 2026-12-03: "a GTA style crime system for settlements and parent
 * settlements ... a jail / dungeon"). A town stands on a barony's land; the barony is sworn to a duchy, the duchy to a
 * kingdom. Each of those is a <b>court</b>, and heat a town takes reaches its courts by halves: half of it to the town's
 * own lord (depth 1), a quarter to the liege above (depth 2), an eighth to the crown (depth 3). A court's heat is a
 * <b>warrant</b>: from {@link Heat#WANTED} it makes you wanted in every town under it, from {@link Heat#OUTLAW} an
 * outlaw there, with bounty hunters on the roads and the court's dungeon waiting. Pure: no Minecraft types.
 */
public final class RealmLaw {
    /** The deepest court heat reaches: the crown over a duchy over a barony. */
    public static final int MAX_DEPTH = 3;
    /** Stars on the location banner, GTA style: none to five. */
    public static final int MAX_STARS = 5;
    /** A sentence this long or longer (real seconds) is served in the court's dungeon, not the town cell. */
    public static final int DUNGEON_SECONDS = 240;
    /** A dungeon sentence: half again the town's, never under this nor over {@link #DUNGEON_MOST}, in real seconds. */
    public static final int DUNGEON_LEAST = 180, DUNGEON_MOST = 900;
    /** Heat a court lays on whoever kills one of its bounty hunters. */
    public static final int HUNTER_KILLED = 5;
    /** Hunters in a band: one, and one more for every this many heat past outlaw, at most {@link #MOST_HUNTERS}. */
    public static final int HEAT_PER_HUNTER = 10, MOST_HUNTERS = 4;
    /** Ticks between bands: ten minutes at outlaw, falling to five as heat climbs to twice that. */
    public static final long HUNT_GAP_MOST = 12_000, HUNT_GAP_LEAST = 6_000;
    /** How far from the outlaw a band sets out, in blocks. */
    public static final int HUNT_FROM = 28, HUNT_TO = 40;

    private RealmLaw() {}

    /** The heat a court {@code depth} steps above a town (1: its lord) takes when the town takes {@code heat}. */
    public static int reach(int heat, int depth) {
        if (heat <= 0 || depth < 1 || depth > MAX_DEPTH) return 0;
        return heat >> depth;
    }

    /** Heat as a town's watch acts on it: its own, or a warrant over it, whichever is hotter. */
    public static int effective(int townHeat, List<Integer> courtHeats) {
        int most = Math.max(0, townHeat);
        for (int h : courtHeats) most = Math.max(most, h);
        return most;
    }

    /** The hottest warrant among a town's courts, 0 when none. */
    public static int warrant(List<Integer> courtHeats) {
        return courtHeats.stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /**
     * Stars for the banner: 1 suspect; 2 wanted here; 3 wanted on a court's warrant; 4 an outlaw here; 5 a court's
     * outlaw, whom its bounty hunters ride for.
     */
    public static int stars(int townHeat, List<Integer> courtHeats) {
        int w = warrant(courtHeats);
        return switch (Heat.band(effective(townHeat, courtHeats))) {
            case CLEAN -> 0;
            case SUSPECT -> 1;
            case WANTED -> w >= Heat.WANTED ? 3 : 2;
            case OUTLAW -> w >= Heat.OUTLAW ? 5 : 4;
        };
    }

    /** Whether a stop that ends in "Come along" goes to the court's dungeon: an outlaw, or a long sentence. */
    public static boolean toDungeon(Heat.Band band, int sentenceSeconds) {
        return band == Heat.Band.OUTLAW || sentenceSeconds >= DUNGEON_SECONDS;
    }

    /** A dungeon sentence for what the town cell would have held them: half again, within its floor and ceiling. */
    public static int dungeonSeconds(int cellSeconds) {
        return Math.clamp(Math.round(cellSeconds * 1.5f), DUNGEON_LEAST, DUNGEON_MOST);
    }

    /** Whether a court sends hunters after this warrant: only an outlaw's, and only outside every town. */
    public static boolean hunted(int courtHeat, boolean inTown) {
        return !inTown && courtHeat >= Heat.OUTLAW;
    }

    /** Hunters in the next band for a warrant of {@code courtHeat}. */
    public static int hunters(int courtHeat) {
        if (courtHeat < Heat.OUTLAW) return 0;
        return Math.min(MOST_HUNTERS, 1 + (courtHeat - Heat.OUTLAW) / HEAT_PER_HUNTER);
    }

    /** Ticks after one band before the court sends the next, shorter the hotter the warrant. */
    public static long huntGap(int courtHeat) {
        if (courtHeat <= Heat.OUTLAW) return HUNT_GAP_MOST;
        double past = Math.min(1.0, (courtHeat - Heat.OUTLAW) / (double) Heat.OUTLAW);
        return Math.round(HUNT_GAP_MOST - past * (HUNT_GAP_MOST - HUNT_GAP_LEAST));
    }
}
