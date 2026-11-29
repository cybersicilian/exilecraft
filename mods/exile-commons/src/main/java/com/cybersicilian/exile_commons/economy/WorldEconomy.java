package com.cybersicilian.exile_commons.economy;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The economy across every town on the server: the price level, the census it is set from, and what forgery has
 * done to it. No Minecraft types; the world glue reports each day's census and saves the fields.
 */
public final class WorldEconomy {
    /** Days of price level kept for the readout. */
    public static final int HISTORY_DAYS = 30;

    /** What a player was last seen holding: purse plus character level, so offline players still count. */
    public record Holder(long purse, int characterLevel, long lastSeenDay) {
    }

    /** One day's census: coin held by towns (treasuries and accounts) and each town's spending demand. */
    public record Census(long townMoney, double townDemand) {
    }

    /** What the day's step found. */
    public record Report(long money, double demand, double target, double level, double inflation) {
    }

    private final Map<UUID, Holder> holders = new HashMap<>();
    private final Deque<Double> history = new ArrayDeque<>();
    private double level = 1.0;
    private long forgedPassed;
    private long forgedCaught;

    public double level() {
        return level;
    }

    public void setLevel(double level) {
        this.level = level > 0 && Double.isFinite(level) ? level : 1.0;
    }

    public Map<UUID, Holder> holders() {
        return Collections.unmodifiableMap(holders);
    }

    public void see(UUID player, long purse, int characterLevel, long day) {
        holders.put(player, new Holder(Math.max(0, purse), Math.max(1, characterLevel), day));
    }

    public List<Double> history() {
        return List.copyOf(history);
    }

    public void restoreHistory(List<Double> days) {
        history.clear();
        for (double d : days) record(d);
    }

    private void record(double d) {
        history.addLast(d);
        while (history.size() > HISTORY_DAYS) history.removeFirst();
    }

    /** Copper of forged coin towns took as real, and the copper they caught and destroyed. */
    public long forgedPassed() {
        return forgedPassed;
    }

    public long forgedCaught() {
        return forgedCaught;
    }

    public void restoreForgery(long passed, long caught) {
        forgedPassed = Math.max(0, passed);
        forgedCaught = Math.max(0, caught);
    }

    public void forgeryPassed(long copper) {
        forgedPassed = Math.addExact(forgedPassed, Math.max(0, copper));
    }

    public void forgeryCaught(long copper) {
        forgedCaught = Math.addExact(forgedCaught, Math.max(0, copper));
    }

    /** Money in circulation and the demand for it today: towns plus every player seen within the active window. */
    public double[] moneyAndDemand(PriceLevel.Params p, Census census, long day) {
        double money = census.townMoney();
        double demand = census.townDemand();
        for (Holder h : holders.values()) {
            if (day - h.lastSeenDay() > p.activeDays()) continue;
            money += h.purse();
            demand += PriceLevel.playerReserve(p, h.characterLevel());
        }
        return new double[] {money, demand};
    }

    /** Runs one day: moves the price level toward its target and records it. */
    public Report day(PriceLevel.Params p, Census census, long day) {
        double[] md = moneyAndDemand(p, census, day);
        double target = PriceLevel.target(p, md[0], md[1]);
        double before = level;
        level = PriceLevel.step(p, level, target);
        record(level);
        return new Report(Math.round(md[0]), md[1], target, level, level / before - 1.0);
    }
}
