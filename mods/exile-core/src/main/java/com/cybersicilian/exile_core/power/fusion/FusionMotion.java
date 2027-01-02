package com.cybersicilian.exile_core.power.fusion;

import static com.cybersicilian.exile_core.power.fusion.FusionReactor.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** The plasma, ignition capacitor and export circuit have separate receipts. */
final class FusionMotion {
    private FusionMotion() {}

    static void local(FormedMachine m, String event, String port, int count, long value) {
        MachineActivity.emit(m, event, 10, cell(m, port).orElse(null), null, ItemStack.EMPTY, count, -1, value);
    }

    static void generated(FormedMachine m, int ticks, long made) {
        if (made <= 0 || ticks <= 0) return;
        MachineActivity.emit(m, "fusion_generate", Math.min(CHECK_TICKS, ticks), null, cell(m, POWER_PORT).orElse(null),
                ItemStack.EMPTY, ticks, -1, made);
        var sample = MachineActivity.state(m.data()).copy();
        sample.putLong("generation_at", m.level().getGameTime());
        sample.putInt("generation_ticks", Math.min(CHECK_TICKS, ticks));
        sample.putLong("generated", made);
        sample.putString("status", "generating");
        MachineActivity.sample(m, sample);
    }

    /** Exports can be pushed by a frame or pulled repeatedly from an actual
     * cable. Do not read a neighbouring handler here: it can call us back. */
    static void exported(FormedMachine m, long accepted) {
        if (accepted <= 0 || m.level().isClientSide()) return;
        long now = m.level().getGameTime();
        var sample = MachineActivity.state(m.data()).copy();
        long total = sample.getLong("export_at") == now ? sample.getLong("exported") : 0;
        sample.putLong("export_at", now);
        sample.putLong("exported", total + accepted);
        MachineActivity.sample(m, sample);
        local(m, "fusion_export", POWER_PORT, 1, accepted);
    }

    static void stopped(FormedMachine m, String reason) {
        var sample = MachineActivity.state(m.data()).copy();
        sample.remove("generation_at");
        sample.remove("generated");
        sample.remove("generation_ticks");
        sample.putString("status", reason);
        MachineActivity.sample(m, sample);
        MachineActivity.emit(m, "fusion_stop", 10, null, null, ItemStack.EMPTY, 0, -1, 0);
    }

    static boolean observe(FormedMachine m, Fuel feed) {
        var s = MachineActivity.state(m.data()).copy();
        int n = rings(m);
        long cost = ignition(m), time = m.level().getGameTime(), cap = capacity(m);
        int held = feed.held();
        s.putInt("rings", n);
        s.putLong("charge", beam(m));
        s.putLong("ignite", cost);
        s.putInt("tritium", held);
        s.putInt("burn_ticks", burnTicks());
        s.putLong("rate", (long)fePerTick() * n);
        s.putLong("capacity", cap);
        if (s.contains("export_at") && time - s.getLong("export_at") >= CHECK_TICKS) {
            s.remove("export_at");
            s.remove("exported");
        }
        long age = time - s.getLong("generation_at");
        boolean live = lit(m) && age >= 0 && age < s.getInt("generation_ticks");
        if (!live) {
            s.remove("generation_at");
            s.remove("generation_ticks");
            s.remove("generated");
        }
        boolean fuelled = remaining(m) > 0 || held >= n;
        s.putString("status", !MachineSettings.running(m) ? "held"
                : live ? "generating" : energy(m) >= cap ? "full"
                : !fuelled ? "no_tritium" : lit(m) ? "containment"
                : beam(m) < cost ? "charging" : "ready");
        return MachineActivity.sample(m, s);
    }
}
