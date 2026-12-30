package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.function.Predicate;

/**
 * The Fishing skill's rules (Skills and perks tab, Fishing; issue #322). Tide is the engine: it picks which fish bites
 * from biome, depth, weather, time and moon. These rules decide which waters an angler's skill has opened, and what a
 * catch pays.
 *
 * <p>Rule 4 (verbs, not numbers): a level opens a kind of water, not a stat. The levels are the Fishing table's
 * unlocks ({@code data/exile_core/exile/skills/fishing.json}): river and lake fish from the start, cave pools at 10, the
 * Welkin's sky lakes at 20, the sea at 30, lava at 60, night and storm species at 75, each biome's legendary fish at 99. Void fishing is the Deepwater
 * branch's last node, Abyssal ("fish the Reaches' strange fluids"). Below a water's level its fish never bite (another
 * fish or loot does), and a hook cast into lava or the void before then works like a plain hook.
 *
 * <p>Which fish belongs to which water is data (item tags {@code exile_core:fishing/<water>}), so Frontier's own fish
 * join by tag.
 */
public final class FishingRules {
    /** The waters a fish comes from, in the order the skill opens them. */
    public enum Water {
        RIVER("river", 1, null, 4),
        CAVE("cave", 10, null, 6),
        SKY("sky", 20, null, 7),
        SEA("sea", 30, null, 8),
        LAVA("lava", 60, null, 14),
        NIGHT_STORM("night_storm", 75, null, 18),
        VOID("void", 90, "fishing.abyssal", 20),
        LEGENDARY("legendary", 99, null, 60);

        private final String id;
        private final int level;
        private final String perk;
        private final double xp;

        Water(String id, int level, String perk, double xp) {
            this.id = id;
            this.level = level;
            this.perk = perk;
            this.xp = xp;
        }

        /** The tag path under {@code exile_core:fishing/}. */
        public String id() { return id; }

        /** The Fishing level that opens this water. */
        public int level() { return level; }

        /** The perk node this water also needs, or null. */
        public String perk() { return perk; }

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

    /** Whether an angler at {@code level} with the perks {@code hasPerk} answers may catch fish of {@code water}. */
    public static boolean mayFish(Water water, int level, Predicate<String> hasPerk) {
        return level >= water.level() && (water.perk() == null || hasPerk.test(water.perk()));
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

    /** The Fishing level that lets an angler release an undersized fish (the table's 45 unlock, #817). */
    public static final int RELEASE_LEVEL = 45;
    /** Fishing XP for a clean release, which keeps the stock up. */
    public static final double RELEASE_XP = 3;

    /**
     * Whether a fish {@code lengthCm} long is undersized against its species' legal length {@code legalCm} (Tide's
     * typical low length, the 10th percentile, so about one catch in ten). Unknown lengths are never undersized.
     */
    public static boolean undersized(double lengthCm, double legalCm) {
        return lengthCm > 0 && legalCm > 0 && lengthCm < legalCm;
    }

    /** Whether an angler at {@code level} may let this fish go: only an undersized one, from Fishing 45. */
    public static boolean mayRelease(int level, double lengthCm, double legalCm) {
        return level >= RELEASE_LEVEL && undersized(lengthCm, legalCm);
    }

    /** A boat moving faster than this, in blocks per tick across the water, is under way. */
    public static final double UNDER_WAY = 0.05;

    /** Whether a line out from a boat snaps: only under way, and never for an angler with Sea Legs (Deepwater 15). */
    public static boolean lineSnaps(boolean inBoat, double boatSpeed, boolean seaLegs) {
        return inBoat && boatSpeed > UNDER_WAY && !seaLegs;
    }

    /** Fish a chunk's water holds for traps (Fish Traps, Netter 50, #1062): each trap catch takes one. */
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

    /** Day times (mod 24000) of the hour before sunrise, when a night line rolls its catch (Night Lines, Angler 70, #1152). */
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

    /** The water a Tide fishing medium stands for, by its id's path ({@code lava}, {@code void}); anything else is RIVER. */
    public static Water forMedium(String path) {
        return switch (path) {
            case "lava" -> Water.LAVA;
            case "void" -> Water.VOID;
            default -> Water.RIVER;
        };
    }
}
