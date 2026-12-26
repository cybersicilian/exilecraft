package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;

/** A person can take a load along an open link. This creates no automatic hauling or remote inventory. */
final class CarryRoute {
    private CarryRoute() {}

    private static double food(Settlement s) {
        return DailyTick.goods.all().stream().filter(Commodity::food).mapToDouble(c -> s.market.stock(c.id())).sum();
    }

    private static double meals(Settlement s) {
        return Settlement.GROW_FOOD_DAYS * Math.max(1, s.population());
    }

    static int surplus(double stock, double keep, double target, double reserve, double foodMargin) {
        double extra = Math.min(stock - Math.max(keep, Math.max(target, reserve)), foodMargin);
        return extra > 0 ? (int) Math.floor(extra) : 0;
    }

    static int spare(Settlement home, Commodity c) {
        return surplus(home.market.stock(c.id()), home.keep(c), home.target(c), TownWants.reserve(home, c),
                c.food() ? food(home) - meals(home) : Double.POSITIVE_INFINITY);
    }

    /**
     * A hand-carried load never teleports or draws from automated freight. All carriers on a link together have
     * at most one day's rated capacity in transit. A toll needs a recipient, so for now only free routes can post.
     */
    static int room(SettlementData data, Errands book, Settlement home, Settlement dest, long today) {
        if (home.id.equals(dest.id)) return 0;
        TownTrade.Terms terms = TownTrade.law().terms(TownTrade.stall(home), TownTrade.stall(dest));
        if (!terms.open() || terms.tollPerUnit() != 0 || terms.tollPermille() != 0) return 0;
        int capacity = TownLinks.linksOf(data, home.id).stream()
                .filter(l -> l.inRange() && (l.a.equals(dest.id) || l.b.equals(dest.id)))
                .mapToInt(l -> (int) Math.floor(l.built.cargoPerDay)).max().orElse(0);
        return Math.max(0, capacity - book.travelling(home.id, dest.id, today));
    }

    static int missing(double target, double stock, int incoming) {
        return (int) Math.max(0, Math.ceil(target - stock - Math.max(0, incoming)));
    }

    static int gap(Errands book, Settlement town, Commodity c, long today) {
        if (c.food()) return missing(meals(town), food(town), inbound(book, town, today));
        return missing(town.target(c), town.market.stock(c.id()), book.incoming(town.id, today, c.id()::equals));
    }

    /** A household eats all food together. A low stock of one kind alone does not demonstrate hunger. */
    private static int inbound(Errands book, Settlement town, long day) {
        return book.incoming(town.id, day, id -> DailyTick.goods.get(id).filter(Commodity::food).isPresent());
    }

    static long pay(Errands book, Settlement town, Townsperson person, long today) {
        return book.unpledged(town.id, person.id, today, person.purse);
    }

    static boolean canDepart(SettlementData data, Errands book, long today, SettlementData.Town home,
                             SettlementData.Town to, Commodity c, int quantity) {
        if (quantity <= 0 || home.settlement.id.equals(to.settlement.id) || !home.dimension.equals(to.dimension)
                || spare(home.settlement, c) < quantity) return false;
        return room(data, book, home.settlement, to.settlement, today) >= quantity
                && gap(book, to.settlement, c, today) >= quantity;
    }

    /** Keep the existing person's goods list, eligibility, pay and stars. Only measure the lot differently. */
    static Optional<Errand> provisions(ServerLevel level, SettlementData.Town home, List<SettlementData.Town> near,
            Townsperson giver, Errand.Template form, long today, Set<String> tags, int regard, Stars.Table stars) {
        if (!form.open(tags, regard) || !form.goods().isEmpty() && !form.goods().contains("grain")) return Optional.empty();
        Commodity grain = DailyTick.goods.get("grain").orElse(null);
        if (grain == null || !grain.food() || !(form.below() > 0.0)) return Optional.empty();
        int available = Math.min(64, spare(home.settlement, grain));
        if (available <= 0) return Optional.empty();
        available = Math.min(available, CarryTransfer.available(level, home, grain.id(), false).getCount());
        if (available <= 0) return Optional.empty();
        SettlementData data = SettlementData.get(level.getServer());
        Errands book = Errands.get(level.getServer());
        long posted = Errand.posted(today, form.days());
        List<Errand> choices = new ArrayList<>();
        for (SettlementData.Town other : near) {
            Settlement town = other.settlement;
            double need = meals(town);
            double supply = food(town) + inbound(book, town, today);
            if (town.population() <= 0 || supply >= need * form.below() || TownWants.perDay(town, grain) <= 0) continue;
            int count = Math.min(Math.min(available, missing(need, supply, 0)),
                    room(data, book, home.settlement, town, today));
            if (count <= 0) continue;
            Optional<Townsperson> who = Errand.pick(town.people.stream()
                    .filter(p -> !p.isChild(today) && pay(book, town, p, today) > 0 && !Absences.away(town, p)).toList(),
                    giver.id, posted, 8);
            if (who.isEmpty()) continue;
            long unit = town.market.price(grain, town.target(grain));
            var shortfall = new Errand.Shortage(grain.id(), supply / need, TownWants.perDay(town, grain), unit);
            Errand.compileCarry(form, shortfall, giver.id, home.settlement.id, town.id, who.get().id,
                    Math.sqrt(other.center.distSqr(home.center)), pay(book, town, who.get(), today),
                    today, tags, regard, stars, count)
                    .filter(e -> e.pay() > 0).ifPresent(choices::add);
        }
        return Errand.pick(choices, giver.id, posted, TownErrands.SPREAD);
    }
}
