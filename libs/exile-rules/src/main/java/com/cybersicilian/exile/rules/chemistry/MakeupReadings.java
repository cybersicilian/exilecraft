package com.cybersicilian.exile.rules.chemistry;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile.rules.chemistry.Makeup.Flag;
import com.cybersicilian.exile.rules.chemistry.Makeup.Part;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * What other systems read off a {@link Makeup} (#3180), so a new item needs only its compounds: the smoke it gives when
 * worked or burnt, and what it does spread on soil. Hand-written rows in those systems' own tables still win.
 *
 * <p>Smoke: each compound that burns (a fuel) or fouls the air (a pollutant), or holds sulphur, mercury or arsenic,
 * gives smoke in proportion to its share: sulphur as sulphur dioxide, mercury and arsenic as themselves, carbon as
 * carbon dioxide and soot (7:3, the default smoke). Soil: the compounds flagged nitrogen, phosphorus or potassium add
 * that nutrient by their share, up to {@link #MOST_NUTRIENT}; acids lower the pH and bases raise it.
 */
public final class MakeupReadings {
    /** The most of one nutrient a single item adds: a pure nutrient compound (ammonia's 0.5 in the hand rows). */
    public static final double MOST_NUTRIENT = 0.5;
    /** The least nutrient share for an item to count as a fertiliser at all, so a plant with a trace isn't one. */
    public static final double LEAST_FERTILISER = 0.25;
    static final double ACID_PH = -0.4, BASE_PH = 0.8;

    private MakeupReadings() {}

    /** What an item does spread on soil: its nutrients and pH change. */
    public record Soil(SoilNutrients add, double ph) {}

    /** The smoke working or burning this gives, or empty when nothing in it smokes. */
    public static Optional<Mix> air(Makeup m) {
        Map<Compound, Double> w = new EnumMap<>(Compound.class);
        int total = total(m);
        if (total == 0) return Optional.empty();
        for (Part p : m.parts()) {
            Makeup.Compound c = p.compound();
            double share = (double) p.parts() / total;
            boolean s = c.elements().contains("S"), hg = c.elements().contains("Hg"), as = c.elements().contains("As");
            boolean burns = c.has(Flag.FUEL) || c.has(Flag.POLLUTANT);
            if (!burns && !s && !hg && !as) continue;
            if (s) w.merge(Compound.SULPHUR_DIOXIDE, share, Double::sum);
            if (hg) w.merge(Compound.MERCURY, share, Double::sum);
            if (as) w.merge(Compound.ARSENIC, share, Double::sum);
            if (burns && c.elements().contains("C")) {
                w.merge(Compound.CARBON_DIOXIDE, 0.7 * share, Double::sum);
                w.merge(Compound.SOOT, 0.3 * share, Double::sum);
            }
        }
        return w.isEmpty() ? Optional.empty() : Optional.of(Mix.of(w));
    }

    /** What this does spread on soil, or empty when it holds too little of any nutrient (and is no acid or base). */
    public static Optional<Soil> soil(Makeup m) {
        int total = total(m);
        if (total == 0) return Optional.empty();
        double n = share(m, Flag.NITROGEN, total), ph = share(m, Flag.PHOSPHORUS, total), k = share(m, Flag.POTASSIUM, total);
        double acid = share(m, Flag.ACID, total), base = share(m, Flag.BASE, total);
        if (Math.max(n, Math.max(ph, k)) < LEAST_FERTILISER && Math.max(acid, base) < LEAST_FERTILISER) return Optional.empty();
        SoilNutrients add = new SoilNutrients(MOST_NUTRIENT * n, MOST_NUTRIENT * ph, MOST_NUTRIENT * k);
        return Optional.of(new Soil(add, ACID_PH * acid + BASE_PH * base));
    }

    private static int total(Makeup m) {
        int t = 0;
        for (Part p : m.parts()) t += p.parts();
        return t;
    }

    private static double share(Makeup m, Flag f, int total) {
        int with = 0;
        for (Part p : m.parts()) if (p.compound().has(f)) with += p.parts();
        return (double) with / total;
    }
}
