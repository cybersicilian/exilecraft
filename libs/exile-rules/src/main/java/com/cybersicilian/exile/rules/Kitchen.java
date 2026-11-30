package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.function.Function;
import java.util.Set;

/**
 * The built kitchen (food tab: Building a kitchen): the {@link Workshop} around the Cook's Table. Touching appliances,
 * counters and cupboards join into one kitchen, which the table reads. A dish lists the appliance kinds it needs; a
 * kitchen missing one cannot make it at the table (you make that step by hand at its own station), and a kitchen with
 * more kinds cooks faster. Bigger dishes need a bigger grid ring, which comes with Cooking level.
 */
public final class Kitchen {
    private Kitchen() {}

    public static Workshop.Layout scan(Pos table, Function<Pos, Set<String>> kindsAt, int maxBlocks) {
        return Workshop.scan(table, kindsAt, maxBlocks);
    }

    /** Whether the table can make a dish needing {@code needs} at grid ring {@code ring}, for a cook at this base level. */
    public static Workshop.Verdict check(Workshop.Layout kitchen, Collection<String> needs, int ring, int baseCookingLevel) {
        return Workshop.check(kitchen, needs, ring, Cuisine.kitchenRing(baseCookingLevel));
    }

    /** The kinds a dish needs that the kitchen lacks. */
    public static Set<String> missing(Workshop.Layout kitchen, Collection<String> needs) {
        return Workshop.missing(kitchen, needs);
    }

    /** How long the table takes over a dish: each appliance kind past the first cuts the time, down to a floor. */
    public static double cookSeconds(double baseSeconds, Workshop.Layout kitchen, FoodConfig cfg) {
        return Workshop.workSeconds(baseSeconds, kitchen, cfg.speedPerAppliance(), cfg.minTimeFactor());
    }
}
