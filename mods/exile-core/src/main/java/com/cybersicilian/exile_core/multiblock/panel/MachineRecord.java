package com.cybersicilian.exile_core.multiblock.panel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * A machine's output over the last {@link #MINUTES} minutes, a count per minute of game time (#2552, the panel's
 * Record band). Kept in its panel host's {@link PanelHost#data()}; the machine calls {@link #add} when it makes
 * something, in whatever unit it makes (a blow, an ingot, a bolt of cloth).
 */
public final class MachineRecord {
    public static final int MINUTES = 20;
    static final int TICKS_PER_MINUTE = 1200;
    static final String TAG = "machine_record", MINUTE = "machine_record_minute";

    private MachineRecord() {}

    /** Counts {@code made} in the current minute. The caller saves the host ({@link PanelHost#changed()}). */
    public static void add(PanelHost machine, int made) {
        observe(machine, made);
        if (made > 0) {
            com.cybersicilian.exile_core.multiblock.form.Fittings.produced(machine);
            if (machine instanceof com.cybersicilian.exile_core.multiblock.form.FormedMachine formed)
                com.cybersicilian.exile_core.progress.OperatorCredit.produced(formed);
        }
    }

    /** A completed event with independent game effects. Count it without activating production
     * contacts, completion chimes or the machine's motion source. The caller still saves the host. */
    public static void observe(PanelHost machine, int made) {
        CompoundTag data = machine.data();
        long minute = minute(machine);
        int[] counts = rolled(data, minute);
        counts[MINUTES - 1] += made;
        data.putIntArray(TAG, counts);
        data.putLong(MINUTE, minute);
    }

    /** The counts, oldest first, the last the current minute. */
    public static List<Integer> series(PanelHost machine) {
        int[] counts = rolled(machine.data(), minute(machine));
        List<Integer> out = new ArrayList<>(MINUTES);
        for (int c : counts) out.add(c);
        return out;
    }

    private static long minute(PanelHost machine) { return machine.level().getGameTime() / TICKS_PER_MINUTE; }

    /** The saved counts moved on to {@code minute}: the minutes since the last count are empty. A copy. */
    private static int[] rolled(CompoundTag data, long minute) {
        int[] saved = data.getIntArray(TAG);
        int[] counts = saved.length == MINUTES ? saved.clone() : new int[MINUTES];
        long shift = minute - data.getLong(MINUTE);
        if (shift <= 0) return counts;
        if (shift >= MINUTES) return new int[MINUTES];
        int s = (int) shift;
        System.arraycopy(counts, s, counts, 0, MINUTES - s);
        Arrays.fill(counts, MINUTES - s, MINUTES, 0);
        return counts;
    }
}
