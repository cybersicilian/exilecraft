package com.cybersicilian.exile_commons.town;

/**
 * Town pets (#1181): a stray (a cat, a dog, a small wild animal) moves into a fed town that has a pet bed, a basket
 * or a kennel for it, one at a time. Its coming lifts the town's Community once; it can be petted (Core's niche
 * {@code pet} act, Petting). When it dies another may come after a rest. The rules only; {@code world/TownPets} acts.
 */
public final class Strays {
    /** The town feature a pet bed makes ({@code exile_commons:town_features/pet_bed}). */
    public static final String BED = "pet_bed";
    /** How much a stray's coming lifts Community. */
    public static final double LIFT = 5;
    /** Days after one came before another may: strays are found, not farmed. */
    public static final long REST_DAYS = 7;
    /** The {@code lastDay} key a town's last stray is kept under. */
    public static final String LAST = "stray";

    private Strays() {}

    /** Whether a stray moves in today: a bed, a fed town, no pet living there, and the last one's rest over. */
    public static boolean movesIn(boolean bed, boolean fed, boolean hasPet, Long lastCame, long today) {
        return bed && fed && !hasPet && (lastCame == null || today - lastCame >= REST_DAYS);
    }

    /** The stray's lift to the town's Community, capped at 100. */
    public static void lift(Settlement s) {
        s.community = Math.min(100, s.community + LIFT);
    }
}
