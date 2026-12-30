package com.cybersicilian.exile_commons.economy;

import java.util.List;
import java.util.Optional;

/**
 * A townsperson's shop in numbers, with no Minecraft types: what one trade (a lot) of a commodity holds and costs at
 * the town market's prices, and how its price is paid in coins. A shopkeeper sells their trade's product out of the
 * town's stock and buys the inputs their trade uses with the town's treasury (Ian, 2026-11-29), so every trade moves
 * the same market the Export Post, the shop counter and the daily step move.
 *
 * <p>A lot is priced unit by unit as the stock moves, the way {@link Market#sellToTown} and
 * {@link Market#buyFromTown} price a sale, and a quote holds while backed by the market. A customer may take up to
 * {@link #MAX_LOTS} lots before the shopkeeper prices again. Cheap goods come in lots worth about
 * {@link #SMALL_LOT} copper, goods over a silver each in lots worth about {@link #LARGE_LOT}, so a price is never
 * a handful of coins rounded badly.
 */
public final class ShopLots {
    /** Copper a lot of cheap goods is worth, roughly. */
    public static final long SMALL_LOT = 32;
    /** Copper a lot of goods dearer than a silver each is worth, roughly: ten silver, so rounding stays near 5%. */
    public static final long LARGE_LOT = 1000;
    /** Lots one visit can take at the price it opened with. */
    public static final int MAX_LOTS = 16;
    /** A shopkeeper buys an input until the town holds this many times its target stock. */
    public static final double WANT = 2.0;
    /** Coins stack to a hundred. */
    public static final int COIN_STACK = 100;

    /** Which way the goods go: the shopkeeper sells them to the player, or buys them from the player. */
    public enum Side { SELLS, BUYS }

    /**
     * One kind of trade at a shop: {@code units} of {@code commodity} for {@code copper}, at most {@code uses}
     * times this visit. For {@link Side#BUYS} the copper is what the payout coins are worth.
     */
    public record Lot(Side side, String commodity, int units, long copper, int uses, long limit) {
        public Lot(Side side, String commodity, int units, long copper, int uses) {
            this(side, commodity, units, copper, uses, side == Side.SELLS ? 1 : Long.MAX_VALUE);
        }

        public Lot withUses(int count) { return new Lot(side, commodity, units, copper, count, limit); }
    }

    /** A stack of coins. */
    public record Coin(Coins.Kind kind, int count) {
        public long value() {
            return kind.value * count;
        }
    }

    private ShopLots() {
    }

    /** The lot a shopkeeper sells from the town's stock, if the town has a whole lot to spare. */
    public static Optional<Lot> sells(Market market, Commodity c, double target, int maxStack) {
        return sells(market, c, target, maxStack, 1.0);
    }

    /**
     * The same lot with its price times {@code markup}, what this customer is charged (a grimy one pays more,
     * {@code Hygiene.priceFactor}); the lot's size is the market's, only the price moves.
     */
    public static Optional<Lot> sells(Market market, Commodity c, double target, int maxStack, double markup) {
        return sells(market, c, target, maxStack, markup, 0);
    }

    /**
     * The same lot, keeping {@code reserve} units back for the town (a day of what its people need, docs/economy.md):
     * the shopkeeper sells only what lies above it, so the last of the town's fuel is not for sale.
     */
    public static Optional<Lot> sells(Market market, Commodity c, double target, int maxStack, double markup,
                                      double reserve) {
        return sells(market, c, target, maxStack, markup, reserve, false);
    }

    /** As above; {@code exact} (Precision's Exact Change) rounds the price down, to the coin below, never up. */
    public static Optional<Lot> sells(Market market, Commodity c, double target, int maxStack, double markup,
                                      double reserve, boolean exact) {
        double stock = market.stock(c.id());
        double spare = Math.max(0, stock - Math.max(0, reserve));
        int units = Math.min(units(unit(market, c, stock, target), maxStack), (int) Math.floor(spare));
        if (units < 1) return Optional.empty();
        long total = 0, floor = 0;
        for (int i = 0; i < units; i++) {
            total += unit(market, c, stock - i, target);
            floor += TradePrices.floor(market, c, stock - i, target);
        }
        long copper = Math.max(value(cost(floor)), value(cost(Market.charged(total * markup, exact), exact)));
        if (copper < floor) return Optional.empty(); // the largest accepted coin stacks cannot carry this lot
        int uses = (int) Math.min(MAX_LOTS, Math.floor(spare / units));
        return Optional.of(new Lot(Side.SELLS, c.id(), units, copper, uses, floor));
    }

    /** The lot a shopkeeper buys for the town, while the town wants more and its treasury can pay. */
    public static Optional<Lot> buys(Market market, Commodity c, double target, int maxStack) {
        return buys(market, c, target, maxStack, false);
    }

    /** As above; {@code exact} (Precision's Exact Change) rounds the payout up to the next coin. */
    public static Optional<Lot> buys(Market market, Commodity c, double target, int maxStack, boolean exact) {
        double stock = market.stock(c.id());
        double wanted = TradePrices.remaining(c, stock, target);
        int units = Math.min(units(unit(market, c, stock, target), maxStack), (int) Math.floor(wanted));
        if (units < 1) return Optional.empty();
        long total = 0, cap = 0;
        for (int i = 0; i < units; i++) {
            total += TradePrices.bid(market, c, stock + i, target, 1, exact);
            cap += TradePrices.boundary(market, c, stock + i + 1, target);
        }
        long copper = boundedPayout(total, cap, exact);
        long uses = Math.min(MAX_LOTS, Math.min((long) Math.floor(wanted / units), market.treasury() / copper));
        return uses < 1 ? Optional.empty() : Optional.of(new Lot(Side.BUYS, c.id(), units, copper, (int) uses, cap));
    }

    /**
     * A price after a haggled deal of {@code percent} off (#2280), in whole coins rounded the buyer's way, so the deal
     * is never rounded back up; never under one copper.
     */
    public static long off(long copper, int percent) {
        return Math.max(1, value(cost(com.cybersicilian.exile.rules.folk.Haggle.price(copper, percent), true)));
    }

    /** The best executable ask on this shelf, preserving both the resale boundary and the import floor. */
    public static Lot bestAsk(Lot lot) {
        if (lot.side() != Side.SELLS) return lot;
        long price = value(cost(Math.max(1, lot.limit())));
        return price < lot.copper() ? new Lot(lot.side(), lot.commodity(), lot.units(), price, lot.uses(), lot.limit()) : lot;
    }

    /** A lot sold at a haggled price: the same goods, {@code percent} off. */
    public static Lot off(Lot lot, int percent) {
        long price = Math.max(value(cost(lot.limit())), off(lot.copper(), percent));
        return new Lot(lot.side(), lot.commodity(), lot.units(), price, lot.uses(), lot.limit());
    }

    /**
     * A lot that costs at least {@code copper} (an import is never cheaper than where it was made plus the road,
     * #2281), in whole coins rounded up.
     */
    public static Lot atLeast(Lot lot, long copper) {
        long floor = value(cost(Math.max(1, copper)));
        return new Lot(lot.side(), lot.commodity(), lot.units(), Math.max(floor, lot.copper()), lot.uses(),
                Math.max(floor, lot.limit()));
    }

    /** One lot changing hands: the town's stock and treasury move by exactly the lot. */
    public static void apply(Market market, Lot lot) {
        boolean sold = lot.side() == Side.SELLS;
        market.addStock(lot.commodity(), sold ? -lot.units() : lot.units());
        market.addTreasury(sold ? lot.copper() : -lot.copper());
    }

    /** Units in a lot of goods at this unit price. */
    static int units(long unitPrice, int maxStack) {
        long per = unitPrice >= Coins.TOPAZ ? LARGE_LOT : SMALL_LOT;
        long n = (per + unitPrice - 1) / Math.max(1, unitPrice);
        return (int) Math.max(1, Math.min(Math.max(1, maxStack), n));
    }

    /**
     * Coins a buyer pays for {@code copper}, in at most two stacks (a trade asks for two costs): the largest kind
     * it reaches and the next one down, rounded up to the smaller coin.
     */
    public static List<Coin> cost(long copper) {
        return cost(copper, false);
    }

    /** As {@link #cost(long)}; {@code exact} rounds down to the smaller coin instead, so the buyer never pays over. */
    public static List<Coin> cost(long copper, boolean exact) {
        Coins.Kind[] kinds = Coins.Kind.values();
        int k = 0;
        while (k + 1 < kinds.length && kinds[k + 1].value <= copper) k++;
        long top = Math.max(1, copper / kinds[k].value);
        if (k == 0) return List.of(new Coin(kinds[0], (int) Math.min(top, COIN_STACK)));
        long rest = copper - top * kinds[k].value;
        long low = exact ? rest / kinds[k - 1].value : (rest + kinds[k - 1].value - 1) / kinds[k - 1].value;
        if (low >= COIN_STACK) {
            top++;
            low = 0;
        }
        Coin a = new Coin(kinds[k], (int) Math.min(top, COIN_STACK));
        return low == 0 ? List.of(a) : List.of(a, new Coin(kinds[k - 1], (int) low));
    }

    /** The one stack a seller is paid for {@code copper}: the smallest kind that fits a stack, to the nearest coin. */
    public static Coin payout(long copper) {
        return payout(copper, false);
    }

    /** As {@link #payout(long)}; {@code exact} rounds up to the next coin, so the seller is never paid under. */
    public static Coin payout(long copper, boolean exact) {
        Coins.Kind[] kinds = Coins.Kind.values();
        int k = 0;
        while (k + 1 < kinds.length && copper > (long) COIN_STACK * kinds[k].value) k++;
        long n = exact ? (copper + kinds[k].value - 1) / kinds[k].value : Math.round((double) copper / kinds[k].value);
        return new Coin(kinds[k], (int) Math.max(1, Math.min(COIN_STACK, n)));
    }

    /** One stack must represent the displayed debit exactly, including at 101 and 10,001. */
    public static long boundedPayout(long requested, long cap, boolean exact) {
        Coin rounded = payout(Math.min(requested, cap), exact);
        if (rounded.value() <= cap) return rounded.value();
        long denomination = rounded.kind().value;
        return cap / denomination * denomination;
    }

    /** The actual coins tendered for a bundle. Even Exact Change cannot round through a resale floor. */
    public static long charge(long copper, long minimum, boolean exact) {
        long paid = value(cost(Math.max(1, copper), exact));
        return paid >= minimum ? paid : value(cost(minimum));
    }

    static long value(List<Coin> coins) {
        long v = 0;
        for (Coin c : coins) v += c.value();
        return v;
    }

    /** A unit's price at a stock level, at the town's price level, as {@link Market#price} has it. */
    static long unit(Market market, Commodity c, double stock, double target) {
        return TradePrices.at(market, c, stock, target);
    }

    /**
     * What a specialist's ware costs today: its base copper at the server's price level, cheaper from a happy seller
     * and dearer from an unhappy one ({@code Mood.priceFactor}); never less than one copper.
     */
    public static long warePrice(long copper, double priceLevel, double moodFactor) {
        return Math.max(1, Math.round(copper * priceLevel * moodFactor));
    }
}
