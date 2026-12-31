package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Barrier;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Quote;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Stall;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.Caravans;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.TownLinks;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.amount;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.share;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.words;
import static com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab.ROADS;

/** Each direction has its own law. Only a recorded local shipment is a receipt. */
final class CouncilRoads {
    private final MinecraftServer server;
    private final CouncilFolio book;
    private final Optional<Index> index;
    private final RealmPages.Names names;
    private record Route(UUID from, UUID to) {}
    private final Map<Route, List<Caravans.Caravan>> traffic;
    private final long tick;
    private final boolean linked;

    CouncilRoads(ServerPlayer player, CouncilFolio book) {
        this.server = player.server;
        this.book = book;
        tick = server.overworld().getDayTime();
        var read = Caravans.traffic(tick);
        linked = read.linked();
        traffic = read.loads().stream().collect(Collectors.groupingBy(c -> new Route(c.from(), c.to())));
        this.index = RealmTrade.index(server);
        this.names = index.map(ix -> new RealmPages.Names(ix, server)).orElse(null);
    }

    private String border(Settlement a, Settlement b) {
        if (index.isEmpty()) return "";
        var from = RealmTrade.land(server, a.id);
        var to = RealmTrade.land(server, b.id);
        if (from.isEmpty() || to.isEmpty()) return "";
        Index ix = index.get();
        var p = TradeLaw.between(ix, from.get(), to.get());
        String first = ix.realmHouse(from.get()).map(names::house).orElse("Unclaimed");
        String second = ix.realmHouse(to.get()).map(names::house).orElse("Unclaimed");
        return first + " → " + second + " · " + words(p.why().name()) + ". ";
    }

    void show(Settlement a, Settlement b, List<ChainReadout.Row> goods, Transport.Link link, boolean mayRelease) {
        String title = a.name + " → " + b.name;
        if (!link.inRange()) {
            book.note(ROADS, title, "Out of Reach", "Improve the route before a caravan can make this journey.");
            return;
        }
        Stall seller = TownTrade.stall(a), buyer = TownTrade.stall(b);
        Terms terms = TownTrade.law().terms(seller, buyer);
        boolean caravan = Settlement.SIMULATED.test(a) && Settlement.SIMULATED.test(b);
        double delivery = 1 - link.built.loss;
        String cost = !terms.open() ? "Closed" : terms.tollPermille() > 0 ? share(terms.tollPermille()) + " Toll"
                : terms.tollPerUnit() > 0 ? Coins.format(terms.tollPerUnit()) + " Toll" : "Open";
        String route = words(link.built.name()) + " · " + cost + ". " + border(a, b);
        if (caravan) route += traffic(a, b);
        else route += (int) link.built.cargoPerDay + " units shared per day · " + Math.round(link.built.loss * 100)
                + "% lost.\n" + receipt(a, b, mayRelease);
        if (!terms.open()) route += " Reserves cannot reopen this border.";
        else if (!caravan) route += "\n" + cargo(goods, seller, buyer, delivery, terms);
        book.note(ROADS, title, cost, route);
        if (!terms.open() || !mayRelease) return;
        for (var row : goods) {
            var c = DailyTick.goods.get(row.good()).orElse(null);
            if (c == null) continue;
            // Avoid inviting a second release for the same reported load. It is still absent from the buyer's stock.
            double enRoute = caravan ? traffic.getOrDefault(new Route(a.id, b.id), List.of()).stream()
                    .filter(cart -> cart.good().equals(c.id())).mapToDouble(Caravans.Caravan::cargo).sum() : 0;
            double gap = b.target(c) - b.market.stock(c.id()) - enRoute;
            var plan = ExportPlan.release(c.id(), a.keep(c), row.stock(), a.target(c), row.reserve(), gap);
            if (plan.isEmpty()) continue;
            var change = plan.get().change();
            String check = enRoute > 0 ? "Allows for reported incoming cargo. Caravans choose what to take."
                    : "Caravans choose their cargo.";
            if (!caravan) {
                var proposed = new Stall(a.id, a.market, a::target, ignored -> change.after());
                Quote q = TownTrade.quote(c, proposed, buyer, delivery, terms);
                check = explain(c, q, proposed, buyer, delivery);
                if (!q.possible()) {
                    book.note(ROADS, words(c.id()) + " · " + title, "Keep Reserve",
                            "Reducing the reserve alone would leave this trade blocked. " + check);
                    continue;
                }
            }
            book.offer(ROADS, words(c.id()) + " · " + title, "+" + plan.get().extra() + " Open",
                    release(a.name, b.name, gap, cost, plan.get(), check),
                    "Release Surplus", new CouncilFolio.Reserve(a.id, b.id, change));
        }
    }

    /** Report exactly what this reserve revision would change. Sending cargo is a separate event. */
    static String release(String origin, String destination, double gap, String cost, ExportPlan.Release plan, String quote) {
        var change = plan.change();
        String before = change.before() == Settlement.KEEP_ALL ? "all" : Integer.toString(change.before());
        return origin + " · Keep " + before + " → " + change.after() + " on all roads.\n"
                + destination + " needs " + amount(gap) + " " + words(change.good()) + " · " + cost + ".\n"
                + "Opens " + plan.extra() + " more for sale and protects one shift. "
                + "Other buyers can take the goods. Applies until changed.\n" + quote;
    }

    private String traffic(Settlement a, Settlement b) {
        if (!linked) return "No current caravan report. Check the destination’s stores before releasing goods.";
        var carts = traffic.getOrDefault(new Route(a.id, b.id), List.of());
        if (carts.isEmpty()) return "No caravans reported on this road now.";
        var next = carts.stream().min(java.util.Comparator.comparingLong(Caravans.Caravan::arrives)).orElseThrow();
        return carts.size() + " caravans. Nearest arrival · " + words(next.good()) + " × "
                + String.format(java.util.Locale.ROOT, "%.1f", next.cargo()) + " · "
                + (int) (next.progress(tick) * 100) + "% of the way. Cargo can be lost before arrival.";
    }

    private static String receipt(Settlement a, Settlement b, boolean mayRelease) {
        var last = TownLinks.flowsOf(a.id).stream().filter(sh -> sh.from().equals(a.id) && sh.to().equals(b.id)).toList();
        return receipt(last) + balance(last, mayRelease, b.name, TownTrade.stall(b), DailyTick.goods);
    }

    /** Only the two-charter decision maker can compare the recorded load with current local stock.
     * Today's stock may include consumption or other receipts after the displayed haul. */
    static String balance(List<TownTrade.Shipment> last, boolean allowed, String name, Stall buyer, CommodityRegistry goods) {
        if (!allowed || last.isEmpty()) return "";
        String good = last.getFirst().commodity();
        if (last.stream().anyMatch(load -> !load.to().equals(buyer.id()) || !load.commodity().equals(good))) return "";
        var c = goods.get(good).orElse(null);
        if (c == null) return "";
        double now = buyer.market().stock(good);
        double target = buyer.target().applyAsDouble(c);
        if (target <= 0) return "";
        double gap = target - now;
        String remaining = gap < 1e-8 ? "Target met" : (gap < 0.01 - 1e-8 ? "<0.01" : amount(gap)) + " short";
        return "\n" + name + " now · " + amount(now) + " of " + amount(target) + " · " + remaining + ".";
    }

    static String receipt(List<TownTrade.Shipment> last) {
        if (last.isEmpty()) return "Nothing sent on the last local haul.";
        long gross = 0, credit = 0, toll = 0;
        int units = 0;
        double delivered = 0;
        for (var sh : last) {
            gross += sh.paid();
            credit += sh.owed();
            toll += sh.toll();
            units += sh.units();
            delivered += sh.received();
        }
        String good = last.getFirst().commodity();
        String cargo = last.stream().allMatch(s -> s.commodity().equals(good)) ? words(good) : "Mixed Cargo";
        return "Last Haul · " + cargo + "\n" + units + " sent → " + amount(delivered) + " received\n"
                + Coins.format(gross - credit) + " paid · " + Coins.format(credit) + " on credit · "
                + Coins.format(toll) + " toll.";
    }

    /** Prefer the cargo an agreement could unblock, then the widest available margin. */
    private static String cargo(List<ChainReadout.Row> goods, Stall a, Stall b, double delivery, Terms terms) {
        Commodity best = null;
        Quote current = null;
        for (var row : goods) {
            Commodity c = DailyTick.goods.get(row.good()).orElse(null);
            if (c == null) continue;
            Quote q = TownTrade.quote(c, a, b, delivery, terms);
            if (q.barrier() == Barrier.RESERVE || q.barrier() == Barrier.FULL) continue;
            if (current == null || rank(q) > rank(current) || rank(q) == rank(current)
                    && q.worth() - q.ask() > current.worth() - current.ask()) {
                best = c;
                current = q;
            }
        }
        return best == null ? "No unreserved surplus matches a shortage."
                : explain(best, current, a, b, delivery);
    }

    private static int rank(Quote q) {
        return switch (q.barrier()) {
            case TOLL -> 4;
            case NONE -> 3;
            case FUNDS -> 2;
            default -> 1;
        };
    }

    static String explain(Commodity c, Quote q, Stall a, Stall b, double delivery) {
        String line = "Quote · " + words(c.id()) + " · ask " + Coins.format(q.ask()) + " · worth " + Coins.format(q.worth())
                + " after losses. ";
        return line + switch (q.barrier()) {
            case NONE -> "One unit could trade at " + Coins.format(q.price()) + (q.credit() ? " on credit." : " before tolls.");
            case TOLL -> TownTrade.quote(c, a, b, delivery, Terms.FREE).possible()
                    ? "The toll stops this sale. At free passage it could trade for " + Coins.format(q.price())
                    + (q.credit() ? " on credit." : ".")
                    : "The toll and the buyer’s means both block trade.";
            case PRICE -> "The buyer values it too little even with free passage.";
            case FUNDS -> "The buyer cannot pay and credit is unavailable on these terms.";
            default -> "No offer.";
        };
    }
}
