package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.RulesConfig;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile.rules.sense.Figures;

/** Shared reserve display rules. The server still owns spending, penalties and skill XP. */
public final class ReserveView {
    public static final double OFF = -1;
    public static final double LOW = FoodConfig.DEFAULTS.slowBelow()[0];
    public static final double CRITICAL = FoodConfig.DEFAULTS.slowBelow()[1];

    private ReserveView() {}

    public static int colour(double fraction) {
        return fraction < CRITICAL ? 0xFFB03A2E : fraction < LOW ? 0xFFD08A2E : 0xFFD9B44A;
    }

    /** The HUD receives a fraction. Undo division noise before flooring whole calories. */
    private static int whole(double fraction) {
        double calories = fraction * RulesConfig.DEFAULTS.maxCalories();
        return (int) Math.floor(Math.nextUp(calories));
    }

    /** A sliver can still earn XP. Never round it down to the empty state. */
    public static String amount(double calories, int precision) {
        if (calories <= 0) return "0";
        if (calories < 1) return "<1";
        return Figures.read(Math.floor(calories), 0, true, precision);
    }

    /** Leave off the grouping comma on rough counts so the unit fits a 58-pixel label. */
    public static String hudAmount(double fraction, int precision) {
        if (fraction <= 0) return "0";
        int count = whole(fraction);
        return count == 0 ? "<1" : Figures.read(count, 0, Figures.exact(precision), precision);
    }

    /** The whole-calorie readout can change even when no pixel moves. */
    public static boolean same(double a, double b) {
        if (a == b) return true;
        if (a <= 0 || b <= 0 || colour(a) != colour(b)) return false;
        return whole(a) == whole(b)
                && Fidelity.felt((float) a, Fidelity.CLOSE) == Fidelity.felt((float) b, Fidelity.CLOSE);
    }

    /** Keep the last sliver visible even at exact precision on the 70-pixel gauge. */
    public static float visible(double fraction, int width) {
        if (fraction < 0) return 1;
        if (fraction == 0) return 0;
        return Math.max(1f / width, (float) fraction);
    }

    public static String percent(double fraction) {
        if (fraction > 0 && fraction < .01) return "<1%";
        return (long) Math.floor(fraction * 100 + 1e-9) + "%";
    }
}
