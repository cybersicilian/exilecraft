package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * A loaded town kept in step with the economy's database, which runs it (docs/economy.md § What runs where): what
 * the game's players changed here goes up as deltas, and the database's stores, treasury and purses come back down.
 * Each town remembers the figures it last took from the database (its base); whatever differs from that now is the
 * players' doing. Pure: no Minecraft types.
 */
final class EconomySync {
    private EconomySync() {
    }

    /**
     * A town's stores, treasury and purses, how well the database's day met each person ({@code met}), and the share
     * of each good its last full day met ({@code goods}, #2862). The last two are read back only: the database alone
     * works them out, so they never go up as a delta.
     */
    record Figures(Map<String, Double> stock, long treasury, Map<UUID, Long> purses, Map<UUID, Met> met,
                   Map<String, Double> goods) {
        static Figures of(Settlement s) {
            Map<UUID, Long> purses = new HashMap<>();
            for (Townsperson p : s.people) purses.put(p.id, p.purse);
            return new Figures(Map.copyOf(s.market.stockView()), s.market.treasury(), purses, Map.of(), Map.of());
        }
    }

    /**
     * One person's day in the database ({@code econ_person}): the share of their needs and wants their market hour met,
     * and how fed they went. A share below zero is not known yet (before their first market hour): left out.
     */
    record Met(double needs, double wants, double fed) {
        boolean known() {
            return needs >= 0 && fed >= 0;
        }
    }

    /** Someone the realm's season killed in a town the database runs ({@code econ_gone}, #2321), and how. */
    record Gone(UUID town, UUID person, String how) {
    }

    /** The database's dead, from its {@code econ_gone} rows. */
    static List<Gone> gone(List<Map<String, Object>> rows) {
        return rows.stream().map(g -> new Gone(id(g.get("town")), id(g.get("person")), String.valueOf(g.get("how")))).toList();
    }

    /**
     * A person's town day in the database ({@code econ_person}, #2324): the town it has them in, their five needs as
     * its dawn settled them, and whether the bedroom they sleep in is their own.
     */
    record Day(UUID town, double food, double home, double work, double safety, double community, boolean ownRoom) {
    }

    /**
     * The people whose town day the database runs, by id: those whose needs it has settled. A module from before #2324
     * has no such columns, and a game that sent no {@code home} leaves them unknown (below zero): neither is here.
     */
    static Map<UUID, Day> days(List<Map<String, Object>> people) {
        Map<UUID, Day> out = new HashMap<>();
        for (Map<String, Object> p : people) {
            if (share(p.get("need_food")) < 0) continue;
            out.put(id(p.get("person")), new Day(id(p.get("town")), share(p.get("need_food")), share(p.get("need_home")),
                    share(p.get("need_work")), share(p.get("need_safety")), share(p.get("need_community")),
                    !"false".equalsIgnoreCase(String.valueOf(p.get("own_room")))));
        }
        return out;
    }

    /**
     * Sets a town's people to the needs the database settled, and gives a grown child the bedroom its dawn gave them.
     * True when the database runs this town's day (it had at least one of its people).
     */
    static boolean settle(Settlement s, Map<UUID, Day> days) {
        boolean any = false;
        for (Townsperson p : s.people) {
            Day d = days.get(p.id);
            if (d == null || !d.town().equals(s.id)) continue;
            any = true;
            p.needs.food = d.food();
            p.needs.home = d.home();
            p.needs.work = d.work();
            p.needs.safety = d.safety();
            p.needs.community = d.community();
            if (d.ownRoom() && !p.ownsBedroom) {
                p.ownsBedroom = true;
                s.freeBedrooms = Math.max(0, s.freeBedrooms - 1);
            }
        }
        return any;
    }

    /** Someone the database's dawn moved to a happier town ({@code econ_move}, #2324). */
    record Moved(UUID person, UUID from, UUID to) {
    }

    /** The database's moves the game has yet to read, from its {@code econ_move} rows. */
    static List<Moved> moved(List<Map<String, Object>> rows) {
        return rows.stream().map(m -> new Moved(id(m.get("person")), id(m.get("from_town")), id(m.get("to_town")))).toList();
    }

    /**
     * Moves a person's ledger entry to the town the database has them in, as a walked migration ends
     * ({@code TownspersonEntity}'s arrival): their old bedroom and bed come free, and they take a bedroom of their own
     * in the new town, to be valued at its next room survey. Empty when they are not in {@code from}.
     */
    static java.util.Optional<Townsperson> move(Settlement from, Settlement to, UUID person) {
        java.util.Optional<Townsperson> p = from.remove(person);
        p.ifPresent(t -> {
            t.housed = false;
            t.ownsBedroom = true;
            to.people.add(t);
            to.freeBedrooms = Math.max(0, to.freeBedrooms - 1);
        });
        return p;
    }

    /** What changed in each town since its base, as `econ_sync` reads it; towns with no base or no change are left out. */
    static JsonObject deltas(Map<UUID, Figures> now, Map<UUID, Figures> base) {
        JsonObject out = new JsonObject();
        now.forEach((town, n) -> {
            Figures b = base.get(town);
            if (b == null) return;
            JsonObject d = new JsonObject(), stock = new JsonObject(), purses = new JsonObject();
            n.stock().forEach((good, units) -> {
                double change = units - b.stock().getOrDefault(good, 0.0);
                if (Math.abs(change) > 1e-6) stock.addProperty(good, change);
            });
            n.purses().forEach((who, purse) -> {
                long change = purse - b.purses().getOrDefault(who, purse);
                if (change != 0) purses.addProperty(who.toString(), change);
            });
            long treasury = n.treasury() - b.treasury();
            if (stock.isEmpty() && purses.isEmpty() && treasury == 0) return;
            d.add("stock", stock);
            d.add("purses", purses);
            d.addProperty("treasury", treasury);
            out.add(town.toString(), d);
        });
        return out;
    }

    /** The database's figures for each town, from its `econ_town`, `econ_market` and `econ_person` rows. */
    static Map<UUID, Figures> read(List<Map<String, Object>> towns, List<Map<String, Object>> markets,
                                   List<Map<String, Object>> people) {
        Map<UUID, Long> treasury = new HashMap<>();
        Map<UUID, Map<String, Double>> stock = new HashMap<>();
        Map<UUID, Map<UUID, Long>> purses = new HashMap<>();
        Map<UUID, Map<UUID, Met>> met = new HashMap<>();
        Map<UUID, Map<String, Double>> goods = new HashMap<>();
        for (Map<String, Object> t : towns) treasury.put(id(t.get("town")), num(t.get("treasury")).longValue());
        for (Map<String, Object> m : markets) {
            stock.computeIfAbsent(id(m.get("town")), k -> new TreeMap<>())
                    .put((String) m.get("good"), num(m.get("stock")).doubleValue());
            double share = share(m.get("met"));   // -1 before the good's first full day at market
            if (share >= 0) goods.computeIfAbsent(id(m.get("town")), k -> new TreeMap<>()).put((String) m.get("good"), Math.min(1, share));
        }
        for (Map<String, Object> p : people) {
            purses.computeIfAbsent(id(p.get("town")), k -> new HashMap<>())
                    .put(id(p.get("person")), num(p.get("purse")).longValue());
            Met m = new Met(share(p.get("needs_met")), share(p.get("wants_met")), share(p.get("fed")));
            if (m.known()) met.computeIfAbsent(id(p.get("town")), k -> new HashMap<>()).put(id(p.get("person")), m);
        }
        Map<UUID, Figures> out = new HashMap<>();
        treasury.forEach((town, coin) -> out.put(town,
                new Figures(stock.getOrDefault(town, Map.of()), coin, purses.getOrDefault(town, Map.of()),
                        met.getOrDefault(town, Map.of()), goods.getOrDefault(town, Map.of()))));
        return out;
    }

    /**
     * Sets a town to the database's figures, keeping what changed here while they were on their way ({@code now} against
     * {@code captured}, the figures the deltas were taken from): that goes up with the next deltas.
     */
    static void apply(Settlement s, Figures sim, Figures captured) {
        sim.stock().forEach((good, units) -> {
            double local = s.market.stock(good) - captured.stock().getOrDefault(good, s.market.stock(good));
            s.market.setStock(good, Math.max(0, units + local));
        });
        long local = s.market.treasury() - captured.treasury();
        s.market.addTreasury(sim.treasury() + local - s.market.treasury());
        for (Townsperson p : s.people) {
            Long purse = sim.purses().get(p.id);
            if (purse == null) continue;
            long mine = p.purse - captured.purses().getOrDefault(p.id, p.purse);
            p.purse = Math.max(0, purse + mine);
        }
    }

    /** A share from a row, or -1 (not known) when the column is missing. */
    private static double share(Object o) {
        return o == null ? -1 : num(o).doubleValue();
    }

    static UUID id(Object o) {
        return UUID.fromString(String.valueOf(o));
    }

    static Number num(Object o) {
        return o instanceof Number n ? n : Double.parseDouble(String.valueOf(o));
    }
}
