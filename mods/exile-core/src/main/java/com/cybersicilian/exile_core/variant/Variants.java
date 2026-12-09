package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile.rules.Scaling;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Mob variants by place and act (#2182; docs/progression/terraria/enemies.md thin spots 1 and 2): one trait table, two
 * rules. A monster spawned on Dissonance ground comes <b>Dissonant</b>; after the Seal breaks, night spawns everywhere
 * and every spawn in the Starwake come <b>Starborn</b>. Each rolls its traits from its rule's list of the shared
 * {@link Trait} table; Starborn also comes a band up and glowing. The rules are data
 * ({@code data/<ns>/exile/mob_variants/*.json}, {@link VariantRules}); this class is their arithmetic, with no Minecraft
 * types, so it is tested on its own.
 */
public final class Variants {
    private Variants() {
    }

    /** The shared table: each trait one verb the fight answers. */
    public enum Trait {
        /** Fires a shard at its target from range before it closes (the swooper's verb). */
        SHARD_SHOT,
        /** Dies into two of its rule's {@code split_into} (the splitter's verb). */
        SPLIT,
        /** Fires a resonance bolt that sours the block it strikes into its rule's {@code sours_to} (the caster's verb). */
        SOURING_BOLT,
        /** Climbs any face after its target, as a spider does (the wall crawler's verb). */
        CLIMB,
        /** Turns when hurt: below half health it quickens and hits harder, once (Starborn's temple-guard trick). */
        FRENZY;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Optional<Trait> byId(String id) {
            for (Trait t : values()) if (t.id().equals(id)) return Optional.of(t);
            return Optional.empty();
        }
    }

    /** {@code count} distinct traits from {@code table}, in a random order (all of them if it holds fewer). */
    public static List<Trait> roll(List<Trait> table, int count, Random rng) {
        List<Trait> pool = new ArrayList<>(table);
        List<Trait> out = new ArrayList<>();
        while (out.size() < count && !pool.isEmpty()) out.add(pool.remove(rng.nextInt(pool.size())));
        return List.copyOf(out);
    }

    /**
     * A level moved up {@code bands} act bands ({@link Scaling#ACT_BANDS}): to the same place in the higher band, at
     * most the top band's.
     */
    public static int bandUp(int level, int bands) {
        if (bands <= 0) return level;
        int[][] b = Scaling.ACT_BANDS;
        int act = Scaling.actForLevel(level);
        int to = Math.min(b.length - 1, act + bands);
        double at = (level - b[act][0]) / (double) Math.max(1, b[act][1] - b[act][0]);
        int out = (int) Math.round(b[to][0] + Math.max(0, Math.min(1, at)) * (b[to][1] - b[to][0]));
        return Math.max(level, Math.min(Scaling.MAX_LEVEL, out));
    }
}
