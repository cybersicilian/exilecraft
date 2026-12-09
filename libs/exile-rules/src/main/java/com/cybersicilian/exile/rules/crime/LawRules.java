package com.cybersicilian.exile.rules.crime;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import java.nio.charset.StandardCharsets;
import java.util.SplittableRandom;
import java.util.Set;
import java.util.UUID;

/**
 * The law's own numbers and rolls beside {@link Heat} and {@link Charter} (docs/crime/law.md, #1427): how long a
 * witness takes to carry a report, what a crime costs a town's safety and a witness's regard, a town's temper, its
 * locks, and what a burglary is worth to the skill. Pure.
 */
public final class LawRules {
    /** Whom an unseen crime's victim holds a grudge against: "a thief", nobody they can name. */
    public static final UUID A_THIEF = UUID.nameUUIDFromBytes("exile:a_thief".getBytes(StandardCharsets.UTF_8));
    /** Ticks a townsperson takes to carry a report to the law (a minute); a guard carries it at once. */
    public static final long CARRY_TICKS = 1200;
    /** How far a theft at a container is seen from, before Burglary's {@code detection_range_inside}. */
    public static final double THEFT_WITNESS_RADIUS = 16;
    /** Copper of goods taken per Burglary act level, and the most levels one take is worth. */
    public static final long COPPER_PER_BURGLE_LEVEL = 100;
    public static final int MAX_BURGLE_LEVEL = 8;
    /** Population at which a settlement counts as a village, a town and a city (economy {@code Tier}). */
    public static final int VILLAGE = 6, TOWN = 15, CITY = 30;

    /** Building kinds (BuildingRules) whose doors the town leaves open at night: people sleep and drink there. */
    private static final Set<String> OPEN_DOORS = Set.of("tavern", "market_hall", "shrine", "clinic");

    private LawRules() {}

    /** Points of a town's safety (0 to 100) one counted crime there costs: half its severity. */
    public static double safetyDip(CrimeKind kind) {
        return kind.severity() * 0.5;
    }

    /** How much a bystander who saw it thinks less of the offender: three points a step of severity. */
    public static int witnessGrudge(CrimeKind kind) {
        return -3 * kind.severity();
    }

    /** A Burglary act's level for goods worth {@code valueCopper}: one a garnet hundred, at most {@link #MAX_BURGLE_LEVEL}. */
    public static int burgleLevel(long valueCopper) {
        return (int) Math.min(MAX_BURGLE_LEVEL, Math.max(0, valueCopper) / COPPER_PER_BURGLE_LEVEL);
    }

    /** True when a building of this kind keeps its doors open at night (an inn, the market hall). */
    public static boolean openDoors(String kind) {
        return OPEN_DOORS.contains(kind);
    }

    /** The lock a town fits on its people's doors: iron in a hamlet or village, brass in a town, steel in a city. */
    public static LockTier lockTier(int population) {
        if (population >= CITY) return LockTier.STEEL;
        if (population >= TOWN) return LockTier.BRASS;
        return LockTier.IRON;
    }

    /**
     * A town's temper, rolled once from its id ({@code seed}) and what is known of it: the bigger the town, the
     * stricter its law; only a town by the sea may be a free port. Lawless places are the caller's to say.
     */
    public static Charter.Temper temper(long seed, int population, boolean coastal) {
        int[] w = temperWeights(population, coastal);
        int total = 0;
        for (int x : w) total += x;
        int roll = new SplittableRandom(seed).nextInt(total);
        Charter.Temper[] order = {Charter.Temper.STRICT, Charter.Temper.FAIR, Charter.Temper.LAX, Charter.Temper.FREE_PORT};
        for (int i = 0; i < order.length; i++) {
            roll -= w[i];
            if (roll < 0) return order[i];
        }
        return Charter.Temper.FAIR;
    }

    /** The weights of STRICT, FAIR, LAX and FREE_PORT for a town of this size. */
    static int[] temperWeights(int population, boolean coastal) {
        if (population >= CITY) return new int[] {4, 3, 1, coastal ? 4 : 0};
        if (population >= TOWN) return new int[] {3, 4, 2, coastal ? 3 : 0};
        if (population >= VILLAGE) return new int[] {2, 4, 3, coastal ? 2 : 0};
        return new int[] {1, 3, 4, coastal ? 2 : 0};
    }

    /** A stable seed from a town's id. */
    public static long seed(UUID town) {
        return town.getMostSignificantBits() * 31 + town.getLeastSignificantBits();
    }
}
