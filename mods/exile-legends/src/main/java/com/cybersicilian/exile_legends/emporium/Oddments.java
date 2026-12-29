package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.recipes.IdPatterns;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Rhev Boul's stock: a heap of random junk, after Terraria's Travelling Merchant (Ian, 2026-12-04: "a vast variety of
 * random crap ... imagine a dirt block with Infinity on it"). Each visit draws lots from every obtainable item in the
 * pack (the pool, built from the progression ledger) up to the shopper's act, and gives many of them a quirk: an
 * enchantment that has no business being there, at a level it has no business being at, a grand name, a line on
 * where it came from, or a knack: bonus levels in a skill while it's held or worn, most often one nobody asked to be
 * better at (Ian, 2026-12-05: skill-level bonuses "can also be used to supplement Rhev Boul's content layer"). Nothing
 * in it is meant to be useful; now and then something is. No Minecraft types.
 */
public final class Oddments {
    private Oddments() {}

    /** Filter before the draw so excluded items never waste a slot or consume the next-act chance. */
    static List<PoolItem> stock(List<PoolItem> ledger, List<String> exclusions) {
        IdPatterns skip = new IdPatterns(exclusions);
        return ledger.stream().filter(item -> !skip.matches(item.id())).toList();
    }

    /** An obtainable item and the act it belongs to. */
    public record PoolItem(String id, int act) {}

    /**
     * The tables a visit draws from ({@code exile/emporium/oddments.json}). {@code skills} are the skills a knack may
     * name: every skill that takes bonus levels, unless the file lists its own.
     */
    public record Tables(int lots, double enchantChance, double nameChance, double provenanceChance,
                         double nextActChance, int maxEnchantLevel, List<String> enchantments,
                         List<String> names, List<String> owners, List<String> places, List<String> provenances,
                         List<Integer> oddCounts, double knackChance, int maxKnackLevels, List<String> skills) {
        public static final Tables EMPTY = new Tables(10, 0.5, 0.4, 0.5, 0.1, 10, List.of(), List.of("{item}"),
                List.of("Somebody"), List.of("Elsewhere"), List.of(), List.of(1));

        /** Tables without knacks. */
        public Tables(int lots, double enchantChance, double nameChance, double provenanceChance, double nextActChance,
                      int maxEnchantLevel, List<String> enchantments, List<String> names, List<String> owners,
                      List<String> places, List<String> provenances, List<Integer> oddCounts) {
            this(lots, enchantChance, nameChance, provenanceChance, nextActChance, maxEnchantLevel, enchantments, names,
                    owners, places, provenances, oddCounts, 0, 0, List.of());
        }
    }

    public record Enchant(String id, int level) {}

    /** Bonus levels in a skill while the lot is held or worn. */
    public record Knack(String skill, int levels) {}

    /**
     * One lot: the item, how many, its quirks. {@code name} is a template whose {@code {item}} the caller fills with
     * the item's own name; empty when the item keeps its name.
     */
    public record Lot(String item, int count, List<Enchant> enchants, String name, String provenance, int act,
                      List<Knack> knacks) {
        /** A lot without a knack. */
        public Lot(String item, int count, List<Enchant> enchants, String name, String provenance, int act) {
            this(item, count, enchants, name, provenance, act, List.of());
        }
    }

    /** A visit's lots for a shopper in {@code act}: distinct items, at most one from the act after theirs. */
    public static List<Lot> roll(Random r, List<PoolItem> pool, Tables t, int act) {
        List<PoolItem> now = new ArrayList<>(), next = new ArrayList<>();
        for (PoolItem p : pool) {
            if (p.act() <= act) now.add(p);
            else if (p.act() == act + 1) next.add(p);
        }
        List<Lot> lots = new ArrayList<>();
        Set<String> taken = new HashSet<>();
        if (!next.isEmpty() && r.nextDouble() < t.nextActChance()) {
            PoolItem p = next.get(r.nextInt(next.size()));
            taken.add(p.id());
            lots.add(lot(r, p, t));
        }
        int tries = 0;
        while (lots.size() < t.lots() && !now.isEmpty() && tries++ < t.lots() * 8) {
            PoolItem p = now.get(r.nextInt(now.size()));
            if (taken.add(p.id())) lots.add(lot(r, p, t));
        }
        return lots;
    }

    static Lot lot(Random r, PoolItem p, Tables t) {
        List<Enchant> enchants = new ArrayList<>();
        if (!t.enchantments().isEmpty() && r.nextDouble() < t.enchantChance()) {
            int n = r.nextDouble() < 0.15 ? 2 : 1;
            for (int i = 0; i < n; i++) {
                String id = t.enchantments().get(r.nextInt(t.enchantments().size()));
                if (enchants.stream().noneMatch(e -> e.id().equals(id))) {
                    enchants.add(new Enchant(id, 1 + r.nextInt(Math.max(1, t.maxEnchantLevel()))));
                }
            }
        }
        String name = r.nextDouble() < t.nameChance() && !t.names().isEmpty() ? fill(r, pick(r, t.names()), t) : "";
        String provenance = r.nextDouble() < t.provenanceChance() && !t.provenances().isEmpty()
                ? fill(r, pick(r, t.provenances()), t) : "";
        int count = t.oddCounts().isEmpty() ? 1 : pick(r, t.oddCounts());
        List<Knack> knacks = List.of();
        if (!t.skills().isEmpty() && t.maxKnackLevels() > 0 && r.nextDouble() < t.knackChance()) {
            knacks = List.of(new Knack(pick(r, t.skills()), 1 + r.nextInt(t.maxKnackLevels())));
        }
        return new Lot(p.id(), Math.max(1, count), List.copyOf(enchants), name, provenance, p.act(), knacks);
    }

    /** Fills {@code {owner}}, {@code {place}} and {@code {num}}; leaves {@code {item}} for the caller. */
    static String fill(Random r, String template, Tables t) {
        String s = template;
        if (s.contains("{owner}")) s = s.replace("{owner}", pick(r, t.owners()));
        if (s.contains("{place}")) s = s.replace("{place}", pick(r, t.places()));
        if (s.contains("{num}")) s = s.replace("{num}", Integer.toString(2 + r.nextInt(97)));
        return s;
    }

    private static <T> T pick(Random r, List<T> list) {
        return list.get(r.nextInt(list.size()));
    }

    /**
     * What a lot costs in copper: what it would fetch in town times Rhev's markup, never under {@code floor}, and a
     * flat price by act for what no town would buy. Quirks cost extra: he knows a good story when he sells one. A
     * knack costs half again, and a tenth more for each level in it.
     */
    public static long price(long appraised, Lot lot, double markup, long floor) {
        long base = appraised > 0 ? appraised : 8L * (long) Math.pow(3, Math.max(0, lot.act()));
        double quirks = 1.0 + 0.5 * lot.enchants().size() + (lot.name().isEmpty() ? 0 : 0.5);
        for (Knack k : lot.knacks()) quirks += 0.5 + 0.1 * k.levels();
        return Math.max(floor, Math.round(base * markup * quirks));
    }
}
