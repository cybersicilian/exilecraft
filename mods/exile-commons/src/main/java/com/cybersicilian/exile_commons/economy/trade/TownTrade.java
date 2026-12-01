package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Treasury;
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
 * The seller pays the toll out of the price, so a toll above half the gap stops the trade. The link's cargo a day
 * ({@link Transport.Kind#cargoPerDay}) is shared by both directions and every good, and the best gap goes first.
 * Part of each unit is lost on the way ({@link Transport.Kind#loss}).
 *
 * <p>Coins only move between treasuries: buyer to seller, and the toll from seller to the toll keeper. None are
 * made. Goods are conserved too, apart from what the road loses.
 */
public final class TownTrade {
    /** One town at a link's end: its id, its market and the stock it wants of each good (0 = not wanted). */
    public record Stall(UUID id, Market market, ToDoubleFunction<Commodity> target) {
        public Stall {
            Objects.requireNonNull(id);
            Objects.requireNonNull(market);
            Objects.requireNonNull(target);
        }
    }

    /**
     * The link's terms today: copper per unit shipped and the treasury that keeps it. A realm's toll law (R2) sets
     * these; a road no realm tolls is {@link #FREE}.
     */
    public record Terms(long tollPerUnit, Treasury keeper) {
        public static final Terms FREE = new Terms(0, null);

        public Terms {
            if (tollPerUnit < 0 || (tollPerUnit > 0 && keeper == null)) {
                throw new IllegalArgumentException("a toll needs a keeper and can't be negative");
            }
        }
    }

    /** One good that went one way along a link today: units sent, units that arrived, coins paid and toll. */
    public record Shipment(UUID from, UUID to, String commodity, int units, double received, long paid, long toll) {
    }

    private TownTrade() {
    }

    /** Trades along one link for a day. Returns what moved, one row per seller and good, in the order first sent. */
    public static List<Shipment> haul(Transport.Link link, Stall a, Stall b, CommodityRegistry goods, Terms terms) {
        if (!link.inRange()) {
            return List.of();
        }
        double keep = 1 - link.built.loss;
        int cargo = (int) Math.floor(link.built.cargoPerDay);
        Map<String, Tally> tallies = new LinkedHashMap<>();
        for (int unit = 0; unit < cargo; unit++) {
            Offer best = null;
            for (Commodity c : goods.all()) {
                best = better(best, offer(c, a, b, keep, terms));
                best = better(best, offer(c, b, a, keep, terms));
            }
            if (best == null) {
                break;
            }
            Offer sold = best;
            settle(sold, keep, terms);
            tallies.computeIfAbsent(sold.seller.id + ">" + sold.good.id(),
                    k -> new Tally(sold.seller.id, sold.buyer.id, sold.good.id())).add(keep, sold.price, terms.tollPerUnit());
        }
        List<Shipment> out = new ArrayList<>(tallies.size());
        for (Tally t : tallies.values()) {
            out.add(new Shipment(t.from, t.to, t.good, t.units, t.received, t.paid, t.toll));
        }
        return out;
    }

    /** One unit of a good on offer from seller to buyer: the gap is what it is worth to the buyer over the ask. */
    private record Offer(Commodity good, Stall seller, Stall buyer, long price, long gap) {
    }

    /** The unit the seller would sell and the buyer would buy, or null when either side says no. */
    private static Offer offer(Commodity c, Stall seller, Stall buyer, double keep, Terms terms) {
        double sellerTarget = seller.target.applyAsDouble(c);
        double buyerTarget = buyer.target.applyAsDouble(c);
        double sellerStock = seller.market.stock(c.id());
        if (sellerStock < 1 || sellerStock - 1 < sellerTarget) {
            return null; // nothing above its own target to spare
        }
        if (buyerTarget <= 0 || buyer.market.stock(c.id()) >= buyerTarget) {
            return null; // not short
        }
        long ask = seller.market.price(c, sellerTarget);
        long worth = (long) Math.floor(buyer.market.price(c, buyerTarget) * keep);
        long price = (ask + worth) / 2;
        if (worth <= ask || price - terms.tollPerUnit() < ask || price > buyer.market.treasury()) {
            return null; // no gap worth the road, or the buyer can't pay
        }
        return new Offer(c, seller, buyer, price, worth - ask);
    }

    /** The wider gap wins; ties keep the first found, so the order of goods and ends breaks them. */
    private static Offer better(Offer best, Offer next) {
        return next != null && (best == null || next.gap > best.gap) ? next : best;
    }

    private static void settle(Offer o, double keep, Terms terms) {
        o.seller.market.addStock(o.good.id(), -1);
        o.buyer.market.addStock(o.good.id(), keep);
        o.buyer.market.addTreasury(-o.price);
        o.seller.market.addTreasury(o.price - terms.tollPerUnit());
        if (terms.tollPerUnit() > 0) {
            terms.keeper().addTreasury(terms.tollPerUnit());
        }
    }

    private static final class Tally {
        final UUID from;
        final UUID to;
        final String good;
        int units;
        double received;
        long paid;
        long toll;

        Tally(UUID from, UUID to, String good) {
            this.from = from;
            this.to = to;
            this.good = good;
        }

        void add(double keep, long price, long tollPerUnit) {
            units++;
            received += keep;
            paid += price;
            toll += tollPerUnit;
        }
    }
}
