package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;

/**
 * The derived quantities: sums over town ledgers, never stored. Levies and defences are in thousandths of a fighter
 * so integer rounding never zeroes a hamlet; loyalty and reach are permille. Doubles appear only in the two odds
 * functions, through {@link StrictMath}, and are used at once.
 */
public final class Power {
    private Power() {
    }

    /** L_t = (⌈pop·levyShare/1000⌉ + guards) · (500 + mood/2)/1000, in thousandths. */
    public static long levy(TownView t, Culture c) {
        long raised = (t.population() * (long) c.levyShare() + 999) / 1000 + t.guards();
        return raised * (500 + t.moodPermille() / 2);
    }

    /** D_t = L_t·(1 + walls/4)·min(1, stockDays/8). */
    public static long defence(TownView t, Culture c) {
        return levy(t, c) * (4 + t.walls()) / 4 * Math.min(8, Math.max(0, t.stockDays())) / 8;
    }

    /** λ = clamp((opinion + 50)/100, 0, 1), permille. */
    public static int loyalty(int opinion) {
        return Math.max(0, Math.min(1000, (opinion + 50) * 10));
    }

    /** e(h) = 1/(1 + (h/4)²), permille. */
    public static int reach(int hops) {
        return (int) StrictMath.round(1000.0 / (1.0 + (hops / 4.0) * (hops / 4.0)));
    }

    /** A vassal's power as its liege counts it: λ·e(h)·P_v. */
    public static long vassalShare(long power, int opinion, int hops) {
        return power * loyalty(opinion) / 1000 * reach(hops) / 1000;
    }

    /** Off-screen siege odds: p = A²/(A² + D²). */
    public static double siegeOdds(long attack, long defence) {
        double a = attack;
        double d = defence;
        if (a <= 0) return 0;
        return a * a / (a * a + d * d);
    }

    /** Revolt chance: p = 0.5·σ((F/P_liege − 0.6)/0.15). */
    public static double revoltChance(long faction, long liege) {
        double ratio = liege <= 0 ? 10 : (double) faction / liege;
        return 0.5 / (1 + StrictMath.exp(-(ratio - 0.6) / 0.15));
    }

    /** Death chance a season: q = 0.0012·e^(0.022·(age − 120)), capped at 0.25. */
    public static double deathChance(int ageTurns) {
        return Math.min(0.25, 0.0012 * StrictMath.exp(0.022 * (ageTurns - 120)));
    }
}
