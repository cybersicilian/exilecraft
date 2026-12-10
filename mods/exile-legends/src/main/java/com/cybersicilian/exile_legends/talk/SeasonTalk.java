package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile.rules.calendar.Month;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Townsfolk speak the season (docs/seasons.md § N6, #2241): the month's work where their town stands and how far its
 * stores would carry it ("On what's in store we'd eat till Longnight"), and word of a town near where grain is dear.
 * Reads Commons' town as the day left it; no state of its own.
 */
public final class SeasonTalk {
    /** How far word of dear grain carries, in blocks: as far as a rumour ({@code realm/RealmRumours}). */
    static final int REACH = 3_000;
    /** Grain is dear where a town holds less than this share of the grain it wants (its price climbs past base). */
    static final double DEAR = 0.5;
    /** Fewer days of food than this and the stores are bare. */
    static final double BARE = 3;

    private SeasonTalk() {}

    /** "It's Sowing here. Seed goes into the ground." and how the stores stand; empty for a town with no season. */
    public static Optional<Component> season(Settlement s, CommodityRegistry goods) {
        LocalSeason here = s.season;
        if (here == null) return Optional.empty();
        Reckoning r = Reckonings.FALL;
        Month now = r.months().get(here.month());
        MutableComponent line = Component.translatable("exile_legends.talk.season.work", now.name(), now.work());
        return Optional.of(line.append(" ").append(stores(here, foodDays(s, goods), r)));
    }

    /** How far {@code days} of food carry a town in {@code here}'s year: bare, till a month, or the year round. */
    static Component stores(LocalSeason here, double days, Reckoning r) {
        if (days < BARE) return Component.translatable("exile_legends.talk.season.stores.bare");
        if (days >= r.yearDays()) return Component.translatable("exile_legends.talk.season.stores.year");
        return Component.translatable("exile_legends.talk.season.stores.till", r.months().get(lastMonth(here, days, r)).name());
    }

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

    /** "Grain is dear in Saltmarsh, they say": the nearest other town in reach, in this dimension, short of grain. */
    public static Optional<Component> dearGrain(SettlementData data, SettlementData.Town here, CommodityRegistry goods) {
        Optional<Commodity> grain = goods.get("grain");
        if (grain.isEmpty()) return Optional.empty();
        double reach = (double) REACH * REACH;
        SettlementData.Town dear = null;
        double best = reach;
        for (SettlementData.Town t : data.towns()) {
            if (t == here || !t.dimension.equals(here.dimension)) continue;
            double d = t.center.distSqr(here.center);
            if (d > best || !dear(t.settlement, grain.get())) continue;
            dear = t;
            best = d;
        }
        return dear == null ? Optional.empty()
                : Optional.of(Component.translatable("exile_legends.talk.season.dear_grain", dear.settlement.name));
    }

    static boolean dear(Settlement s, Commodity grain) {
        double target = s.target(grain);
        return target > 0 && s.market.stock(grain.id()) < target * DEAR;
    }
}
