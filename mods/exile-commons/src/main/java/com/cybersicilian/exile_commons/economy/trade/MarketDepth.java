package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.PriceLevel;
import com.cybersicilian.exile_commons.economy.PriceRule;

/** Best executable lot on each side, from the player's point of view. Counters share a treasury and stock. */
public final class MarketDepth {
    private MarketDepth() {}

    /** Nearby at the first level, the full local errand range at mastery. */
    public static int radius(int trade) {
        return 512 + 1536 * (Math.clamp(trade, 1, XpCurve.MAX_LEVEL) - 1) / (XpCurve.MAX_LEVEL - 1);
    }

    public record Lot(int units, long price, int lots) {
        public Lot {
            if (units <= 0 || price <= 0 || lots <= 0) throw new IllegalArgumentException("Empty market lot");
        }

        public long volume() { return (long) units * lots; }
    }

    public record Book(Lot buy, Lot sell) {
        public static final Book EMPTY = new Book(null, null);

        /** Compare per unit, then prefer greater depth. Adding two keepers' uses would count shared stock twice. */
        public Book with(boolean buying, Lot offer) {
            Lot previous = buying ? buy : sell;
            if (previous != null) {
                int order = Long.compare(offer.price * previous.units, previous.price * offer.units);
                if (buying ? order > 0 : order < 0) return this;
                if (order == 0 && (offer.volume() < previous.volume()
                        || offer.volume() == previous.volume() && offer.units >= previous.units)) return this;
            }
            return buying ? new Book(offer, sell) : new Book(buy, offer);
        }
    }

    /** The counter pays less as stock rises. Count only units at the first price, up to one stack. */
    public static Book counter(Book book, Market market, Commodity c, double target, long floor, int stack) {
        long price = market.price(c, target);
        int limit = (int) Math.min(stack, market.treasury() / price);
        if (limit <= 0 || price < floor) return book;
        int count = 1;
        while (count < limit && PriceLevel.apply(PriceRule.unitPrice(c.baseValue(), market.stock(c.id()) + count,
                target), market.level()) == price) count++;
        return book.with(false, new Lot(1, price, count));
    }
}
