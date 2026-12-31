package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import java.util.function.DoubleSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * A processor may check its gates again while stopped. Keep the displayed position
 * independent of that check. A running interval is identified by its actual start,
 * so two fast passes at the same dial position remain distinguishable.
 *
 * Only the existing server schedule and state refresh write these readings. No
 * inferred inventory changes, recipe costs, network requests or client writes.
 */
public final class BatchClock {
    private static final String HAND = "hand_process", READY = "stroke_ready", RECOVERY = "stroke_period";
    private static final String TICKS = "cycle_ticks";
    private static final String START = "cycle_started";
    private static final String INTERVAL = "panel_interval", PERIOD = "period", NEXT = "next";
    private static final String PARK = "parked_stroke";
    public static final long UNKNOWN = Long.MIN_VALUE;

    private BatchClock() {}

    static void schedule(CompoundTag data, String next, long now, int ticks) {
        data.putInt(TICKS, ticks);
        data.putLong(next, now + ticks);
        data.putLong(START, now);
    }

    public static long started(CompoundTag data) {
        if (data.getBoolean(HAND)) {
            int duration = recovery(data);
            return duration > 0 ? data.getLong(READY) - duration : UNKNOWN;
        }
        if (data.contains(START, Tag.TAG_LONG)) return data.getLong(START);
        int duration = interval(data);
        return duration > 0 ? data.getLong(NEXT) - duration : UNKNOWN;
    }

    static int period(CompoundTag data, int fallback) {
        int ticks = data.getBoolean(HAND) ? recovery(data) : data.getInt(TICKS);
        if (ticks <= 0 && !data.getBoolean(HAND)) ticks = interval(data);
        return ticks > 0 ? ticks : fallback;
    }

    public static boolean sync(FormedMachine machine, MachinePanelSource source, MachinePanel.Kind state) {
        var data = machine.data();
        boolean enabled = false;
        if (paired(data)) {
            String group = machine.spec().group();
            var clock = ControlPart.of(machine).map(ControlPart::clock).orElse(ControlPart.Clock.AUTO);
            enabled = interval(clock, machine.definition().getNamespace(),
                    group.isEmpty() ? machine.definition().getPath() : group);
        }
        boolean changed = bind(data, enabled);
        if (period(data, 0) == 0) return sync(data, state, () -> 0) || changed;
        if (machine.data().getBoolean(HAND) && state != MachinePanel.Kind.WORKING
                && MachineSettings.running(machine)) {
            // A paid recovery can finish with an empty bed. A new stop has no
            // authority to keep the previous cycle's parked pose after release.
            return sync(data, MachinePanel.Kind.WORKING, () -> 0) || changed;
        }
        return sync(data, state, () -> {
            if (source instanceof StockMachine stock) return stock.progress(machine);
            if (interval(data) > 0) return position(data, machine.level().getGameTime(), 0);
            var flow = source.flow(machine);
            return flow == null || flow == MachinePanel.Flow.NONE ? Double.NaN : flow.progress();
        }) || changed;
    }

    // A retry poll is not a process clock. Opt in only families whose flow uses
    // this exact interval. Other machines keep their own drying or growth readings.
    static boolean interval(ControlPart.Clock clock, String namespace, String family) {
        return switch (clock) {
            case FLOW -> false;
            case INTERVAL -> true;
            case AUTO -> namespace.equals("exile_core") && switch (family) {
                case "lumber_factory", "machine_shop", "stoneworks_yard", "biogas_digester",
                     "fish_weir", "evaporation_tower", "deep_bore", "field_gantry", "reclaimer",
                     "milking_parlour", "abattoir" -> true;
                default -> false;
            };
        };
    }

    private static boolean paired(CompoundTag data) {
        return !data.getBoolean(HAND) && !data.contains(TICKS) && !data.contains(START)
                && data.contains(PERIOD, Tag.TAG_INT) && data.contains(NEXT, Tag.TAG_LONG)
                && data.getInt(PERIOD) > 0 && data.getLong(NEXT) >= data.getInt(PERIOD);
    }

    static boolean bind(CompoundTag data, boolean enabled) {
        boolean use = enabled && paired(data);
        if (use == data.getBoolean(INTERVAL)) return false;
        if (use) data.putBoolean(INTERVAL, true);
        else data.remove(INTERVAL);
        data.remove(PARK);
        return true;
    }

    private static int interval(CompoundTag data) {
        return data.getBoolean(INTERVAL) && paired(data) ? data.getInt(PERIOD) : 0;
    }

    static boolean sync(CompoundTag data, MachinePanel.Kind state, DoubleSupplier stroke) {
        if (state == MachinePanel.Kind.WORKING || period(data, 0) == 0) {
            if (!data.contains(PARK)) return false;
            data.remove(PARK);
            return true;
        }
        if (Float.isFinite(parked(data))) return false;
        double value = stroke.getAsDouble();
        if (!Double.isFinite(value)) return false;
        data.putFloat(PARK, (float) Math.clamp(value, 0, 1));
        return true;
    }

    private static float parked(CompoundTag data) {
        if (!data.contains(PARK, Tag.TAG_FLOAT)) return Float.NaN;
        float value = data.getFloat(PARK);
        return value >= 0 && value <= 1 ? value : Float.NaN;
    }

    static float progress(CompoundTag data, String next, long now, int fallback) {
        float stopped = parked(data);
        if (Float.isFinite(stopped)) return stopped;
        long left = data.getLong(next) - now;
        return 1f - Math.clamp(left / (float) Math.max(1, period(data, fallback)), 0f, 1f);
    }

    private static int recovery(CompoundTag data) {
        int ticks = data.getInt(RECOVERY);
        return ticks > 0 && data.contains(READY, Tag.TAG_LONG) && data.getLong(READY) >= ticks ? ticks : 0;
    }

    /** Display-only. HandProcess.progress still guards payments and uses the real due time. */
    static MachinePanel.Flow display(CompoundTag data, MachinePanel.Flow live) {
        if (live == null || live == MachinePanel.Flow.NONE || period(data, 0) == 0) return live;
        float held = parked(data);
        return Float.isFinite(held) ? new MachinePanel.Flow(live.in(), held, live.out()) : live;
    }

    /** Absolute time is never downcast. Missing schedules have no moving position. */
    public static double position(CompoundTag data, long tick, double partial) {
        float held = parked(data);
        if (Float.isFinite(held)) return held;
        long start = started(data);
        int ticks = period(data, 0);
        if (start == UNKNOWN || start < 0 || ticks <= 0) return Double.NaN;
        if (tick < start) return 0;
        return Math.clamp((tick - start + Math.clamp(partial, 0, 1)) / ticks, 0, 1);
    }

    public static boolean parkedForDisplay(CompoundTag data) { return Float.isFinite(parked(data)); }
}
