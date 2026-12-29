package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.function.Predicate;

/** The town counter shares the usual stock and prices, even before there is a permanent shop. */
public final class LocalMarket {
    public static final int UNITS = 8, KINDS = 2;

    private LocalMarket() {}

    /** One local adult in ledger order. Prefer a free hand to a worker with a trade. */
    public static Townsperson keeper(Settlement s) {
        Townsperson worker = null;
        for (Townsperson p : s.people) {
            if (p.isChild(s.day) || p.isSpecialist() || p.employed() || p.post != null || Duties.is(p.profession)) continue;
            if (Absences.away(s, p)) continue;
            if (p.profession == null) return p;
            if (worker == null) worker = p;
        }
        return worker;
    }

    /** Only at natural founding. Each of two local staples starts with one basket, with no money issued. */
    public static void provision(Settlement s, RegionalStaples.Staples land, CommodityRegistry goods,
                                 Predicate<String> available) {
        var choices = new LinkedHashSet<>(land.cheap());
        choices.addAll(RegionalStaples.FALLBACK);
        int left = KINDS;
        for (String id : choices) {
            Commodity c = goods.get(id).orElse(null);
            if (c == null || c.minTier() != Tier.HAMLET || !available.test(id)) continue;
            s.market.addStock(id, UNITS);
            if (--left == 0) break;
        }
    }

    /** Number of units missing for today's reserve, and the fraction already supplied. */
    public record Need(String good, int missing, double fill) {}

    public static Optional<Need> need(Settlement s, CommodityRegistry goods, Predicate<String> available) {
        Need worst = null;
        for (Commodity c : goods.all()) {
            double reserve = TownWants.reserve(s, c), stock = s.market.stock(c.id());
            if (reserve <= 0 || stock >= reserve || worst != null && stock / reserve >= worst.fill()) continue;
            if (available.test(c.id())) worst = new Need(c.id(), (int) Math.ceil(reserve - stock), stock / reserve);
        }
        return Optional.ofNullable(worst);
    }

    /** One basket cannot put the same good on both sides of the counter. */
    public static boolean offers(double stock, double target, double reserve, boolean counter) {
        return stock - (counter ? reserve : Math.max(target, reserve)) >= 1;
    }

    /** A thin treasury can still buy a smaller lot. Never promise more than the treasury holds. */
    public static Optional<ShopLots.Lot> bid(Settlement s, Commodity c, int stack, boolean exact) {
        if (s.market.treasury() <= 0) return Optional.empty();
        double target = s.target(c);
        for (int n = Math.min(UNITS, stack); n > 0; n--) {
            var lot = ShopLots.buys(s.market, c, target, n, exact);
            if (lot.isPresent()) return lot;
        }
        return Optional.empty();
    }
}
