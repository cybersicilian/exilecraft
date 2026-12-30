package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.PriceCurve;
import com.cybersicilian.exile.rules.economy.Provisioning;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.room.RoomCatalog;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.RoomVerbs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The economy as one JSON document, for the web view outside the game ({@code libs/exile-sim/view/economy.html},
 * docs/economy.md § Seeing it outside the game): every town's market (stock, target, price, need or want, how much of
 * it the last day met), who in town drives its demand, the links and what went along them. The same rows are what a
 * town sends up to the off-screen simulation as its aggregate (#1920), so there is one shape for both. Pure: no
 * Minecraft types.
 */
public final class EconomyView {
    /** Bumped when the document's shape changes; the page says when it reads a newer one. */
    public static final int VERSION = 1;

    /** A town as the view needs it: its ledger and where it stands. */
    public record Place(Settlement settlement, String dimension, int x, int z) {}

    private EconomyView() {
    }

    public static JsonObject snapshot(String world, long day, double priceLevel, CommodityRegistry goods,
                                      Map<String, Profession> professions, Collection<Place> towns, Collection<Transport.Link> links,
                                      Collection<TownTrade.Shipment> shipments) {
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.addProperty("world", world);
        root.addProperty("day", day);
        root.addProperty("priceLevel", round(priceLevel, 3));
        JsonArray g = new JsonArray();
        for (Commodity c : goods.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", c.id());
            o.addProperty("base", c.baseValue());
            o.addProperty("kind", lower(c.kind().name()));
            o.addProperty("food", c.food());
            o.addProperty("minTier", lower(c.minTier().name()));
            o.addProperty("spoil", c.spoil());
            if (!c.seasonYield().isEmpty()) {
                JsonArray y = new JsonArray();
                c.seasonYield().forEach(y::add);
                o.add("seasonYield", y);
            }
            g.add(o);
        }
        root.add("goods", g);
        root.add("recipes", recipes(professions));
        JsonArray t = new JsonArray();
        for (Place p : towns) t.add(town(p, goods, professions));
        root.add("towns", t);
        JsonArray l = new JsonArray();
        for (Transport.Link link : links) {
            JsonObject o = new JsonObject();
            o.addProperty("a", link.a.toString());
            o.addProperty("b", link.b.toString());
            o.addProperty("kind", lower(link.built.name()));
            o.addProperty("length", link.length);
            o.addProperty("carries", link.inRange());
            o.addProperty("cargoPerDay", link.built.cargoPerDay);
            o.addProperty("owed", link.owed);
            o.addProperty("terrain", round(link.terrain, 3));
            o.addProperty("sea", link.sea);
            o.addProperty("pass", link.pass);
            // its growth, the database's once it has the link (#2326): the kind under way, how far, a realm road
            if (link.building != null) o.addProperty("building", lower(link.building.name()));
            o.addProperty("laid", link.laid);
            o.addProperty("trunk", link.trunk);
            l.add(o);
        }
        root.add("links", l);
        JsonArray s = new JsonArray();
        for (TownTrade.Shipment sh : shipments) {
            JsonObject o = new JsonObject();
            o.addProperty("from", sh.from().toString());
            o.addProperty("to", sh.to().toString());
            o.addProperty("good", sh.commodity());
            o.addProperty("units", sh.units());
            o.addProperty("received", round(sh.received(), 2));
            o.addProperty("paid", sh.paid());
            o.addProperty("owed", sh.owed());
            o.addProperty("toll", sh.toll());
            s.add(o);
        }
        root.add("shipments", s);
        return root;
    }

    static JsonObject town(Place place, CommodityRegistry goods, Map<String, Profession> professions) {
        Settlement s = place.settlement();
        Map<String, Double> makes = makes(s, professions);
        JsonObject o = new JsonObject();
        o.addProperty("id", s.id.toString());
        o.addProperty("name", s.name);
        o.addProperty("tier", lower(s.tier.name()));
        o.addProperty("population", s.population());
        o.addProperty("treasury", s.market.treasury());
        o.addProperty("ringFactor", s.market.ringFactor());
        o.addProperty("mood", round(s.averageMood(), 1));
        o.addProperty("dimension", place.dimension());
        o.addProperty("x", place.x());
        o.addProperty("z", place.z());
        JsonArray features = new JsonArray();   // the kinds of link it may have (#2326)
        new TreeSet<>(s.features).forEach(features::add);
        o.add("features", features);
        if (s.season != null) { // the town's local month and swing, for the database's yields (docs/seasons.md)
            o.addProperty("month", s.season.month());
            o.addProperty("swing", round(s.season.swing(), 3));
        }
        JsonObject verbs = roomVerbs(s, goods);
        Set<String> roomMade = new HashSet<>();
        if (verbs.has("make")) {
            verbs.getAsJsonArray("make").forEach(e -> roomMade.add(e.getAsJsonObject().get("good").getAsString()));
        }
        Provisioning.Day last = TownWants.lastDay(s);
        JsonArray market = new JsonArray();
        for (Commodity c : goods.all()) {
            double target = s.target(c), stock = s.market.stock(c.id());
            if (target <= 0 && stock < 0.01 && !roomMade.contains(c.id())) continue;
            Appetite.Portion p = TownWants.portion(s, c);
            JsonObject m = new JsonObject();
            m.addProperty("good", c.id());
            m.addProperty("stock", round(stock, 2));
            m.addProperty("target", round(target, 2));
            m.addProperty("perDay", round(p.perDay(), 3));
            m.addProperty("makes", round(makes.getOrDefault(c.id(), 0.0), 3));
            m.addProperty("need", p.kind() == Appetite.Kind.NEED);
            m.addProperty("ratio", round(PriceCurve.multiplier(stock, target), 3));
            m.addProperty("price", s.market.price(c, target));
            m.addProperty("reserve", round(TownWants.reserve(s, c), 2));
            if (s.keep(c) > 0) m.addProperty("keep", s.keep(c)); // its keep level from the post (#1926)
            if (last.met().containsKey(c.id())) m.addProperty("met", round(last.met(c.id()), 3));
            market.add(m);
        }
        o.add("market", market);
        o.add("demand", drivers(s));
        long[] spentAlms = TownWants.spentAndAlms(s);
        o.addProperty("spent", spentAlms[0]);
        o.addProperty("alms", spentAlms[1]);
        JsonArray people = new JsonArray();
        long purses = 0, wages = 0;
        for (Townsperson p : s.people) {
            JsonObject f = new JsonObject();
            f.addProperty("id", p.id.toString());
            if (p.profession != null) f.addProperty("trade", p.profession);
            if (p.specialist != null) f.addProperty("specialist", p.specialist);
            f.addProperty("child", p.isChild(s.day));
            Profession prof = p.profession == null ? null : professions.get(p.profession);
            f.addProperty("level", prof == null ? 1 : p.level(prof.skill()));
            f.addProperty("offset", DayPlan.offset(p.id));
            JsonObject appetite = new JsonObject();
            TownWants.appetite(s, p, goods).forEach((good, portion) -> {
                JsonObject a = new JsonObject();
                a.addProperty("perDay", round(portion.perDay(), 4));
                a.addProperty("kind", lower(portion.kind().name()));
                appetite.add(good, a);
            });
            f.add("appetite", appetite);
            f.addProperty("purse", p.purse);
            long wage = TownWants.wage(s, p);
            f.addProperty("wage", wage);
            f.addProperty("mood", round(p.needs.mood(), 1));
            Provisioning.Content c = TownWants.content(s, p);
            if (c != null) {
                f.addProperty("needsMet", round(c.needs(), 3));
                if (c.hasWants()) f.addProperty("wantsMet", round(c.wants(), 3));
            }
            f.add("home", home(s, p));
            people.add(f);
            purses += p.purse;
            wages += wage;
        }
        o.addProperty("purses", purses);
        o.addProperty("wages", wages);
        o.add("people", people);
        // Trades worked in the world today (#2467): the database makes no figure for their people either.
        JsonArray real = new JsonArray();
        s.people.stream().map(p -> p.profession).filter(java.util.Objects::nonNull).distinct().sorted()
                .filter(trade -> Settlement.REAL_WORK.test(s, trade)).forEach(real::add);
        o.add("realWork", real);
        if (verbs.size() > 0) o.add("roomVerbs", verbs);   // keep, yield, make and coin for the database (#3305)
        o.add("census", census(s, goods));   // what the database's town day needs (#2324)
        return o;
    }

    /**
     * What the database's town day needs of a town that its rows don't hold (#2324, the rules crate's
     * {@code econ::dawn::Census}): the bedrooms, safety and community the game counts, and the last meal's variety.
     */
    static JsonObject census(Settlement s, CommodityRegistry goods) {
        JsonObject c = new JsonObject();
        c.addProperty("day", s.day);
        c.addProperty("freeBedrooms", s.freeBedrooms);
        c.addProperty("safety", round(s.safety, 3));
        c.addProperty("guards", s.guards);
        c.addProperty("postsManned", s.postsManned);
        c.addProperty("community", round(s.community, 3));
        c.addProperty("roomSafety", round(RoomVerbs.safety(s), 3));
        c.addProperty("roomCommunity", round(RoomVerbs.community(s), 3));
        c.addProperty("tools", goods.get("tools").map(s::daysOfStock).orElse(Double.POSITIVE_INFINITY) >= 1
                || RoomVerbs.lendsTools(s));
        c.addProperty("variety", s.mealVariety);
        c.addProperty("mealShare", round(s.mealShare, 3));
        return c;
    }

    /**
     * A person for the database's town day ({@code econ::dawn::Home}): their needs as they stand (the database keeps
     * its own once it has seen them, and takes the modifier and weights from here), their home, and whether they stay.
     */
    static JsonObject home(Settlement s, Townsperson p) {
        JsonObject h = new JsonObject(), n = new JsonObject(), w = new JsonObject();
        n.addProperty("food", round(p.needs.food, 3));
        n.addProperty("home", round(p.needs.home, 3));
        n.addProperty("work", round(p.needs.work, 3));
        n.addProperty("safety", round(p.needs.safety, 3));
        n.addProperty("community", round(p.needs.community, 3));
        n.addProperty("modifier", round(p.needs.modifier, 3));
        w.addProperty("food", p.needs.weights.food());
        w.addProperty("home", p.needs.weights.home());
        w.addProperty("work", p.needs.weights.work());
        w.addProperty("safety", p.needs.weights.safety());
        w.addProperty("community", p.needs.weights.community());
        n.add("weights", w);
        h.add("needs", n);
        h.addProperty("housed", p.housed);
        h.addProperty("homeValue", round(p.homeValue, 3));
        h.addProperty("grownOn", p.grownOn);
        h.addProperty("ownsBedroom", p.ownsBedroom);
        h.addProperty("working", p.isSpecialist() || p.profession != null);
        h.addProperty("keepsRole", p.keepsRole() || p.post != null);   // a post is kept
        h.addProperty("stays", com.cybersicilian.exile_commons.town.Migration.known.test(s, p));
        return h;
    }

    /**
     * What the town's open rooms do in the economy's database (#3305, {@link RoomVerbs}): {@code keep} (good or
     * {@code *} to best spoil share), {@code yield} (trade to best output factor), {@code make} (inputs to good per
     * worker, two a room) and {@code coin} (daily copper into the treasury). Empty when none are open.
     */
    static JsonObject roomVerbs(Settlement s, CommodityRegistry goods) {
        Map<String, Double> keep = new TreeMap<>();
        Map<String, Double> yield = new TreeMap<>();
        JsonArray make = new JsonArray();
        long coin = 0;
        for (RoomVerbs.Open o : RoomVerbs.production(s, goods)) {
            RoomCatalog.Unlock u = o.unlock();
            switch (u.does()) {
                case KEEP -> keep.merge(u.good(), u.amount(), Math::min);
                case YIELD -> {
                    if (u.amount() > 1) yield.merge(u.trade(), u.amount(), Math::max);
                }
                case MAKE -> {
                    if (goods.get(u.good()).isEmpty() || Settlement.REAL_WORK.test(s, u.trade())) continue;
                    JsonObject m = new JsonObject();
                    m.addProperty("trade", u.trade());
                    m.addProperty("good", u.good());
                    m.addProperty("rooms", o.rooms());
                    m.addProperty("workers", RoomVerbs.makeWorkers(s, u.trade()));
                    // Fractions like one sheet for three pieces must survive the trip.
                    m.addProperty("amount", u.amount());
                    JsonObject from = new JsonObject();
                    new TreeMap<>(u.from()).forEach(from::addProperty);
                    m.add("from", from);
                    make.add(m);
                }
                case COIN -> coin += Math.round(u.amount() * o.rooms());
                default -> { }
            }
        }
        JsonObject out = new JsonObject();
        if (!keep.isEmpty()) {
            JsonObject k = new JsonObject();
            keep.forEach((g, f) -> k.addProperty(g, round(Math.max(RoomVerbs.KEEP_FLOOR, f), 4)));
            out.add("keep", k);
        }
        if (!yield.isEmpty()) {
            JsonObject y = new JsonObject();
            yield.forEach((tr, f) -> y.addProperty(tr, round(f, 4)));
            out.add("yield", y);
        }
        if (make.size() > 0) out.add("make", make);
        if (coin != 0) out.addProperty("coin", coin);
        return out;
    }

    /**
     * Each trade's work as the economy's database runs it (rules crate `econ::life::Recipe`): its product, a level-1
     * worker's pieces a day, inputs per piece, and a level-1 stroke ({@link StationPace#DEFAULT_STROKE_TICKS}).
     */
    static JsonArray recipes(Map<String, Profession> professions) {
        JsonArray out = new JsonArray();
        for (Profession prof : new TreeMap<>(professions).values()) {
            if (prof.product() == null || prof.output() <= 0) continue;
            JsonObject r = new JsonObject();
            r.addProperty("trade", prof.id());
            r.addProperty("product", prof.product());
            r.addProperty("output", prof.output());
            JsonObject inputs = new JsonObject();
            prof.inputs().forEach(inputs::addProperty);
            r.add("inputs", inputs);
            r.addProperty("strokeTicks", StationPace.DEFAULT_STROKE_TICKS);
            if (prof.offSeason() != null) r.addProperty("offSeason", prof.offSeason());
            if (prof.surplus()) r.addProperty("surplus", true);
            out.add(r);
        }
        return out;
    }

    /** Units a day the town's working trades make of each good at their level (inputs aside): what the off-screen day makes. */
    static Map<String, Double> makes(Settlement s, Map<String, Profession> professions) {
        Map<String, Double> out = new TreeMap<>();
        for (Townsperson p : s.people) {
            Profession prof = p.profession == null || p.isChild(s.day) ? null : professions.get(p.profession);
            if (prof == null || prof.product() == null) continue;
            out.merge(prof.product(), prof.output() * Profession.levelFactor(p.level(prof.skill()))
                    * RoomVerbs.yieldFactor(s, p.profession), Double::sum);
        }
        return out;
    }

    /** Who drives the town's demand: each trait with a basket and how many here carry it. */
    static JsonArray drivers(Settlement s) {
        Map<String, Integer> count = new TreeMap<>();
        for (Townsperson p : s.people) {
            for (String trait : TownWants.traits(s, p)) {
                if (TownWants.table().basket(trait) != null) count.merge(trait, 1, Integer::sum);
            }
        }
        JsonArray out = new JsonArray();
        count.forEach((trait, n) -> {
            JsonObject o = new JsonObject();
            o.addProperty("trait", trait);
            o.addProperty("people", n);
            JsonObject adds = new JsonObject();
            TownWants.table().basket(trait).adds().forEach((good, portion) ->
                    adds.addProperty(good, round(portion.perDay(), 3)));
            o.add("adds", adds);
            o.addProperty("scale", TownWants.table().basket(trait).scale());
            out.add(o);
        });
        return out;
    }

    private static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
