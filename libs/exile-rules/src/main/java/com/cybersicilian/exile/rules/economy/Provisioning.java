package com.cybersicilian.exile.rules.economy;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * A town's day of using goods, and what it did for each person (docs/economy.md § A day's use). Pure: the town's
 * stores are reached through a {@link Larder}, so Commons' market, the off-screen rules or a test can stand behind it.
 *
 * <p>Each good is taken along its {@link DemandCurve} at today's price, as far as the stores reach. What each person
 * got of what they wanted makes their {@link Content}: how well their needs and their wants were met, which moves their
 * mood ({@link #mood}).
 */
public final class Provisioning {
    /** Mood lost when every need of a person goes unmet, and gained when every want is met. */
    public static final double NEED_PENALTY = 12;
    public static final double WANT_BONUS = 6;
    /** Days of a town's need a shopkeeper keeps back from sale: the last of the bread is for the town. */
    public static final double RESERVE_DAYS = 1;

    /** A town's stores of goods, and each good's price as a ratio to its base value. */
    public interface Larder {
        double stock(String good);

        void take(String good, double units);

        /** Today's price of {@code good} over its base value (1 at target stock, more when short). */
        double ratio(String good);
    }

    /**
     * What a day's use did: units taken of each good, and the share of each good's portion that was met (1 when
     * people took all they wanted at base price, less when it was short or dear).
     */
    public record Day(Map<String, Double> taken, Map<String, Double> met) {
        public Day {
            taken = Map.copyOf(taken);
            met = Map.copyOf(met);
        }

        public double met(String good) {
            return met.getOrDefault(good, 1.0);
        }
    }

    /** How well one person's needs and wants were met today, each 0 to 1; a kind they have none of counts as met. */
    public record Content(double needs, double wants, boolean hasWants) {
        public static final Content NEUTRAL = new Content(1, 0, false);
    }

    private Provisioning() {
    }

    /** Everyone's appetites added up. */
    public static Appetite total(Collection<Appetite> people) {
        Appetite sum = Appetite.NONE;
        for (Appetite a : people) sum = sum.plus(a);
        return sum;
    }

    /**
     * One day's use of every good in {@code town} that {@code counted} lets through (Commons feeds people by its own
     * meal rules, so it leaves food out). Takes from the larder and returns what was taken and met.
     */
    public static Day day(Appetite town, Larder larder, Predicate<String> counted) {
        Map<String, Double> taken = new TreeMap<>();
        Map<String, Double> met = new TreeMap<>();
        town.forEach((good, p) -> {
            if (!counted.test(good) || p.perDay() <= 0) return;
            double wanted = DemandCurve.taken(p, larder.ratio(good));
            double got = Math.max(0, Math.min(wanted, larder.stock(good)));
            if (got > 0) larder.take(good, got);
            taken.put(good, got);
            met.put(good, Math.min(1, got / p.perDay()));
        });
        return new Day(taken, met);
    }

    /** What the day did for one person: the mean share met over the goods they need, and over those they want. */
    public static Content content(Appetite person, Day day) {
        double needs = 0, wants = 0;
        int n = 0, w = 0;
        for (var e : person.portions().entrySet()) {
            if (!day.met().containsKey(e.getKey()) || e.getValue().perDay() <= 0) continue;
            double m = day.met(e.getKey());
            if (e.getValue().kind() == Appetite.Kind.NEED) {
                needs += m;
                n++;
            } else {
                wants += m;
                w++;
            }
        }
        return new Content(n == 0 ? 1 : needs / n, w == 0 ? 0 : wants / w, w > 0);
    }

    /** The mood a day's content is worth: lost for needs unmet, gained for wants met. */
    public static double mood(Content c) {
        return -NEED_PENALTY * (1 - c.needs()) + WANT_BONUS * c.wants();
    }

    /** Units of a good a shop keeps back from sale for the town: a day of its need, nothing of a want. */
    public static double reserve(Appetite.Portion townPortion) {
        if (townPortion == null || townPortion.kind() != Appetite.Kind.NEED) return 0;
        return townPortion.perDay() * RESERVE_DAYS;
    }
}
