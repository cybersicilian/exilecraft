package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Pure act-keyed mob affix table (#3373; docs/inspiration/2026-12-06-mobs-for-scaling.md § P1 and § 3 row 1).
 *
 * <p>Folds Dissonant, Starborn, and Apotheosis elited rolls into one shared table keyed by act and place: base
 * Dissonant traits, {@link Affix#BURNING}, and {@link Affix#VENOMOUS} open from Act 1, {@link Affix#CHARGED} opens in
 * Act 3, {@link Affix#BULWARK} in Act 4, {@link Affix#SHIELDING} and {@link Affix#RALLYING} in Act 5,
 * {@link Affix#HUSHED} in Act 6, {@link Affix#SIPHONING} in Act 7, and {@link Affix#FRENZY} and
 * {@link Affix#DISPLACING} in Act 8.
 */
public final class AffixTable {
    private AffixTable() {}

    /** Every affix in the shared table and the act where it opens. */
    public enum Affix {
        SHARD_SHOT("shard_shot", 1),
        SPLIT("split", 1),
        SOURING_BOLT("souring_bolt", 1),
        CLIMB("climb", 1),
        BURNING("burning", 1),
        VENOMOUS("venomous", 1),
        CHARGED("charged", 3),
        BULWARK("bulwark", 4),
        SHIELDING("shielding", 5),
        RALLYING("rallying", 5),
        HUSHED("hushed", 6),
        SIPHONING("siphoning", 7),
        FRENZY("frenzy", 8),
        DISPLACING("displacing", 8);

        private final String id;
        private final int minAct;

        Affix(String id, int minAct) {
            this.id = id;
            this.minAct = minAct;
        }

        public String id() { return id; }

        public int minAct() { return minAct; }

        public static Optional<Affix> byId(String id) {
            String key = id.toLowerCase(Locale.ROOT);
            for (Affix a : values()) if (a.id.equals(key)) return Optional.of(a);
            return Optional.empty();
        }
    }

    /** One affix entry with its minimum act gate. */
    public record Entry(Affix affix, int minAct) {
        public boolean opensAt(int act) { return act >= minAct; }

        public static Entry of(Affix affix) { return new Entry(affix, affix.minAct()); }
    }

    /** One row of the unified affix table, corresponding to a rule in {@code mob_variants/*.json}. */
    public record Row(String variant, List<Entry> entries, int rolls, String blocks, String biomes, String flag,
                      boolean night, String afterFlag, int afterRolls, int bandUp, boolean glow, String splitInto,
                      String soursTo, String drop, boolean apothic) {
        public List<Affix> availableAt(int act) { return filterByAct(entries, act); }

        public List<Affix> rollAt(int act, int count, Random rng) { return roll(availableAt(act), count, rng); }
    }

    /** The affixes from {@code entries} open at {@code act} (an un-leveled Act 0 target still sees Act 1 entries). */
    public static List<Affix> filterByAct(List<Entry> entries, int act) {
        int effective = Math.max(1, act);
        List<Affix> open = entries.stream().filter(e -> e.opensAt(effective)).map(Entry::affix).toList();
        return open.isEmpty() ? entries.stream().map(Entry::affix).toList() : open;
    }

    /** Picks up to {@code count} distinct elements from {@code pool} in random order. */
    public static <T> List<T> roll(List<T> pool, int count, Random rng) {
        List<T> bag = new ArrayList<>(pool);
        List<T> out = new ArrayList<>();
        while (out.size() < count && !bag.isEmpty()) out.add(bag.remove(rng.nextInt(bag.size())));
        return List.copyOf(out);
    }

    /**
     * A level moved up {@code bands} act bands ({@link Scaling#ACT_BANDS}): to the same place in the higher band, at
     * most the top band's max.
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
