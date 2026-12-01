package com.cybersicilian.exile.rules.hunt;

import com.cybersicilian.exile.rules.XpCurve;
import java.util.Map;

/**
 * Pelts (#1236, docs/mob-uses-and-factions.md § 1): a player's kill of a pelted species gives its pelt on a coin flip,
 * and on every kill once the killer's Hunting is mastered (the 99 unlock, "every kill gives a trophy-grade hide").
 * Dried whole, a pelt becomes a rug: five species have rugs drawn for them (Ian's call), the rest share one rug tinted
 * from the species' spawn egg.
 */
public final class PeltRules {
    private PeltRules() {}

    /** The chance a pelted kill gives its pelt before Hunting 99. */
    public static final double BASE_CHANCE = 0.5;
    /** The Hunting level from which every pelted kill gives its pelt. */
    public static final int EVERY_KILL_LEVEL = XpCurve.MAX_LEVEL;
    /** The rug every species without its own drawing uses. */
    public static final String TINTED = "tinted";

    /**
     * Species (entity type ids) with a rug of their own, and that rug's pattern name. Naturalist's tiger is the one that
     * spawns (Alex's was cut as its duplicate), so it shares the tiger's rug.
     */
    private static final Map<String, String> OWN_RUGS = Map.of(
            "alexsmobs:tiger", "tiger",
            "naturalist:tiger", "tiger",
            "alexsmobs:snow_leopard", "snow_leopard",
            "alexsmobs:gorilla", "gorilla",
            "alexsmobs:elephant", "elephant",
            "alexsmobs:rhinoceros", "rhinoceros");

    /** Whether this kill gives a pelt, for a killer at {@code huntingLevel} and a uniform {@code roll} in [0, 1). */
    public static boolean drops(int huntingLevel, double roll) {
        return huntingLevel >= EVERY_KILL_LEVEL || roll < BASE_CHANCE;
    }

    /** The rug pattern for a species: its own drawing for the big five, else {@link #TINTED}. */
    public static String pattern(String species) {
        return OWN_RUGS.getOrDefault(species, TINTED);
    }

    /** The pattern names a rug can take, {@link #TINTED} first. */
    public static java.util.List<String> patterns() {
        return java.util.List.of(TINTED, "tiger", "snow_leopard", "gorilla", "elephant", "rhinoceros");
    }
}
