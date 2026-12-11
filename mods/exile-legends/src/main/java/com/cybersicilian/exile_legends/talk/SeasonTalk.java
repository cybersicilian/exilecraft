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
 * Reads Commons' town as the day left it; no state of its own. The arithmetic is in {@link SeasonStores}.
 */
public final class SeasonTalk {
    /** How far word of dear grain carries, in blocks: as far as a rumour ({@code realm/RealmRumours}). */
    static final int REACH = 3_000;

    private SeasonTalk() {}

    /** "It's Sowing here. Seed goes into the ground." and how the stores stand; empty for a town with no season. */
    public static Optional<Component> season(Settlement s, CommodityRegistry goods) {
        LocalSeason here = s.season;
        if (here == null) return Optional.empty();
        Reckoning r = Reckonings.FALL;
        Month now = r.months().get(here.month());
        MutableComponent line = Component.translatable("exile_legends.talk.season.work", now.name(), now.work());
        return Optional.of(line.append(" ").append(stores(here, SeasonStores.foodDays(s, goods), r)));
    }

    /** How far {@code days} of food carry a town in {@code here}'s year: bare, till a month, or the year round. */
    static Component stores(LocalSeason here, double days, Reckoning r) {
        if (days < SeasonStores.BARE) return Component.translatable("exile_legends.talk.season.stores.bare");
        if (days >= r.yearDays()) return Component.translatable("exile_legends.talk.season.stores.year");
        return Component.translatable("exile_legends.talk.season.stores.till", r.months().get(SeasonStores.lastMonth(here, days, r)).name());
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
            if (d > best || !SeasonStores.dear(t.settlement, grain.get())) continue;
            dear = t;
            best = d;
        }
        return dear == null ? Optional.empty()
                : Optional.of(Component.translatable("exile_legends.talk.season.dear_grain", dear.settlement.name));
    }
}
