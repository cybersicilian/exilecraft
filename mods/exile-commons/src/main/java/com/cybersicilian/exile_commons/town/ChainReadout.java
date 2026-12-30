package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.WorkshopCatalog.Batch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The post, town hall and field exchange all read the same projected shift. Made is constrained output,
 * used is demand (household baskets and requested inputs), not a claim about what was actually eaten.
 * A linked town's workshop figures are estimates only. Its database owns the day and caravan receipts.
 */
public final class ChainReadout {
    private static final double EPS = 1e-6;

    /** Supply is the whole-item gap to today's household stock target or the shift's inputs, whichever is larger.
     * Reserve protects the household target plus one shift of inputs from exports. It never requests an import.
     * Met is the share of household demand served on the last reported day, or -1 without an observation. */
    public record Row(String good, double made, double used, double stock, int makers, String openTrade,
                      SupplyCause cause, String subject, int supply, int reserve, int shortDays, int metPercent) {
        public double net() { return made - used; }
        public boolean surplus() { return net() > EPS; }
        public boolean deficit() { return net() < -EPS; }
        public String focus() { return cause == SupplyCause.INPUT ? subject : good; }
        public int load(int held, int queued) { return Math.max(0, Math.min(held, supply - Math.max(0, queued))); }
    }

    private ChainReadout() {}

    public static List<Row> of(Settlement s, CommodityRegistry goods, Map<String, Profession> professions) {
        var forecast = new WorkshopDay.Forecast();
        Market stock = new Market(s.market.treasury());
        s.market.stockView().forEach(stock::setStock);
        s.spoil(goods, stock);
        Map<String, Double> made = WorkshopDay.run(s, goods, professions, stock, forecast);
        Set<String> ids = new LinkedHashSet<>();
        for (Commodity c : goods.all()) {
            if (c.minTier().ordinal() <= s.tier.ordinal() || s.market.stock(c.id()) > EPS || s.keep(c) > 0) ids.add(c.id());
        }
        ids.addAll(made.keySet());
        ids.addAll(forecast.inputs.keySet());
        ids.addAll(forecast.bottleneck.keySet());
        ids.addAll(forecast.missingRoom.keySet());
        ids.addAll(forecast.physical.keySet());

        // Resolve the season and room availability once per trade, even in a town with many shortages.
        Map<String, Profession> producers = new HashMap<>();
        for (Profession p : professions.values()) {
            var work = s.today(goods, p);
            if (work.getValue() <= EPS) continue;
            producers.merge(work.getKey(), p, (a, b) -> better(s, forecast, a, b));
        }
        Map<String, Batch> orders = new HashMap<>();
        for (Batch b : goods.workshops().batches()) orders.put(b.product(), b);
        var shortages = TownWants.shortDays(s);
        var met = TownWants.lastDay(s).met();
        List<Row> rows = new ArrayList<>(ids.size());
        for (String id : ids) {
            Commodity c = goods.get(id).orElse(null);
            double have = s.market.stock(id), output = made.getOrDefault(id, 0.0);
            double inputs = forecast.inputs.getOrDefault(id, 0.0);
            double demand = inputs + (c == null ? 0 : TownWants.perDay(s, c));
            double target = c == null ? 0 : s.target(c);
            double gap = forecast.shortfall.getOrDefault(id, 0.0);
            double survives = c == null || gap <= EPS ? 1 : 1 - s.spoilShare(c);
            int supply = units(Math.max(target - have, survives > EPS ? gap / survives : 0));
            int reserve = Math.min(Settlement.KEEP_ALL, units(target + inputs));
            int hands = forecast.hands.getOrDefault(id, 0);
            boolean shortGood = output + EPS < demand || (demand > EPS && have < target && hands == 0);
            Profession job = shortGood ? producers.get(id) : null;
            Batch batch = orders.get(id);
            String trade = job == null ? "" : job.id();
            SupplyCause cause = SupplyCause.NONE;
            String subject = "";
            if (forecast.bottleneck.containsKey(id)) {
                cause = SupplyCause.INPUT;
                subject = forecast.bottleneck.get(id);
            } else if (forecast.missingRoom.containsKey(id)) {
                cause = SupplyCause.ROOM;
                subject = forecast.missingRoom.get(id);
            } else if (forecast.physical.containsKey(id)) {
                cause = SupplyCause.PHYSICAL;
                subject = forecast.physical.get(id);
            } else if (batch != null && c != null && c.minTier().compareTo(s.tier) <= 0
                    && output <= EPS && have + EPS < Math.max(target, c.orderSize())) {
                trade = batch.trade();
                subject = trade;
                if (s.jobs.closed(trade)) cause = SupplyCause.CLOSED;
                else if (s.rooms.getOrDefault(batch.room(), 0) <= 0) {
                    cause = SupplyCause.ROOM;
                    subject = batch.room().id();
                } else if (Settlement.REAL_WORK.test(s, trade)) cause = SupplyCause.PHYSICAL;
                else cause = forecast.busy.containsKey(id) ? SupplyCause.BUSY : SupplyCause.STAFF;
            } else if (job != null) {
                if (s.jobs.closed(job.id())) {
                    cause = SupplyCause.CLOSED;
                    subject = job.id();
                } else if (!free(s, job, forecast)) {
                    cause = SupplyCause.ROOM;
                    subject = job.workRoom().id();
                } else {
                    cause = SupplyCause.STAFF;
                    subject = job.id();
                }
            }
            rows.add(new Row(id, output, demand, have, hands, trade, cause, subject,
                    supply, reserve, shortages.getOrDefault(id, 0),
                    met.containsKey(id) ? Math.clamp((int) Math.floor(100 * met.get(id) + EPS), 0, 100) : -1));
        }
        rows.sort(Comparator.comparingInt((Row r) -> r.shortDays > 0 ? 0 : r.cause == SupplyCause.INPUT ? 1
                : r.supply > 0 ? 2 : r.deficit() ? 3 : r.made > EPS || r.used > EPS || r.stock > EPS ? 4 : 5)
                .thenComparing(Comparator.comparingInt(Row::shortDays).reversed())
                .thenComparingDouble(Row::net).thenComparing(Row::good));
        return List.copyOf(rows);
    }

    private static int units(double amount) { return (int) Math.ceil(Math.max(0, amount - EPS)); }

    private static boolean free(Settlement s, Profession job, WorkshopDay.Forecast f) {
        return f.seats.getOrDefault(job.workRoom(), 0) < s.rooms.getOrDefault(job.workRoom(), 0) * Settlement.WORKERS_PER_ROOM;
    }

    private static Profession better(Settlement s, WorkshopDay.Forecast f, Profession a, Profession b) {
        int first = (s.jobs.closed(a.id()) ? 0 : 2) + (free(s, a, f) ? 1 : 0);
        int second = (s.jobs.closed(b.id()) ? 0 : 2) + (free(s, b, f) ? 1 : 0);
        return second > first || second == first && b.id().compareTo(a.id()) < 0 ? b : a;
    }
}
