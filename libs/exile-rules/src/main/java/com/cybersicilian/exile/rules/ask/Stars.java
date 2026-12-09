package com.cybersicilian.exile.rules.ask;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How big a job an ask is, one star to five (Ian, 2026-12-07: quests "should also have a 'star' system, indicating how
 * complex / hard the quest is - and the quality of the corresponding rewards"). Stars are worked out from the ask, never
 * hand-set, so a form can't claim more than it asks: the verb's own weight, how far it sends you, what the job is worth
 * and how little time it gives ({@link #rate}). The same stars pick the reward's step on the {@link Table}'s ladder:
 * more pay, more regard, and from three stars a gift of the giver's own goods and regard with their whole town. Every
 * source of asks can rate its asks here, so the board, the talk offer and the quest tracker show one scale. Pure.
 */
public final class Stars {
    public static final int MIN = 1, MAX = 5;

    private Stars() {
    }

    /**
     * What a rating reads.
     *
     * @param verb   the ask's kind
     * @param travel blocks the ask sends you from the giver (0 when it is done where they are)
     * @param worth  what the job is worth in copper at today's prices (the goods, or the heads at their bounty)
     * @param days   the days it stands from posting
     */
    public record Effort(Ask.Kind verb, double travel, long worth, int days) {
    }

    /**
     * How effort turns into points: each verb's own points, a point for each travel and worth threshold passed, and a
     * point for a rush ({@code days} at most {@code rushDays}). Stars are one plus the points, at most {@link #MAX}.
     */
    public record Scale(Map<Ask.Kind, Integer> verbs, List<Double> travel, List<Long> worth, int rushDays) {
        public Scale {
            verbs = Map.copyOf(verbs);
            travel = List.copyOf(travel);
            worth = List.copyOf(worth);
        }

        public static final Scale DEFAULT = new Scale(defaultVerbs(), List.of(256.0, 1024.0), List.of(100L, 400L), 2);

        private static Map<Ask.Kind, Integer> defaultVerbs() {
            Map<Ask.Kind, Integer> m = new EnumMap<>(Ask.Kind.class);
            m.put(Ask.Kind.RELIEF, 0);
            m.put(Ask.Kind.DELIVERY, 0);
            m.put(Ask.Kind.ERRAND, 1);
            m.put(Ask.Kind.HUNT, 1);
            m.put(Ask.Kind.COMMISSION, 1);
            m.put(Ask.Kind.BOUNTY, 2);
            m.put(Ask.Kind.CALLING, 2);
            m.put(Ask.Kind.UNDERTAKING, 3);
            m.put(Ask.Kind.CLEAR, 2);
            return m;
        }
    }

    /**
     * One step of the reward ladder: what the stars multiply the form's pay and regard by, the gift of the giver's goods
     * as a share of the pay (0 for none), and the regard their whole town gains (0 for none).
     */
    public record Step(int stars, double pay, double regard, double gift, int townRegard) {
    }

    /** A scale and its ladder, one step per star from one to five. */
    public record Table(Scale scale, List<Step> ladder) {
        public Table {
            ladder = List.copyOf(ladder);
            if (ladder.size() != MAX) throw new IllegalArgumentException("a ladder has " + MAX + " steps, not " + ladder.size());
            for (int i = 0; i < MAX; i++) {
                if (ladder.get(i).stars() != i + 1) throw new IllegalArgumentException("ladder step " + i + " is not " + (i + 1) + " stars");
            }
        }

        public static final Table DEFAULT = new Table(Scale.DEFAULT, List.of(
                new Step(1, 1.0, 1.0, 0.0, 0),
                new Step(2, 1.2, 1.5, 0.0, 0),
                new Step(3, 1.4, 2.0, 0.5, 0),
                new Step(4, 1.6, 2.5, 1.0, 1),
                new Step(5, 2.0, 3.0, 1.5, 2)));

        public Step step(int stars) {
            return ladder.get(clamp(stars) - 1);
        }

        public int rate(Effort e) {
            return Stars.rate(e, scale);
        }
    }

    /** The stars an ask's effort earns on a scale: one plus its points, between {@link #MIN} and {@link #MAX}. */
    public static int rate(Effort e, Scale s) {
        int points = s.verbs().getOrDefault(e.verb(), 0);
        for (double t : s.travel()) if (e.travel() > t) points++;
        for (long w : s.worth()) if (e.worth() >= w) points++;
        if (e.days() <= s.rushDays()) points++;
        return clamp(1 + points);
    }

    public static int clamp(int stars) {
        return Math.max(MIN, Math.min(MAX, stars));
    }

    /** The stars as a figure and one star ("3★"), where a row has no room for five; empty for an unrated ask. */
    public static String compact(int stars) {
        return stars <= 0 ? "" : clamp(stars) + "\u2605";
    }

    /** The stars as text: filled for the rating, hollow up to five ("★★★☆☆"); empty for an unrated ask (0). */
    public static String glyphs(int stars) {
        if (stars <= 0) return "";
        int n = clamp(stars);
        return "★".repeat(n) + "☆".repeat(MAX - n);
    }
}
