package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_commons.compat.RegionTowns;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.GrowthReport;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.StockOrders;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Reserve;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.words;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.amount;
import static com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab.TOWNS;

/** Remote policy only for the player's own charters. Never open a distant chunk, warehouse or NPC town account. */
final class CouncilTowns {
    private CouncilTowns() {}

    private record Census(Town town, List<ChainReadout.Row> goods, double food, boolean sign) {
        Settlement s() { return town.settlement; }
    }

    static boolean enact(ServerPlayer p, Reserve action) {
        return SettlementData.get(p.server).town(action.town())
                .filter(t -> StockOrders.set(p, t, action.change(), false)).isPresent();
    }

    static void read(ServerPlayer p, CouncilFolio book) {
        SettlementData data = SettlementData.get(p.server);
        List<Census> surveys = new ArrayList<>();
        for (Town town : data.towns()) {
            if (!town.member(p)) continue;
            Settlement s = town.settlement;
            surveys.add(new Census(town, ChainReadout.of(s, DailyTick.goods, DailyTick.professions),
                    RegionTowns.foodDays(s), StockOrders.maySign(p, town)));
        }
        if (surveys.isEmpty()) {
            book.note(TOWNS, "Found a Town", "No Charter",
                    "Use a Charter to found a town, or join the house of a founder. Visit a Census Board for local work. "
                    + "A house can compare its towns here even when the realm has no recorded history.");
            return;
        }
        book.hasCharter = true;
        surveys.sort(Comparator.comparingDouble(Census::food).thenComparing(v -> v.s().name).thenComparing(v -> v.s().id));
        Map<UUID, Census> own = new LinkedHashMap<>();
        for (Census v : surveys) {
            own.put(v.s().id, v);
            overview(book, v, PriceBook.today(p.server, v.s()).volume().values().stream().mapToLong(Long::longValue).sum());
        }
        var known = StockOrders.knownMarkets(p);
        var routes = new CouncilRoads(p, book);
        for (Census v : surveys) {
            households(book, v);
            protection(book, v);
            for (Transport.Link road : TownLinks.linksOf(data, v.s().id)) {
                UUID id = road.a.equals(v.s().id) ? road.b : road.a;
                boolean ours = own.containsKey(id);
                data.town(id).filter(t -> ours || known.test(t)).ifPresent(t ->
                        routes.show(v.s(), t.settlement, v.goods, road, ours && v.sign));
            }
        }
    }

    private static void overview(CouncilFolio book, Census v, long volume) {
        Settlement s = v.s();
        String days = s.population() == 0 ? "No Residents" : (int) v.food + "d Food";
        String where = v.town.dimension.replace("minecraft:", "") + " · " + v.town.center.getX() + ", " + v.town.center.getZ();
        int sent = 0;
        double got = 0;
        for (var sh : TownLinks.flowsOf(s.id)) {
            if (s.id.equals(sh.from())) sent += sh.units();
            else got += sh.received();
        }
        String need = v.goods.stream().filter(r -> r.supply() > 0).findFirst()
                .map(r -> "Supply " + r.supply() + " × " + words(r.good()) + " at the Export Post."
                        + (r.shortDays() > 0 ? " Short for " + r.shortDays() + " days." : ""))
                .orElse("No outstanding stock or workshop requests.");
        book.note(TOWNS, s.name, days, where + "\n" + s.population() + " residents · " + Coins.format(s.market.treasury())
                + " in treasury.\n" + need + "\nLast Haul · " + sent + " sent · " + amount(got) + " received."
                + "\n" + volume + " units traded locally since posting."
                + (Settlement.SIMULATED.test(s) ? " Estimates exclude caravan receipts." : "")
                + (!v.sign ? " Only the founder or a house officer can change reserves here." : ""));
    }

    /** Last measured demand and the present housing survey describe different problems. */
    private static void households(CouncilFolio book, Census v) {
        Settlement s = v.s();
        var survey = GrowthReport.of(s, DailyTick.goods);
        var lowest = v.goods.stream().filter(r -> r.metPercent() >= 0)
                .min(Comparator.comparingInt(ChainReadout.Row::metPercent).thenComparing(ChainReadout.Row::good));
        String figure = lowest.map(r -> r.metPercent() + "% Met").orElse("No Report");
        String day = lowest.map(r -> "Last report · " + words(r.good()) + " met " + r.metPercent()
                + "% of household demand, the lowest share."
                + (r.metPercent() >= 100 ? "" : r.supply() > 0 ? " Supply up to " + r.supply() + " now."
                : " Stores have enough now. Check prices and what people earn."))
                .orElse("No household purchases reported yet.");
        if (lowest.isPresent() && !Settlement.SIMULATED.test(s)) {
            long[] amounts = TownWants.spentAndAlms(s);
            day += " Residents spent " + Coins.format(amounts[0]) + ". The town covered " + Coins.format(amounts[1])
                    + " in alms.";
        }
        String housing = survey.unhoused() + " unhoused · " + survey.openings() + " openings.";
        String action = survey.closed() ? "The town is closed to arrivals."
                : survey.unhoused() > 0 || survey.openings() == 0 ? "Build an available bedroom."
                : !survey.fed() ? "Replenish food." : !survey.content() ? "Improve residents’ mood."
                : "Housing, food and mood allow arrivals.";
        String growth = survey.expansion().map(e -> words(e.tier().name()) + " · "
                + (e.ready() ? "requirements met." : e.shortBy() + " more residents"
                + (e.missing().isEmpty() ? "" : " · " + String.join(", ", e.missing().stream().map(CouncilFolio::words).toList()))))
                .orElse("Highest settlement tier.");
        book.note(TOWNS, s.name + " · Households", figure, day + "\n" + housing + " " + action + "\n" + growth);
    }

    private static String keep(int n) {
        return n == Settlement.KEEP_ALL ? "all" : Integer.toString(n);
    }

    private static void protection(CouncilFolio book, Census v) {
        Settlement s = v.s();
        if (!v.sign) return;
        for (var row : v.goods) {
            var c = DailyTick.goods.get(row.good()).orElse(null);
            if (c == null) continue;
            int floor = (int) Math.ceil(s.target(c)), before = s.keep(c);
            if (row.reserve() <= floor && before <= floor) continue;
            int after = before == row.reserve() ? 0 : row.reserve();
            if (before > row.reserve() && row.reserve() <= floor) after = 0;
            if (before == after) continue;
            String good = words(c.id());
            String verb = after == 0 ? "Clear Reserve" : before < after ? "Keep One Shift" : "Reduce Reserve";
            String body = "In Storage  " + amount(row.stock()) + " " + good
                    + "\nHouseholds  " + floor + "    Next Shift  " + Math.max(0, row.reserve() - floor)
                    + "\nKeep " + keep(before) + " → " + keep(after) + " on all roads until changed. "
                    + "The household floor always applies. This changes exports only.";
            book.offer(TOWNS, s.name + " · " + good, keep(before) + " → " + keep(after), body, verb,
                    new Reserve(s.id, s.id, new ExportPlan.Revision(c.id(), before, after)));
        }
    }
}
