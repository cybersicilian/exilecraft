package com.cybersicilian.exile_commons.economy;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * One settlement's market: how much of each commodity it holds, what it wants, and the coins it can spend.
 * Every unit traded moves the stock, so a big sale walks the price down as it goes.
 */
public final class Market implements Treasury {
    /** The server's price level ({@link PriceLevel}); one for every market, set by the world economy each day. */
    private static volatile double priceLevel = 1.0;
    private final Map<String, Double> stock = new HashMap<>();
    private long treasury;
    /** The town's ring factor ({@link RingPrices}); not saved, the daily tick sets it from the town's place each second. */
    private double ringFactor = 1.0;

    public static double priceLevel() {
        return priceLevel;
    }

    public static void setPriceLevel(double level) {
        priceLevel = level > 0 && Double.isFinite(level) ? level : 1.0;
    }

    /** This town's price level: the server's, times its ring's factor ({@link RingPrices}, Q6 2026-12-16). */
    public double level() {
        return priceLevel * ringFactor;
    }

    public double ringFactor() {
        return ringFactor;
    }

    public void setRingFactor(double factor) {
        ringFactor = factor > 0 && Double.isFinite(factor) ? factor : 1.0;
    }

    public Market(long treasury) {
        this.treasury = treasury;
    }

    @Override public long treasury() {
        return treasury;
    }

    @Override public void addTreasury(long copper) {
        treasury = Math.max(0, treasury + copper);
    }

    public double stock(String commodity) {
        return stock.getOrDefault(commodity, 0.0);
    }

    public void setStock(String commodity, double amount) {
        stock.put(commodity, Math.max(0, amount));
    }

    public void addStock(String commodity, double amount) {
        setStock(commodity, stock(commodity) + amount);
    }

    public Map<String, Double> stockView() {
        return Collections.unmodifiableMap(stock);
    }

    /** Target stock for a commodity: about four days of the settlement's use. */
    public static double target(Commodity c, int population, double extraDailyUse) {
        return (c.dailyUse() * population + extraDailyUse) * PriceRule.TARGET_DAYS;
    }

    /** Current unit price before mood and relationship: stock moves it, the town's price level ({@link #level}) scales it. */
    public long price(Commodity c, double target) {
        return PriceLevel.apply(PriceRule.unitPrice(c.baseValue(), stock(c.id()), target), level());
    }

    /**
     * A player sells up to {@code units} to the town. The town pays unit by unit at the falling price, times
     * {@code factor} (mood x relationship, where above 1 means worse for the player), and stops when its
     * treasury can't cover the next unit.
     */
    public Trade sellToTown(Commodity c, int units, double target, double factor) {
        return sellToTown(c, units, target, factor, false);
    }

    /** As {@link #sellToTown(Commodity, int, double, double)}; {@code exact} (Precision's Exact Change) rounds each unit up. */
    public Trade sellToTown(Commodity c, int units, double target, double factor, boolean exact) {
        int done = 0;
        long paid = 0;
        for (int i = 0; i < units; i++) {
            long unit = paid(price(c, target) / Math.max(0.01, factor), exact);
            if (unit > treasury) {
                break;
            }
            treasury -= unit;
            paid += unit;
            addStock(c.id(), 1);
            done++;
        }
        return new Trade(done, paid);
    }

    /**
     * A player buys up to {@code units} from the town, unit by unit at the rising price times {@code factor},
     * limited by whole units in stock and the coins the player offers.
     */
    public Trade buyFromTown(Commodity c, int units, double target, double factor, long budget) {
        return buyFromTown(c, units, target, factor, budget, false);
    }

    /** As {@link #buyFromTown(Commodity, int, double, double, long)}; {@code exact} rounds each unit down. */
    public Trade buyFromTown(Commodity c, int units, double target, double factor, long budget, boolean exact) {
        int done = 0;
        long cost = 0;
        for (int i = 0; i < units; i++) {
            if (stock(c.id()) < 1) {
                break;
            }
            long unit = charged(price(c, target) * factor, exact);
            if (cost + unit > budget) {
                break;
            }
            cost += unit;
            addStock(c.id(), -1);
            done++;
        }
        treasury += cost;
        return new Trade(done, cost);
    }

    /**
     * What the town pays the player for one unit worth {@code copper}: to the nearest copper, or rounded up for a
     * customer with Exact Change (Precision), so the rounding never goes the merchant's way. Never under one copper.
     */
    public static long paid(double copper, boolean exact) {
        return Math.max(1, exact ? (long) Math.ceil(copper) : Math.round(copper));
    }

    /** What the player is charged for one unit worth {@code copper}: to the nearest copper, or rounded down when exact. */
    public static long charged(double copper, boolean exact) {
        return Math.max(1, exact ? (long) Math.floor(copper) : Math.round(copper));
    }

    /** Units moved and coins (copper) that changed hands. */
    public record Trade(int units, long coins) {
    }
}
