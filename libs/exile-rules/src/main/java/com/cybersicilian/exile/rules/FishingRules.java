package com.cybersicilian.exile.rules;

import java.util.Collection;

/** Tide checks the water, time, weather and tackle. The habitat determines the XP for a catch. */
public final class FishingRules {
    /** Habitats ordered by the value of a catch. */
    public enum Water {
        RIVER("river", 4),
        CAVE("cave", 6),
        SKY("sky", 7),
        SEA("sea", 8),
        LAVA("lava", 14),
        NIGHT_STORM("night_storm", 18),
        VOID("void", 20),
        LEGENDARY("legendary", 60);

        private final String id;
        private final double xp;

        Water(String id, double xp) {
            this.id = id;
            this.xp = xp;
        }

        /** The tag path under {@code exile_core:fishing/}. */
        public String id() { return id; }

        /** Base Fishing XP for one catch from this water (a species' first catch pays {@link SkillRules#FIRST_MULTIPLIER}x). */
        public double xp() { return xp; }
    }

    /** What came up on the line. */
    public enum Catch { FISH, CRATE, OTHER }

    /** Pulling up a loot crate. */
    public static final double CRATE_XP = 6;
    /** Anything else on the hook: junk, treasure, a lost item. */
    public static final double OTHER_XP = 2;

    private FishingRules() {}

    /** Base Fishing XP for one item on the hook; {@code water} matters only for a fish. */
    public static double xp(Catch kind, Water water) {
        return switch (kind) {
            case FISH -> water.xp();
            case CRATE -> CRATE_XP;
            case OTHER -> OTHER_XP;
        };
    }

    /** Only a fish is a species, whose first catch pays {@link SkillRules#FIRST_MULTIPLIER} times. */
    public static boolean isSpecies(Catch kind) { return kind == Catch.FISH; }

    /** The hardest of the waters a fish is tagged with; an untagged fish is a river fish. */
    public static Water hardest(Collection<Water> waters) {
        Water hardest = Water.RIVER;
        for (Water w : waters) if (w.ordinal() > hardest.ordinal()) hardest = w;
        return hardest;
    }

    /** Fishing power (the {@code fishing.power} bonus, 30 at 99) per level of luck on the hook: Luck of the Sea III at 99. */
    public static final double POWER_PER_LUCK = 10;
    /** A typical wait for a bite, in ticks (vanilla's 100 to 600). */
    public static final double TYPICAL_WAIT_TICKS = 350;
    /** Ticks one level of lure speed takes off the wait (Tide's curve is about 100 per level near zero, as vanilla's Lure). */
    public static final double TICKS_PER_LURE = 100;

    /** Luck levels the hook gets at cast from {@code power}, the angler's {@code fishing.power} bonus. */
    public static int luck(double power) {
        return (int) Math.floor(Math.max(0, power) / POWER_PER_LUCK);
    }

    /**
     * Lure levels the hook gets at cast from {@code biteSpeed}, the {@code fishing.bite_speed} bonus (a fraction off the
     * typical wait: 0.3 at 99 is a wait about 30% shorter, one level of lure).
     */
    public static int lure(double biteSpeed) {
        return (int) Math.round(Math.max(0, biteSpeed) * TYPICAL_WAIT_TICKS / TICKS_PER_LURE);
    }

    /** Fishing XP for a clean release, which keeps the stock up. */
    public static final double RELEASE_XP = 3;

    /**
     * Whether a fish {@code lengthCm} long is undersized against its species' legal length {@code legalCm} (Tide's
     * typical low length, the 10th percentile, so about one catch in ten). Unknown lengths are never undersized.
     */
    public static boolean undersized(double lengthCm, double legalCm) {
        return lengthCm > 0 && legalCm > 0 && lengthCm < legalCm;
    }

    /** A boat moving faster than this, in blocks per tick across the water, is under way. */
    public static final double UNDER_WAY = 0.05;

    /** Whether an unbraced line out from a boat snaps. */
    public static boolean lineSnaps(boolean inBoat, double boatSpeed, boolean braced) {
        return inBoat && boatSpeed > UNDER_WAY && !braced;
    }

    /** Fish a chunk holds for traps (#1062). each trap catch takes one. */
    public static final int TRAP_STOCK = 8;
    /** Ticks for one fish to come back to a chunk's trap stock (a quarter of a day). */
    public static final long TRAP_REFILL_TICKS = 6000;

    /**
     * A chunk's trap stock {@code elapsed} ticks after it stood at {@code was}: one fish back per
     * {@link #TRAP_REFILL_TICKS}, never above {@link #TRAP_STOCK}. Traps thin the local water (rule 5, finite early);
     * fish ponds are the endless source, at Act 7.
     */
    public static int trapStock(int was, long elapsed) {
        long back = Math.max(0, elapsed) / TRAP_REFILL_TICKS;
        return (int) Math.min(TRAP_STOCK, Math.max(0, was) + back);
    }

    /** Day times (mod 24000) of the hour before sunrise, when a night line rolls its catch (Night Lines, #1152). */
    public static final long NIGHT_LINE_FROM = 22000, NIGHT_LINE_UNTIL = 23000;

    /** Whether a night line rolls at {@code dayTime}: in the hour before sunrise, so night fish still bite. */
    public static boolean nightLineHour(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= NIGHT_LINE_FROM && t < NIGHT_LINE_UNTIL;
    }

    /** One turn per set line. A jump past dawn (sleep or unloaded chunk) can settle the latest night only. */
    public static long dueNight(long now, long setAt, long last) {
        long night = Math.floorDiv(now - NIGHT_LINE_FROM, 24000L);
        long dawn = night * 24000L + NIGHT_LINE_FROM;
        if (night < 0 || last >= night || now - dawn >= 8000L) return -1;
        return setAt <= dawn || nightLineHour(now) && setAt <= now ? night : -1;
    }

}
