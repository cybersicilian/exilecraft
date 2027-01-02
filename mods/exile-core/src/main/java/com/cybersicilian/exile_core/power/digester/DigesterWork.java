package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Earlier fractional delivery is a debt against one unit already in the load.
 * It is never offered again or counted as a complete unit before settlement. */
final class DigesterWork {
    private DigesterWork() {}

    static int delivered(FormedMachine m, DigesterFeed.Spec spec) {
        return Math.clamp(m.data().getInt("gas_delivered"), 0, spec.gasPerUnit() - 1);
    }

    static int quote(IFluidHandler dome, FluidStack gas, int jobs, int per, int credited) {
        return MeteredOutlet.quote(dome, gas, jobs, per, credited);
    }

    static boolean room(FormedMachine m, DigesterFeed.Spec spec) {
        var gas = spec.gas(1).orElse(FluidStack.EMPTY);
        return quote(BiogasDigester.dome(m, m.level()), gas, 1, spec.gasPerUnit(), delivered(m, spec)) > 0;
    }

    /** Vessel pressure can change between cycles. Sample the actual gas and
     * load without advancing either the agitation or the transfer clock. */
    static void meters(FormedMachine m, ServerLevel level, CompoundTag state, boolean capacity) {
        state.putString("kind", "digester");
        state.putBoolean("running", MachineSettings.running(m));
        state.putFloat("load", BiogasDigester.load(m));
        state.putFloat("sludge", m.data().getFloat(BiogasDigester.SLUDGE));
        state.putInt("partial", m.data().getInt("gas_delivered"));
        state.putInt("period", Math.max(1, m.data().getInt(BiogasDigester.PERIOD)));
        state.putLong("next", m.data().getLong(BiogasDigester.NEXT));
        if (capacity || !state.contains("capacity")) {
            state.putInt("capacity", BiogasDigester.loadCap(m));
            state.putInt("vessels", Bays.count(m));
            state.putDouble("warmth", BiogasDigester.warmth(level, m.controllerPos()));
        }
        state.putInt("warm", m.data().getInt("warm_vessels"));
        var dome = BiogasDigester.dome(m, level);
        boolean visible = dome != null && dome.getTanks() > 0;
        var held = visible ? dome.getFluidInTank(0) : FluidStack.EMPTY;
        state.putInt("stored_mb", held.getAmount());
        state.putInt("gas_capacity", visible ? dome.getTankCapacity(0) : 0);
        if (held.isEmpty()) state.remove("fluid");
        else state.putString("fluid", BuiltInRegistries.FLUID.getKey(held.getFluid()).toString());
        if (MachineActivity.sample(m, state)) m.changed();
    }

    static void refresh(FormedMachine m, ServerLevel level) {
        long phase = level.getGameTime() + m.controllerPos().asLong();
        if (Math.floorMod(phase, BiogasDigester.CHECK_TICKS) != 0) return;
        var state = MachineActivity.state(m.data()).copy();
        if (state.isEmpty()) {
            state.putString("status", "idle");
            cells(m, state);
        }
        meters(m, level, state, Math.floorMod(phase, 100) == 0);
    }

    private static void cells(FormedMachine m, CompoundTag state) {
        for (var role : new String[]{BiogasDigester.DOME, BiogasDigester.HATCH, BiogasDigester.OUTLET, BiogasDigester.VALVE})
            BiogasDigester.cell(m, role).ifPresent(p -> state.putLong(role, MachineActivity.local(m, p).asLong()));
    }

    static void report(FormedMachine m, ServerLevel level, String status, int accepted, int completed, int solids) {
        var state = new CompoundTag();
        cells(m, state);
        state.putLong("start", level.getGameTime());
        state.putInt("transfer", Math.clamp(m.data().getInt(BiogasDigester.PERIOD), 20, 100));
        state.putString("status", status);
        state.putInt("gas_added", accepted);
        state.putInt("completed", completed);
        state.putInt("sludge_items", solids);
        meters(m, level, state, true);
    }
}
