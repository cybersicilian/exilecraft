package com.cybersicilian.exile_wilderness.world.island;

/**
 * What a malignance grows and keeps on the ground it has taken (docs/places/fortress-of-solitude.md, "The haunted
 * isles"; Ian, 2026-12-18: "i want flora and fauna ambience on tinted islands and they should be the realm of undead
 * and vampires"). Pure maths, no world ({@code HauntTest}): {@link MalignancePiece} asks it once for each taken column
 * as the island is generated, so nothing here ever ticks and nothing spreads.
 *
 * <p>Both answers scale with the malignance's {@link Taint#strength strength} there. At the fringe the ground has a
 * few dead bushes and cursed roots, and bats and crows over it; halfway in the orchids come, dead snags stand and the
 * dead walk; where the malignance rules there are graveyards, bone piles and wayside shrines, and the court's own
 * vampires; in the core, gibbets and the dead's knights.
 */
final class Haunt {
    /** What stands on one taken column. */
    enum Growth { NONE, ROOTS, ORCHID, DEAD_BUSH, SNAG, BONES, GRAVE, SHRINE, GIBBET }

    /** Who is posted on one cell of taken ground. A flock is {@link #count} strong. */
    enum Dweller { NONE, BATS, CROWS, THRALL, GHOUL, GHOST, VAMPIRE, ELDER, KNIGHT }

    /** Dwellers are dealt one to a cell this many blocks square, at most: the bound on how many an island holds. */
    static final int CELL = 12;
    /** A graveyard is a patch where the smooth noise runs this high, on ground the malignance rules. */
    private static final double GRAVEYARD = 0.8;

    private Haunt() {
    }

    /** The share of taken columns that grow anything: 2% at the fringe to 14% in the core. */
    static double cover(double strength) {
        return 0.02 + 0.12 * clamp(strength);
    }

    /** The chance a cell of taken ground has a dweller: 4% at the fringe to 20% in the core. */
    static double kept(double strength) {
        return 0.04 + 0.16 * clamp(strength);
    }

    /**
     * What grows on a taken column.
     *
     * @param strength the malignance there, 0 to 1
     * @param patch    a value in [0, 1) smooth over several blocks: where graveyards gather
     * @param roll     a value in [0, 1) of the column's own
     */
    static Growth growth(double strength, double patch, double roll) {
        double s = clamp(strength);
        if (s >= 0.5 && patch > GRAVEYARD) {
            return roll < 0.45 ? Growth.GRAVE : Growth.NONE;
        }
        double cover = cover(s);
        if (roll >= cover) {
            return Growth.NONE;
        }
        double u = roll / cover;
        if (s < 0.25) {
            return u < 0.5 ? Growth.DEAD_BUSH : Growth.ROOTS;
        }
        if (s < 0.5) {
            return u < 0.4 ? Growth.ROOTS : u < 0.65 ? Growth.DEAD_BUSH : u < 0.9 ? Growth.ORCHID : Growth.SNAG;
        }
        if (s < 0.8) {
            return u < 0.35 ? Growth.ROOTS : u < 0.7 ? Growth.ORCHID : u < 0.8 ? Growth.DEAD_BUSH : u < 0.93 ? Growth.SNAG
                    : u < 0.985 ? Growth.BONES : Growth.SHRINE;
        }
        return u < 0.3 ? Growth.ROOTS : u < 0.68 ? Growth.ORCHID : u < 0.75 ? Growth.DEAD_BUSH : u < 0.9 ? Growth.SNAG
                : u < 0.965 ? Growth.BONES : u < 0.99 ? Growth.SHRINE : Growth.GIBBET;
    }

    /**
     * Who keeps a cell of taken ground.
     *
     * @param strength the malignance at the cell's post
     * @param ruled    whether the island wears the malignance's biome ({@link Taint#rules}): only there is the sun
     *                 no harm to a vampire, so only there are vampires posted; elsewhere the dead stand in
     * @param roll     a value in [0, 1) of the cell's own: whether anyone is there
     * @param pick     another: who
     */
    static Dweller dweller(double strength, boolean ruled, double roll, double pick) {
        double s = clamp(strength);
        if (roll >= kept(s)) {
            return Dweller.NONE;
        }
        Dweller who;
        if (s < 0.25) {
            who = pick < 0.6 ? Dweller.BATS : Dweller.CROWS;
        } else if (s < 0.5) {
            who = pick < 0.35 ? Dweller.BATS : pick < 0.55 ? Dweller.CROWS : pick < 0.85 ? Dweller.THRALL : Dweller.GHOST;
        } else if (s < 0.8) {
            who = pick < 0.3 ? Dweller.THRALL : pick < 0.55 ? Dweller.GHOUL : pick < 0.7 ? Dweller.GHOST : Dweller.VAMPIRE;
        } else {
            who = pick < 0.35 ? Dweller.VAMPIRE : pick < 0.5 ? Dweller.ELDER : pick < 0.7 ? Dweller.GHOUL
                    : pick < 0.85 ? Dweller.THRALL : pick < 0.9 ? Dweller.KNIGHT : Dweller.GHOST;
        }
        if (!ruled && (who == Dweller.VAMPIRE || who == Dweller.ELDER)) {
            return Dweller.THRALL;
        }
        return who;
    }

    /** How many stand at a post: bats and crows come as a few, everyone else alone. */
    static int count(Dweller who) {
        return switch (who) {
            case NONE -> 0;
            case BATS -> 3;
            case CROWS -> 2;
            default -> 1;
        };
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
