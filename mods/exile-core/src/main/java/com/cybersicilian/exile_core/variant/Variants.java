package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile.rules.AffixTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Mob variants by place and act (#2182, #3373; docs/progression/terraria/enemies.md thin spots 1 and 2): Dissonant,
 * Starborn, and Apotheosis elites share one affix table keyed by act and place ({@link AffixTable}). Each act opens
 * new tricks (Act 1 burning, Act 3 charged, Act 5 shielding, Act 6 hushed, Act 8 Starborn frenzy). The rules are data
 * ({@code data/<ns>/exile/mob_variants/*.json}, {@link VariantRules}); this class has no Minecraft types so it stays
 * testable in isolation.
 */
public final class Variants {
    private Variants() {
    }

    /** The shared table: each trait one verb the fight answers, opening from its act. */
    public enum Trait {
        /** Fires a shard at its target from range before it closes (the swooper's verb). */
        SHARD_SHOT(1),
        /** Dies into two of its rule's {@code split_into} (the splitter's verb). */
        SPLIT(1),
        /** Fires a resonance bolt that sours the block it strikes into its rule's {@code sours_to} (the caster's verb). */
        SOURING_BOLT(1),
        /** Climbs any face after its target, as a spider does (the wall crawler's verb). */
        CLIMB(1),
        /** Gathers flame and sets nearby targets alight (Act 1+, #3373). */
        BURNING(1),
        /** Inflicts poison on hits and drips venom spores (Act 1+, #3425). */
        VENOMOUS(1),
        /** Builds static charge and arcs lightning to metal-armoured targets (Act 3+, #3373). */
        CHARGED(3),
        /** Hardens hide against incoming blows and holds its ground (Act 4+, #3425). */
        BULWARK(4),
        /** Raises a ward over allied monsters nearby (Act 5+, #3373). */
        SHIELDING(5),
        /** Rallies nearby packmates with swiftness and strength (Act 5+, #3425). */
        RALLYING(5),
        /** Moves without sound and shrouds itself in sculk motes (Act 6+, #3373). */
        HUSHED(6),
        /** Drains health from targets on hit to heal itself (Act 7+, #3425). */
        SIPHONING(7),
        /** Turns when hurt: below half health it quickens and hits harder, once (Act 8+ Starborn's temple-guard trick). */
        FRENZY(8),
        /** Blinks near distant targets in a violet flash (Act 8+, #3425). */
        DISPLACING(8);

        private final int minAct;

        Trait(int minAct) {
            this.minAct = minAct;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public int minAct() {
            return minAct;
        }

        public static Optional<Trait> byId(String id) {
            for (Trait t : values()) if (t.id().equals(id)) return Optional.of(t);
            return Optional.empty();
        }
    }

    /** The subset of {@code table} open at {@code act} (falling back to Act 1 defaults at Act 0). */
    public static List<Trait> forAct(List<Trait> table, int act) {
        return forAct(table, Map.of(), act);
    }

    /** The subset of {@code table} open at {@code act}, honouring per-rule overrides in {@code minActs}. */
    public static List<Trait> forAct(List<Trait> table, Map<Trait, Integer> minActs, int act) {
        int effective = Math.max(1, act);
        List<Trait> open = table.stream()
                .filter(t -> effective >= minActs.getOrDefault(t, t.minAct()))
                .toList();
        return open.isEmpty() ? List.copyOf(table) : open;
    }

    /** {@code count} distinct traits from the act-filtered subset of {@code table}, in a random order. */
    public static List<Trait> rollForAct(List<Trait> table, int act, int count, Random rng) {
        return roll(forAct(table, act), count, rng);
    }

    /** {@code count} distinct traits from the act-filtered subset of {@code table} using {@code minActs}. */
    public static List<Trait> rollForAct(List<Trait> table, Map<Trait, Integer> minActs, int act, int count, Random rng) {
        return roll(forAct(table, minActs, act), count, rng);
    }

    /** {@code count} distinct traits from {@code table}, in a random order (all of them if it holds fewer). */
    public static List<Trait> roll(List<Trait> table, int count, Random rng) {
        List<Trait> pool = new ArrayList<>(table);
        List<Trait> out = new ArrayList<>();
        while (out.size() < count && !pool.isEmpty()) out.add(pool.remove(rng.nextInt(pool.size())));
        return List.copyOf(out);
    }

    /**
     * A level moved up {@code bands} act bands ({@link com.cybersicilian.exile.rules.Scaling#ACT_BANDS}): to the same
     * place in the higher band, at most the top band's.
     */
    public static int bandUp(int level, int bands) {
        return AffixTable.bandUp(level, bands);
    }
}
