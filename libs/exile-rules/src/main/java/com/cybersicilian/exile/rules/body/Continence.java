package com.cybersicilian.exile.rules.body;

/**
 * The continence meter, after Abiotic Factor's: eating, drinking and time fill it from 0 to 1; going empties it and
 * gives waste, which is fertilizer. Past {@link Config#needAt} you need to go, past {@link Config#urgentAt} it slows
 * you, and at 1 you have an accident: the meter empties on the spot, the waste lands at your feet and you are soiled
 * until you wash. The meter is general (any fill-from-intake, empty-on-use need); the numbers are the pack's.
 */
public final class Continence {
    public enum Stage { FINE, NEED, URGENT }

    /**
     * Every tunable number. Fill per calorie eaten, per drink and per second of living; the stage lines; the urgent
     * slowdown (a share of movement speed); the least fill you can go with; the waste a full meter gives; and how
     * long soiling lasts if never washed, in seconds.
     */
    public record Config(double perCalorie, double perDrink, double perSecond, double needAt, double urgentAt,
                         double urgentSlowdown, double minimumToGo, int wastePerFull, double soiledSeconds,
                         double soiledSlowdown) {
        /** About one trip a day: ~2,000 calories (0.5), a few drinks (0.3) and the day itself (0.2). */
        public static final Config DEFAULTS = new Config(
                0.00025, 0.10, 0.2 / 1200.0,
                0.60, 0.85,
                0.05,
                0.25, 4,
                300.0, 0.10);
    }

    private double fill;

    public Continence() {}

    public Continence(double fill) { this.fill = clamp(fill); }

    public double fill() { return fill; }

    public boolean full() { return fill >= 1.0; }

    public void ate(double calories, Config cfg) { fill = clamp(fill + Math.max(0, calories) * cfg.perCalorie()); }

    public void drank(Config cfg) { fill = clamp(fill + cfg.perDrink()); }

    public void tick(double seconds, Config cfg) { fill = clamp(fill + Math.max(0, seconds) * cfg.perSecond()); }

    public Stage stage(Config cfg) {
        if (fill >= cfg.urgentAt()) return Stage.URGENT;
        if (fill >= cfg.needAt()) return Stage.NEED;
        return Stage.FINE;
    }

    /** The share of movement speed this stage takes off. */
    public double slowdown(Config cfg) { return stage(cfg) == Stage.URGENT ? cfg.urgentSlowdown() : 0; }

    public boolean canGo(Config cfg) { return fill >= cfg.minimumToGo(); }

    /** The waste the current fill would give: at least one, {@link Config#wastePerFull} for a full meter. */
    public int waste(Config cfg) { return Math.max(1, (int) Math.round(fill * cfg.wastePerFull())); }

    /** Goes: empties the meter and returns the waste, or 0 when there is not enough to go. */
    public int relieve(Config cfg) {
        if (!canGo(cfg)) return 0;
        int waste = waste(cfg);
        fill = 0;
        return waste;
    }

    /** An accident: empties the meter whatever the fill and returns the waste. */
    public int accident(Config cfg) {
        int waste = waste(cfg);
        fill = 0;
        return waste;
    }

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
}
