package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Settlement;

/**
 * The pure arithmetic behind {@link SeasonTalk}: how long a town's food lasts, the month it runs out in, and whether
 * grain is dear. No Minecraft types, so the unit tests load it without the game (#3213: {@code SeasonTalk} itself
 * reads {@code BlockPos} and {@code Component}, which the plain test classpath lacks).
 */
public final class SeasonStores {
    /** Grain is dear where a town holds less than this share of the grain it wants (its price climbs past base). */
    static final double DEAR = 0.5;
    /** Fewer days of food than this and the stores are bare. */
    static final double BARE = 3;

    private SeasonStores() {}

    /** The month in which {@code days} of food, eaten from today in {@code here}'s year, run out. */
    static int lastMonth(LocalSeason here, double days, Reckoning r) {
        int perMonth = r.daysPerMonth();
        double into = here.dayOfYear() - (double) here.month() * perMonth;
        return Math.floorMod(here.month() + (int) ((into + days) / perMonth), r.months().size());
    }

    /**
     * Days the town's food would last with nothing coming in: every food it holds, the preserved stores too, at one
     * unit a head a day, as {@code Settlement} shares it out. Infinite in an empty town.
     */
    public static double foodDays(Settlement s, CommodityRegistry goods) {
        int people = s.population();
        if (people <= 0) return Double.POSITIVE_INFINITY;
        double food = goods.all().stream().filter(Commodity::food).mapToDouble(c -> s.market.stock(c.id())).sum();
        return food / people;
    }

    /** Whether {@code s} holds less than {@link #DEAR} of the grain it wants. */
    static boolean dear(Settlement s, Commodity grain) {
        double target = s.target(grain);
        return target > 0 && s.market.stock(grain.id()) < target * DEAR;
    }
}
