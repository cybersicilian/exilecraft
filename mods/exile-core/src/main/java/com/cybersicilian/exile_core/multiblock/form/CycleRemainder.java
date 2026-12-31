package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.nbt.CompoundTag;

/** Round deadlines to server ticks without losing a small upgrade on every cycle.
 * The residual is elapsed-time error, never work credit or an outstanding order.
 * Only one recurring clock per controller uses it. Old controllers start at zero. */
public final class CycleRemainder {
    private static final String KEY = "cycle_tick_error";
    private CycleRemainder() {}

    private static double adjusted(CompoundTag data, double ticks) {
        double carry = data.getDouble(KEY);
        if (!(carry >= -.5 && carry < .5)) carry = 0;
        return Math.min(Integer.MAX_VALUE, Math.max(1, ticks)) + carry;
    }

    /** Read without changing a live cam, including while stopped. */
    public static int preview(CompoundTag data, double ticks) {
        return ticks <= 0 ? 0 : (int) Math.round(adjusted(data, ticks));
    }

    /** Charge rounding once at the work boundary. Caller dirties the controller. */
    public static int take(CompoundTag data, double ticks) {
        double exact = adjusted(data, ticks);
        int whole = (int) Math.round(exact);
        double left = exact - whole;
        if (left == 0) data.remove(KEY);
        else data.putDouble(KEY, left);
        return whole;
    }
}
