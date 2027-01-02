package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Keep the live capacitor separate from the last paid operation. A charged
 * machine may finish work with no incident beam. A reading never means it fired. */
public final class BeamWork {
    private BeamWork() {}

    public static String item(ItemStack s) {
        return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    public static void cell(FormedMachine m, CompoundTag state, String role, Optional<BlockPos> p) {
        if (p.isPresent()) state.putLong(role, MachineActivity.local(m, p.get()).asLong());
        else state.remove(role);
    }

    public static int transfer(FormedMachine m) {
        return Math.clamp(m.data().getInt("period"), 1, 100);
    }

    /** Start only on a successful mutation. Re-reading or reloading cannot
     * start an animation at the time of observation. */
    public static CompoundTag outcome(FormedMachine m, String status, long paid, boolean moved) {
        var q = new CompoundTag();
        q.putString("status", status);
        q.putLong("charge_used", paid);
        if (moved) {
            q.putLong("start", m.level().getGameTime());
            q.putInt("transfer", transfer(m));
        }
        return q;
    }

    public static void publish(FormedMachine m, CompoundTag q, String kind, long limit) {
        q.putString("kind", kind);
        if (!q.contains("status")) q.putString("status", "idle");
        q.putBoolean("running", MachineSettings.running(m));
        q.putLong("charge", m instanceof BlockEntity be ? BeamCharge.get(be) : 0);
        q.putLong("charge_limit", limit);
        q.putInt("period", Math.max(1, m.data().getInt("period")));
        q.putLong("next", m.data().getLong("next"));
        if (MachineActivity.sample(m, q)) m.changed();
    }

    public static void tank(CompoundTag q, MeteredOutlet.Receiver port) {
        if (port == null || port.tank().getTanks() <= 0) {
            for (var key : new String[]{"reserved", "reserved_fluid", "reserved_mb", "stored_mb",
                    "stored_fluid", "tank_capacity"}) q.remove(key);
            return;
        }
        port.sample(q);
        var fluid = port.tank().getFluidInTank(0);
        q.putInt("stored_mb", fluid.getAmount());
        q.putInt("tank_capacity", port.tank().getTankCapacity(0));
        if (fluid.isEmpty()) q.remove("stored_fluid");
        else q.putString("stored_fluid", BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString());
    }
}
