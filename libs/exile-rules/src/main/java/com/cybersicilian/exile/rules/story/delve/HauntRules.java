package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import java.util.List;

/**
 * Pure rules for Haunts (#3240, docs/progression/design-calls-endgame-1211.md § 1): rekindling a cleared delve at
 * increasing depths with up to {@link #MAX_OMENS} omens set in the Haunt Lantern's frame.
 *
 * <ul>
 *   <li>Re-seeding is deterministic in {@code (worldSeed, site, depth)} so the same delve at the same depth always
 *       lays the same rooms, while {@code depth + 1} varies the layout.</li>
 *   <li>Act band rises by one every two depths, capped one act past the group's own (soft gate); past Act 10
 *       (post-game), the cap lifts.</li>
 *   <li>Each socketed omen widens the hoard by one roll; the Omen of the Pact doubles the total rolls.</li>
 *   <li>Haunt cells occupy non-overlapping plot slots past the world's base delves in {@code exile_legends:delves}.</li>
 * </ul>
 */
public final class HauntRules {
    /** Maximum omens socketed into one Haunt Lantern frame. */
    public static final int MAX_OMENS = 3;
    /** Maximum progression act before the post-game cap lift. */
    public static final int MAX_ACT = 10;
    /** Plot offset reserved for base delves before Haunt cells begin. */
    public static final int HAUNT_PLOT_BASE = 256;
    private static final int HAUNT_SALT = 0x4A07;

    /** Known omen effect ids (data/exile_legends/exile/omens/*.json). */
    public static final String OMEN_LORDS = "lords";
    public static final String OMEN_UNBURIED = "unburied";
    public static final String OMEN_MAGPIE = "magpie";
    public static final String OMEN_FORMER_SELVES = "former_selves";
    public static final String OMEN_DEN = "den";
    public static final String OMEN_MIST = "mist";
    public static final String OMEN_FLOOD = "flood";
    public static final String OMEN_ASH = "ash";
    public static final String OMEN_DEPTH = "depth";
    public static final String OMEN_PACT = "pact";

    private HauntRules() {}

    /** Deterministic layout seed for a Haunt of {@code site} at {@code depth} in a world of {@code worldSeed}. */
    public static long seed(long worldSeed, int site, int depth) {
        return Dice.hash(worldSeed, site, Math.max(1, depth), HAUNT_SALT);
    }

    /** Effective depth entered when the Omen of Depth may skip one depth. */
    public static int effectiveDepth(int lanternDepth, List<String> omens) {
        int base = Math.max(1, lanternDepth);
        return hasEffect(omens, OMEN_DEPTH) ? base + 1 : base;
    }

    /**
     * Act band for a Haunt's goods and difficulty: rises by 1 every 2 depths, capped at {@code groupAct + 1} (at most
     * {@link #MAX_ACT}), or uncapped in post-game.
     */
    public static int band(int baseBand, int depth, int groupAct, boolean postGame) {
        int raw = Math.max(0, baseBand) + Math.max(0, depth) / 2;
        if (postGame) return raw;
        int cap = Math.min(MAX_ACT, Math.max(0, groupAct) + 1);
        return Math.min(raw, cap);
    }

    /** Total hoard loot rolls: base + one per socketed omen (capped at {@link #MAX_OMENS}), doubled by Pact. */
    public static int hoardRolls(int baseRolls, List<String> omens) {
        int clamped = Math.min(MAX_OMENS, omens == null ? 0 : omens.size());
        int rolls = Math.max(1, baseRolls) + clamped;
        return hasEffect(omens, OMEN_PACT) ? rolls * 2 : rolls;
    }

    /** Combined health multiplier for Haunt dead from depth and Resonance mode tier (0=Standard, 1=Hollow, 2=Dissonant). */
    public static double healthScale(int depth, int resonanceTier) {
        double depthFactor = 1.0 + 0.12 * Math.min(20, Math.max(0, depth));
        double resonanceFactor = 1.0 + 0.25 * Math.max(0, resonanceTier);
        return depthFactor * resonanceFactor;
    }

    /** Allocates a fresh non-overlapping plot index in {@code exile_legends:delves} past base delves. */
    public static int hauntPlot(int delveCount, int hauntSlot) {
        return Math.max(HAUNT_PLOT_BASE, delveCount) + Math.max(0, hauntSlot);
    }

    /** True when any omen id in {@code omens} ends with {@code effect} (matches both bare and namespaced ids). */
    public static boolean hasEffect(List<String> omens, String effect) {
        if (omens == null || omens.isEmpty() || effect == null) return false;
        for (String id : omens) {
            if (id == null) continue;
            int colon = id.indexOf(':');
            String path = colon >= 0 ? id.substring(colon + 1) : id;
            if (path.equals(effect)) return true;
        }
        return false;
    }
}
