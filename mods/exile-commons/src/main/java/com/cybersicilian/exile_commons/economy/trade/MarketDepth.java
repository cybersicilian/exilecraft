package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.Market.Limit;
import com.cybersicilian.exile_commons.economy.Market.Quote;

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
        long price = TradePrices.bid(market, c, market.stock(c.id()), target, 1, false);
        if (price <= 0 || price < floor) return book;
        var q = market.quoteSale(c, stack, target, 1, false, price);
        return q.units() == 0 ? book : book.with(false, new Lot(1, price, q.units()));
    }

    /** A visit locks one offer. Choose the largest fill, then the best total for that fill.
     * Keep the lot size so a partial cargo can be matched to the same offer at the shop. */
    public record Fill(int perLot, Quote quote) {
        public static Fill best(Fill previous, Lot lot, boolean buying, int quantity, long funds) {
            int requested = quantity / lot.units;
            int lots = (int) Math.min(Math.min(requested, lot.lots), Math.max(0, funds) / lot.price);
            int units = lots * lot.units;
            long total = lots * lot.price;
            if (previous != null && (previous.quote.units() > units || previous.quote.units() == units
                    && (buying ? previous.quote.coins() <= total : previous.quote.coins() >= total))) return previous;
            Limit limit = units == quantity ? Limit.FILLED
                    : lots == requested ? Limit.WHOLE_LOT
                    : lots == lot.lots ? Limit.OFFER : buying ? Limit.PURSE : Limit.TREASURY;
            return new Fill(lot.units, new Quote(units, total, lot.price, lot.price, limit));
        }
    }
}
