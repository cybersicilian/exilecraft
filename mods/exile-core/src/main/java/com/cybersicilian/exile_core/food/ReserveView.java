package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.sense.Fidelity;

/** Shared reserve display rules. The server still owns spending, penalties and skill XP. */
public final class ReserveView {
    public static final double OFF = -1;
    public static final double LOW = FoodConfig.DEFAULTS.slowBelow()[0];
    public static final double CRITICAL = FoodConfig.DEFAULTS.slowBelow()[1];

    private ReserveView() {}

    public static int colour(double fraction) {
        return fraction < CRITICAL ? 0xFFB03A2E : fraction < LOW ? 0xFFD08A2E : 0xFFD9B44A;
    }

    /** Skip sub-pixel changes unless the status or a Self Awareness step changed. */
    public static boolean same(double a, double b) {
        if (a == b) return true;
        if (a <= 0 || b <= 0 || colour(a) != colour(b)) return false;
        return Math.abs(a - b) < 1.0 / 128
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
