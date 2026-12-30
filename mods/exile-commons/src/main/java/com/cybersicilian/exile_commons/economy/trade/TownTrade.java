package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Treasury;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

/**
 * Town-to-town trade along a link, once a day (docs/realms.md R3, #1422). Pure rules: no Minecraft types.
 *
 * <p>A town sells its surplus (stock above its target) to the town at the other end when that town is short (stock
 * below target) and values the good more than the seller does. Goods go one unit at a time, so each unit walks both
 * prices: the seller's rises as its stock falls, the buyer's falls as its stock fills. The price is the midpoint of
 * the seller's ask and what an arriving unit is worth to the buyer, both at Commons' prices ({@link Market#price}).
 * The seller pays the toll out of the price, so a toll above half the gap stops the trade. Each way along a link has
 * its own {@link Terms}, set by the {@link Law} on the roads (a realm's tolls, an embargo that shuts the way; R2, R3,
 * {@code realm.trade.TradeLaw} in the rules). The link's cargo a day
 * ({@link Transport.Kind#cargoPerDay}) is shared by both directions and every good, and the best gap goes first.
 * Part of each unit is lost on the way ({@link Transport.Kind#loss}).
 *
 * <p>Coins only move between treasuries: buyer to seller, and the toll from seller to the toll keeper. None are
 * made. Goods are conserved too, apart from what the road loses.
 *
 * <p>A buyer short of coins still gets what it needs to live (food and staples, {@link #onCredit}) on the link's
 * tab ({@link Transport.Link#owed}): no coins move, the debt is written down, and the debtor pays it off from its
 * treasury before the next day's trade. Every town starts with an empty treasury, so without the tab neighbours no
 * player has spent in would never feed each other. Other goods are for coin only.
 */
public final class TownTrade {
    /**
     * One town at a link's end: its id, its market, the stock it wants of each good (0 = not wanted) and the stock it
     * keeps back from trade (its keep level, #1926; 0 = none): it sells only what it holds above both.
     */
    public record Stall(UUID id, Market market, ToDoubleFunction<Commodity> target, ToDoubleFunction<Commodity> keep) {
        public Stall {
            Objects.requireNonNull(id);
            Objects.requireNonNull(market);
            Objects.requireNonNull(target);
            Objects.requireNonNull(keep);
        }

        /** A town that keeps back nothing beyond its target. */
        public Stall(UUID id, Market market, ToDoubleFunction<Commodity> target) {
            this(id, market, target, c -> 0);
        }
    }

    /** A settlement as a stall: its target, and the keep levels set from its Command Post ({@link Settlement#keeps}). */
    public static Stall stall(Settlement s) {
        return new Stall(s.id, s.market, s::target, s::keep);
    }

    /**
     * The terms one way along a link today: whether goods may go at all, the toll on each unit (copper, plus a share
     * of its price in permille) and the treasury that keeps it. A realm's law on the roads sets these; a road no realm
     * tolls is {@link #FREE}, a shut one {@link #CLOSED}.
     */
    public record Terms(boolean open, long tollPerUnit, int tollPermille, Treasury keeper) {
        public static final Terms FREE = new Terms(true, 0, 0, null);
        public static final Terms CLOSED = new Terms(false, 0, 0, null);

        public Terms {
            if (tollPerUnit < 0 || tollPermille < 0 || tollPermille > 1000) {
                throw new IllegalArgumentException("a toll can't be negative or more than the price");
            }
            if ((tollPerUnit > 0 || tollPermille > 0) && keeper == null) {
                throw new IllegalArgumentException("a toll needs a keeper");
            }
        }

        /** An open road with a flat toll per unit. */
        public Terms(long tollPerUnit, Treasury keeper) {
            this(true, tollPerUnit, 0, keeper);
        }

        /**
         * What one unit sold at {@code price} owes, in thousandths of a copper: the flat toll and the share. A day's
         * shares add up along each way and are paid in whole coppers, so a cheap staple's toll is not rounded away.
         */
        public long tollMilli(long price) {
            return tollPerUnit * 1000 + price * tollPermille;
        }
    }

    /** The law on the roads: the terms for goods going from {@code seller}'s town to {@code buyer}'s. */
    @FunctionalInterface
    public interface Law {
        /** Every road free, as before any realm tolls one. */
        Law FREE = (seller, buyer) -> Terms.FREE;

        Terms terms(Stall seller, Stall buyer);

        /** Local authority to charter a development bank. Unknown territory grants none. */
        default boolean crownSeat(UUID town) { return false; }
    }

    /** The law the daily step trades under: free until a realm's law is set ({@link #setLaw}). */
    private static volatile Law current = Law.FREE;

    /**
     * One good that went one way along a link today: units sent, units that arrived, the price, the part of it put on
     * the tab rather than paid in coin, and the toll.
     */
    public record Shipment(UUID from, UUID to, String commodity, int units, double received, long paid, long owed,
                           long toll,boolean sea,boolean wrecked) {
        public Shipment(UUID from,UUID to,String good,int units,double received,long paid,long owed,long toll) {
            this(from,to,good,units,received,paid,owed,toll,false,false);
        }
    }

    private TownTrade() {
    }

    /** The law on the roads today. */
    public static Law law() {
        return current;
    }

    /** Sets the law on the roads (the realms' glue sets it while a world is open, and {@link Law#FREE} after). */
    public static void setLaw(Law next) {
        current = Objects.requireNonNull(next);
    }

    /** Trades along one link for a day under the same terms both ways. */
    public static List<Shipment> haul(Transport.Link link, Stall a, Stall b, CommodityRegistry goods, Terms terms) {
        return haul(link, a, b, goods, (seller, buyer) -> terms);
    }

    /**
     * Trades along one link for a day under {@code law}, asked once for each way. Returns what moved, one row per
     * seller and good, in the order first sent. A shut way sends nothing, but an old tab is still paid along it.
     */
    public static List<Shipment> haul(Transport.Link link, Stall a, Stall b, CommodityRegistry goods, Law law) {
        if (!link.inRange()) {
            return List.of();
        }
        Way ab = new Way(law.terms(a, b));
        Way ba = new Way(law.terms(b, a));
        payTab(link, a, b);
        double keep = 1 - link.built.loss;
        int cargo = (int) Math.floor(link.built.cargoPerDay);
        Map<String, Tally> tallies = new LinkedHashMap<>();
        for (int unit = 0; unit < cargo; unit++) {
            Offer best = null;
            for (Commodity c : goods.all()) {
                best = better(best, offer(c, a, b, keep, ab));
                best = better(best, offer(c, b, a, keep, ba));
            }
            if (best == null) {
                break;
            }
            Offer sold = best;
            long toll = settle(link, sold, keep);
            tallies.computeIfAbsent(sold.seller.id + ">" + sold.good.id(),
                    k -> new Tally(sold.seller.id, sold.buyer.id, sold.good.id())).add(keep, sold, toll);
        }
        List<Shipment> out = new ArrayList<>(tallies.size());
        for (Tally t : tallies.values()) {
            out.add(new Shipment(t.from, t.to, t.good, t.units, t.received, t.paid, t.owed, t.toll));
        }
        return out;
    }

    /** Goods a town may take on the tab when it has no coins: what its people eat and the staples they live on. */
    public static boolean onCredit(Commodity c) {
        return c.food() || c.kind() == CommodityKind.STAPLE;
    }

    /** The debtor end pays what it can of the tab, coin from its treasury to the creditor's. */
    static void payTab(Transport.Link link, Stall a, Stall b) {
        if (link.owed == 0) {
            return;
        }
        Stall debtor = link.owed > 0 ? end(link.b, a, b) : end(link.a, a, b);
        Stall creditor = debtor == a ? b : a;
        long paid = Math.min(Math.abs(link.owed), debtor.market.treasury());
        debtor.market.addTreasury(-paid);
        creditor.market.addTreasury(paid);
        link.owed -= Long.signum(link.owed) * paid;
    }

    private static Stall end(UUID id, Stall a, Stall b) {
        if (a.id.equals(id)) {
            return a;
        }
        if (b.id.equals(id)) {
            return b;
        }
        throw new IllegalArgumentException("stall " + id + " is not at either end of this link");
    }

    /** One way along a link today: its terms, and the toll owed along it so far (thousandths) and paid (coppers). */
    private static final class Way {
        final Terms terms;
        long owedMilli;
        long paid;

        Way(Terms terms) {
            this.terms = terms;
        }

        /** Adds one unit's toll and returns the whole coppers now due. */
        long take(long unitMilli) {
            owedMilli += unitMilli;
            long due = owedMilli / 1000 - paid;
            paid += due;
            return due;
        }
    }

    /**
     * One unit of a good on offer from seller to buyer: the gap is what it is worth to the buyer over the ask; on
     * credit when the buyer can't pay it in coin; the way it goes and the toll it owes (thousandths of a copper).
     */
    private record Offer(Commodity good, Stall seller, Stall buyer, long price, long gap, boolean credit, Way way,
                         long tollMilli) {
    }

    public enum Barrier { NONE, CLOSED, RESERVE, FULL, PRICE, TOLL, FUNDS }

    /** One unit at today's prices. A quote spends no coin, pays no old debt and reserves no cargo space.
     * Tolls are in thousandths of a copper. The real haul accumulates them over all cargo on the same road. */
    public record Quote(Barrier barrier, long ask, long worth, long price, long tollMilli, boolean credit) {
        private static final Quote CLOSED = blocked(Barrier.CLOSED);
        private static final Quote RESERVED = blocked(Barrier.RESERVE);
        private static final Quote FULL = blocked(Barrier.FULL);
        private static Quote blocked(Barrier reason) { return new Quote(reason, 0, 0, 0, 0, false); }
        public boolean possible() { return barrier == Barrier.NONE; }
    }

    /** Read the same offer as a local haul. Delivery is the share that survives the road, not the town's reserve. */
    public static Quote quote(Commodity c, Stall seller, Stall buyer, double delivery, Terms terms) {
        if (!terms.open()) return Quote.CLOSED;
        double sellerTarget = seller.target.applyAsDouble(c);
        double buyerTarget = buyer.target.applyAsDouble(c);
        double sellerStock = seller.market.stock(c.id());
        if (sellerStock < 1 || sellerStock - 1 < Math.max(sellerTarget, seller.keep.applyAsDouble(c))) return Quote.RESERVED;
        if (buyerTarget <= 0 || buyer.market.stock(c.id()) >= buyerTarget) return Quote.FULL;

        long ask = seller.market.price(c, sellerTarget);
        long worth = (long) Math.floor(buyer.market.price(c, buyerTarget) * delivery);
        long price = (ask + worth) / 2;
        long tollMilli = terms.tollMilli(price);
        boolean credit = price > buyer.market.treasury();
        Barrier reason = Barrier.NONE;
        if (worth <= ask) reason = Barrier.PRICE;
        else if (price * 1000 - tollMilli < ask * 1000) reason = Barrier.TOLL;
        else if (credit && (!onCredit(c) || seller.market.treasury() < Math.ceilDiv(tollMilli, 1000))) reason = Barrier.FUNDS;
        return new Quote(reason, ask, worth, price, tollMilli, credit);
    }

    private static Offer offer(Commodity c, Stall seller, Stall buyer, double delivery, Way way) {
        Quote q = quote(c, seller, buyer, delivery, way.terms);
        return q.possible() ? new Offer(c, seller, buyer, q.price, q.worth - q.ask, q.credit, way, q.tollMilli) : null;
    }

    /** The wider gap wins; ties keep the first found, so the order of goods and ends breaks them. */
    private static Offer better(Offer best, Offer next) {
        return next != null && (best == null || next.gap > best.gap) ? next : best;
    }

    /** Moves one unit and its coin; returns the toll paid on it in whole coppers. */
    private static long settle(Transport.Link link, Offer o, double keep) {
        long toll = o.way.take(o.tollMilli);
        o.seller.market.addStock(o.good.id(), -1);
        o.buyer.market.addStock(o.good.id(), keep);
        if (o.credit) {
            link.owed += o.seller.id.equals(link.a) ? o.price : -o.price;
            o.seller.market.addTreasury(-toll);
        } else {
            o.buyer.market.addTreasury(-o.price);
            o.seller.market.addTreasury(o.price - toll);
        }
        if (toll > 0) {
            o.way.terms.keeper().addTreasury(toll);
        }
        return toll;
    }

    private static final class Tally {
        final UUID from;
        final UUID to;
        final String good;
        int units;
        double received;
        long paid;
        long owed;
        long toll;

        Tally(UUID from, UUID to, String good) {
            this.from = from;
            this.to = to;
            this.good = good;
        }

        void add(double keep, Offer o, long tollPaid) {
            units++;
            received += keep;
            paid += o.price;
            owed += o.credit ? o.price : 0;
            toll += tollPaid;
        }
    }
}
