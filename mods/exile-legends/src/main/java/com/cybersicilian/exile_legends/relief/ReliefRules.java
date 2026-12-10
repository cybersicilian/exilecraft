package com.cybersicilian.exile_legends.relief;

import com.cybersicilian.exile_commons.town.Relationship;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Relief after a disaster (docs/weather.md, Relief): a wildfire, flood or tornado in a town spoils part of its stores,
 * shakes its people, and puts urgent relief asks on the notice board for what it lost. Bringing relief is the
 * warmest thing a player can do for a town, and word of it reaches the towns linked to it by road. Pure Java.
 */
public final class ReliefRules {
    /** Days a relief ask stands: help that comes late is no help. */
    public static final int RELIEF_DAYS = 4;
    /** A town struck again by the same kind within this many days is still the same disaster. */
    public static final int STRUCK_DAYS = 6;
    public static final int MIN_AMOUNT = 4;
    public static final int MAX_AMOUNT = 64;
    /** A giver who brought at least this share of a met relief ask has brought relief; less is a kindness. */
    public static final double RELIEF_SHARE = 0.25;
    /** A lapsed ask that got less than this share leaves the town feeling abandoned. */
    public static final double ABANDONED_SHARE = 0.5;
    public static final int COMMUNITY_HIT = 5;
    /** A neighbour on the road sends at most this share of what it holds above its own target... */
    public static final double AID_SHARE = 0.5;
    /** ...and all neighbours together fill at most this share of an ask: the rest is the players' to bring. */
    public static final double AID_CAP = 0.5;
    /** Standing two towns gain toward each other when one sends the other aid (TownTies). */
    public static final int AID_STANDING = 10;
    /** Standing a town loses toward each road neighbour when its relief lapses unmet (#901). */
    public static final int LAPSE_STANDING = 5;
    /** The share of every store a sacking takes (thieves' stolen stacks are gone on top). */
    public static final double SACK_SHARE = 0.15;

    /** The disasters a town can suffer, by the word the notices and the Chronicle use. */
    public enum Disaster {
        WILDFIRE("fire", List.of(new Loss("timber", 0.30), new Loss("cloth", 0.25), new Loss("grain", 0.15))),
        FLOOD("flood", List.of(new Loss("grain", 0.40), new Loss("produce", 0.30), new Loss("cloth", 0.20))),
        TORNADO("tornado", List.of(new Loss("timber", 0.25), new Loss("glass", 0.30), new Loss("stone", 0.15))),
        /**
         * A lost invasion (docs/invasions-and-defense.md, Sacked; #555, #1909): {@link #SACK_SHARE} of every store is
         * carried off, the two worst losses become relief asks (grain and timber if it had nothing). Its safety is the
         * invasion's own loss, so the sack adds none.
         */
        SACK("sack", List.of(new Loss("grain", SACK_SHARE), new Loss("timber", SACK_SHARE)));

        public final String word;
        /** What it spoils, worst-needed first; the first two become relief asks. */
        public final List<Loss> losses;

        Disaster(String word, List<Loss> losses) {
            this.word = word;
            this.losses = losses;
        }

        public static Optional<Disaster> byWord(String word) {
            for (Disaster d : values()) if (d.word.equals(word)) return Optional.of(d);
            return Optional.empty();
        }
    }

    /** A share of a commodity's stock a disaster spoils at severity 1. */
    public record Loss(String commodity, double share) {}

    /** One relief ask to post. */
    public record Need(String commodity, int amount) {}

    /** What a strike does to a town: stock lost by commodity, safety lost, and the relief it asks for. */
    public record Struck(Map<String, Integer> lost, int safetyHit, List<Need> relief) {}

    private ReliefRules() {}

    /**
     * How hard it hits. {@code size} is the event's size: a flood's rise in blocks (1 or 2), a funnel's F scale;
     * a wildfire is always 1.
     */
    public static double severity(Disaster d, int size) {
        return switch (d) {
            case WILDFIRE -> 1.0;
            case FLOOD -> 0.5 + 0.5 * Math.max(1, Math.min(2, size));
            case TORNADO -> Math.min(1.75, 0.5 + 0.25 * Math.max(0, size));
            case SACK -> 1.0;
        };
    }

    /** The strike on a town with this stock and population. */
    public static Struck strike(Disaster d, int size, Map<String, Double> stock, int population) {
        if (d == Disaster.SACK) return sack(stock, population);
        double sev = severity(d, size);
        Map<String, Integer> lost = new LinkedHashMap<>();
        for (Loss l : d.losses) {
            double have = Math.max(0, stock.getOrDefault(l.commodity(), 0.0));
            lost.put(l.commodity(), (int) Math.floor(Math.min(have, have * l.share() * sev)));
        }
        List<Need> relief = new ArrayList<>();
        for (Loss l : d.losses.subList(0, 2)) {
            int need = Math.max(lost.get(l.commodity()), (int) Math.ceil(Math.max(1, population) * sev));
            relief.add(new Need(l.commodity(), amount(need)));
        }
        return new Struck(lost, (int) Math.round(8 * sev), relief);
    }

    /**
     * A sacking: {@link #SACK_SHARE} of every commodity in stock is taken; relief asks go up for the two it lost most
     * of (by count, ties by name), else for {@link Disaster#SACK}'s own grain and timber.
     */
    static Struck sack(Map<String, Double> stock, int population) {
        Map<String, Integer> lost = new LinkedHashMap<>();
        stock.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            int n = (int) Math.floor(Math.max(0, e.getValue()) * SACK_SHARE);
            if (n > 0) lost.put(e.getKey(), n);
        });
        List<String> worst = new ArrayList<>(lost.keySet());
        worst.sort((a, b) -> Integer.compare(lost.get(b), lost.get(a)));
        for (Loss l : Disaster.SACK.losses) if (!worst.contains(l.commodity())) worst.add(l.commodity());
        List<Need> relief = new ArrayList<>();
        for (String c : worst.subList(0, 2)) {
            relief.add(new Need(c, amount(Math.max(lost.getOrDefault(c, 0), Math.max(1, population)))));
        }
        return new Struck(lost, 0, relief);
    }

    /** An ask's size: rounded up to a multiple of four, between four and sixty-four. */
    public static int amount(int n) {
        int up = (int) Math.ceil(Math.max(0, n) / 4.0) * 4;
        return Math.max(MIN_AMOUNT, Math.min(MAX_AMOUNT, up));
    }

    /**
     * How a town feels toward one giver once a relief ask closes: relief for a real share of a met ask, a kindness
     * for anything less (or any part of an ask that lapsed), nothing for nothing.
     */
    public static Optional<Relationship.Event> reward(boolean met, int gave, int amount) {
        if (gave <= 0) return Optional.empty();
        if (met && gave >= Math.ceil(amount * RELIEF_SHARE)) return Optional.of(Relationship.Event.RELIEF);
        return Optional.of(Relationship.Event.LIKED_GIFT);
    }

    /** A lapsed relief ask that got less than half of what was asked: the town was left to it. */
    public static boolean abandoned(int delivered, int amount) {
        return delivered < amount * ABANDONED_SHARE;
    }

    /**
     * What a neighbour sends toward one relief ask (#511): half its surplus over its own {@code target}, no more than
     * what is left under the aid cap once {@code aided} has come from other neighbours. Zero with no surplus.
     */
    public static int aid(double stock, double target, int askAmount, int aided) {
        double surplus = stock - target;
        if (surplus <= 0) return 0;
        int room = (int) Math.floor(askAmount * AID_CAP) - aided;
        return (int) Math.max(0, Math.min(Math.floor(surplus * AID_SHARE), room));
    }

    /** Whether a town last struck by this kind on {@code lastDay} is struck anew on {@code today}. */
    public static boolean fresh(Long lastDay, long today) {
        return lastDay == null || today - lastDay >= STRUCK_DAYS;
    }
}
