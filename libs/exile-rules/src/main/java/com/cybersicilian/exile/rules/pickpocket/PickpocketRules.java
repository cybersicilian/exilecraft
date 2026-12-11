package com.cybersicilian.exile.rules.pickpocket;

import java.util.List;
import java.util.Optional;

/**
 * The Pickpocketing skill's odds and timing (#1430, docs/realms.md § R10), pure so they are tested without a game.
 * Exile Core's {@code pickpocket} package plays them: sneak-use with an empty hand from behind on a mark opens their
 * pocket; a lift takes {@link #liftTicks} and the mark (and anyone near who sees) may catch it, by
 * {@link #catchChance} of how well they notice the thief (Exile Core's {@code Sight}) and the thief's level.
 *
 * <p>Unlocks and perk nodes, from {@code exile/skills/pickpocketing.json}: Light Touch (20) shows what a pocket holds;
 * Plant (45) slips an item in instead; Shadow (70) makes a townsperson followed at a distance blind to you for a
 * minute; Master Thief (99) lifts one drop from a boss mid-fight. Bump (15) lifts from any side, quickly; Clean Hands
 * (30) leaves no owner's mark; Pocket a Mob (50) opens hostiles' pockets; Innocent Face (70) talks a catch away once a
 * day; Reverse Pickpocket (90) plants a lit bomb on a foe.
 */
public final class PickpocketRules {
    private PickpocketRules() {}

    public static final String SKILL = "pickpocketing";
    public static final int LIGHT_TOUCH = 20, PLANT = 45, SHADOW = 70, MASTER_THIEF = 99;
    public static final String BUMP = "pickpocketing.bump", CLEAN_HANDS = "pickpocketing.clean_hands",
            POCKET_A_MOB = "pickpocketing.pocket_a_mob", INNOCENT_FACE = "pickpocketing.innocent_face",
            REVERSE_PICKPOCKET = "pickpocketing.reverse_pickpocket";

    /** How close the thief must stay, in blocks, from the reach to the end of the lift. */
    public static final double REACH = 3;
    /** How far a bystander may stand and still catch a lift. */
    public static final double WITNESS_RADIUS = 16;
    /** Pockets a mark has; held items (a hostile's hands) are shown after them. */
    public static final int POCKETS = 4;
    /** A day of ticks: pockets refill, Innocent Face comes back. */
    public static final long DAY = 24_000;
    /** Shadow: follow a townsperson this long, between {@link #SHADOW_NEAR} and {@link #SHADOW_FAR} blocks... */
    public static final long SHADOW_FOLLOW = 200;
    /** ...and they don't notice you for this long. */
    public static final long SHADOW_LASTS = 1_200;
    public static final double SHADOW_NEAR = 4, SHADOW_FAR = 16;
    /** A lift's length at level 0 and 99, in ticks; Bump halves it. */
    public static final int SLOWEST = 40, FASTEST = 16;
    /** Once in a pocket, how far round the mark may turn before the thief is in its view ({@link #stillBehind}). */
    public static final double STAY_BEHIND = -0.2;
    /**
     * Ticks a thief may slip out of position (a step too far, a stood-up moment, the mark half turning) before the
     * pocket view shuts; back in position within them, the lift goes on.
     */
    public static final int SLIP_TICKS = 10;
    /** Lowest and highest chance that a watcher catches a lift. */
    public static final double FLOOR = 0.02, CEILING = 0.95;

    /** Who the thief reaches for. Players are never marks: the server is co-op. */
    public enum Mark { TOWNSFOLK, HOSTILE, BOSS, PLAYER, OTHER }

    /** Why this mark's pocket stays shut for the thief, or empty when it opens. */
    public static Optional<String> refusal(Mark mark, int level, boolean pocketAMob) {
        return switch (mark) {
            case TOWNSFOLK -> Optional.empty();
            case HOSTILE -> pocketAMob ? Optional.empty() : Optional.of("needs Pocket a Mob");
            case BOSS -> level >= MASTER_THIEF ? Optional.empty() : Optional.of("needs Master Thief");
            case PLAYER -> Optional.of("never a player");
            case OTHER -> Optional.of("no pockets");
        };
    }

    /** Whether the thief must come from behind: always, except with Bump and against a boss mid-fight. */
    public static boolean needsBehind(Mark mark, boolean bump) {
        return !bump && mark != Mark.BOSS;
    }

    /**
     * Whether the thief stands behind the mark: within 60 degrees of straight back from where it faces.
     * {@code yaw} is the mark's body yaw in Minecraft degrees (0 faces +z, 90 faces -x); {@code dx, dz} run from
     * the mark to the thief.
     */
    public static boolean behind(float yaw, double dx, double dz) {
        return facing(yaw, dx, dz) <= -0.5;
    }

    /**
     * Whether a thief already in the mark's pocket is still out of its sight: anywhere past the edge of its view
     * (about 100 degrees off where it faces), so a mark that only turns its shoulder doesn't end the lift. Same
     * arguments as {@link #behind}.
     */
    public static boolean stillBehind(float yaw, double dx, double dz) {
        return facing(yaw, dx, dz) <= STAY_BEHIND;
    }

    /** Cosine of the angle between where the mark faces and the thief: 1 dead ahead, -1 straight behind. */
    static double facing(float yaw, double dx, double dz) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-6) return -1; // standing inside them: nobody looks there
        double rad = Math.toRadians(yaw);
        return (-Math.sin(rad) * dx + Math.cos(rad) * dz) / len;
    }

    /** How long a lift (or a plant) takes, in ticks: 40 at level 0 to 16 at 99, halved with Bump. */
    public static int liftTicks(int level, boolean bump) {
        int l = Math.max(0, Math.min(99, level));
        int t = SLOWEST - Math.round((SLOWEST - FASTEST) * l / 99f);
        return bump ? Math.max(1, t / 2) : t;
    }

    /**
     * The chance a watcher catches the lift: 5% plus how well they notice the thief (0 to 1) times a share that
     * falls from 60% at level 0 to 15% at 99, held between {@link #FLOOR} and {@link #CEILING}. Plainly seen, a
     * novice is caught 65% of the time and a master 20%; unseen, 5%.
     */
    public static double catchChance(double noticed, int level) {
        double n = Math.max(0, Math.min(1, noticed));
        double l = Math.max(0, Math.min(99, level)) / 99.0;
        return Math.max(FLOOR, Math.min(CEILING, 0.05 + n * (0.60 - 0.45 * l)));
    }

    /** Whether a watcher catches it, for a roll in [0, 1). */
    public static boolean caught(double noticed, int level, double roll) {
        return roll < catchChance(noticed, level);
    }

    /**
     * The chance a lift goes uncaught by everyone, the figure the look-at panel shows (#1430): the mark, noticing the
     * thief as {@code mark}, and each bystander who sees them, noticing as listed, each roll {@link #catchChance} once.
     */
    public static double cleanChance(double mark, List<Double> bystanders, int level) {
        double clean = 1 - catchChance(mark, level);
        for (double b : bystanders) clean *= 1 - catchChance(b, level);
        return clean;
    }

    /** How hard the grudge lands, 1 full to 0 none, after the skill's {@code grudge_caught} bonus (0.5 at 99). */
    public static double grudgeWeight(double bonus) {
        return 1 - Math.max(0, Math.min(1, bonus));
    }

    /** The relationship a grudge costs: {@code theft} (a negative delta) scaled by the weight (rounded harsher), at least 1 lost. */
    public static int grudgeDelta(int theft, double weight) {
        if (theft >= 0 || weight <= 0) return 0;
        return Math.min(-1, (int) Math.floor(theft * Math.min(1, weight)));
    }

    /** Innocent Face is ready again a day after it was last used ({@code last} below 0: never). */
    public static boolean innocentReady(long last, long now) {
        return last < 0 || now - last >= DAY;
    }

    /** Pockets refill a day after they were last filled ({@code filled} below 0: never filled). */
    public static boolean refill(long filled, long now) {
        return filled < 0 || now - filled >= DAY;
    }

    /** Shadow takes hold once the thief has followed this mark since {@code since}, long enough. */
    public static boolean shadowed(long since, long now) {
        return now - since >= SHADOW_FOLLOW;
    }

    /** Whether {@code distance} is "following at a distance": near enough to keep up, far enough to go unremarked. */
    public static boolean following(double distance) {
        return distance >= SHADOW_NEAR && distance <= SHADOW_FAR;
    }

    /** Light Touch: the pocket view shows what each pocket holds, not just its bulge. */
    public static boolean seesContents(int level) {
        return level >= LIGHT_TOUCH;
    }

    /** Plant: the pocket view takes an item from the thief's hotbar into an empty pocket. */
    public static boolean canPlant(int level) {
        return level >= PLANT;
    }

    /** A lit bomb may be planted only with Reverse Pickpocket, and only on a foe (a hostile or a boss). */
    public static boolean canPlantBomb(Mark mark, boolean reversePickpocket) {
        return reversePickpocket && (mark == Mark.HOSTILE || mark == Mark.BOSS);
    }
}
