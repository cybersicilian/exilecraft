package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.multiblock.form.BeamWork;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Keep passive settling and powered pressing distinct even in the same tick.
 * Water already credited to a previous intake can leave on its own. */
final class ReclaimWork {
    final FormedMachine m;
    final ProcessWork.Batch input = new ProcessWork.Batch(), output = new ProcessWork.Batch();
    final MeteredOutlet.Receiver port;
    final int cap;
    int sewage, scraps, addedSludge, water, retried;
    boolean waterBlocked;

    ReclaimWork(FormedMachine m) {
        this.m = m;
        this.cap = Reclaimer.loadCap(m);
        this.port = receiver(m);
    }

    private static MeteredOutlet.Receiver receiver(FormedMachine m) {
        return MeteredOutlet.at(m, Reclaimer.cell(m, Reclaimer.WATER).orElse(null), Reclaimer.water(m, m.level()));
    }

    void settle() {
        if (port == null || !port.pending()) return;
        var issued = port.retry();
        output.fluid(issued, issued.getAmount());
        retried = issued.getAmount();
        waterBlocked = port.pending();
    }

    /** Extract only the quoted material. Do not turn a replacement stack
     * or an unexpected extra into solids. Preserve the actual returned item. */
    ItemStack take(ServerLevel level, IItemHandler inlet, int slot, ItemStack expected, int n) {
        if (n <= 0 || expected.isEmpty()) return ItemStack.EMPTY;
        var sample = expected.copyWithCount(1);
        var trial = inlet.extractItem(slot, n, true);
        if (trial.isEmpty() || !ItemStack.isSameItemSameComponents(sample, trial)) return ItemStack.EMPTY;
        int ask = Math.min(n, trial.getCount());
        var got = inlet.extractItem(slot, ask, false);
        if (got.isEmpty()) return ItemStack.EMPTY;
        if (got.getCount() > ask || !ItemStack.isSameItemSameComponents(sample, got)) {
            var left = ItemHandlerHelper.insertItemStacked(inlet, got, false);
            if (!left.isEmpty()) Block.popResource(level, Reclaimer.cell(m, Reclaimer.INLET).orElse(m.controllerPos()), left);
            return ItemStack.EMPTY;
        }
        input.add(got);
        return got;
    }

    boolean canSettle(FluidStack water) {
        if (water.isEmpty()) return true;
        if (port != null && !port.pending() &&
                MeteredOutlet.quote(port.tank(), water, 1, water.getAmount(), 0) == water.getAmount()) return true;
        waterBlocked = true;
        return false;
    }

    void wet(FluidStack required) {
        sewage++;
        if (required.isEmpty()) return;
        int delivered = port.offer(required, false);
        output.fluid(required, delivered);
        water = Math.clamp((long) water + delivered, 0, Integer.MAX_VALUE);
        waterBlocked |= port.pending();
    }

    void commit(Reclaimer.Cycle c, ReclaimerSpec.Product product) {
        boolean moved = !input.empty() || !output.empty();
        if (moved) ProcessWork.commit(m, m.data().getInt(Reclaimer.PERIOD), input, output,
                ProcessWork.Destination.CHUTE);
        var state = BeamWork.outcome(m, c.step().name().toLowerCase(Locale.ROOT),
                c.pressed() * Reclaimer.PRESS_FE, moved);
        state.putInt("sewage", sewage);
        state.putInt("scraps", scraps);
        state.putInt("added_sludge", addedSludge);
        state.putInt("water_mb", Math.clamp((long) water + retried, 0, Integer.MAX_VALUE));
        state.putInt("retry_mb", retried);
        state.putBoolean("water_blocked", waterBlocked);
        state.putInt("pressed", c.pressed());
        if (c.pressed() > 0) {
            state.putString("product", BeamWork.item(new ItemStack(product.item())));
            state.putInt("spent_solids", c.pressed() * product.solids());
            state.putInt("spent_sludge", c.pressed() * product.sludge());
        }
        publish(m, state, port, cap);
    }

    private static void publish(FormedMachine m, CompoundTag state, MeteredOutlet.Receiver r, int capacity) {
        state.putFloat("solids", Reclaimer.solids(m));
        state.putInt("sludge", Reclaimer.sludge(m));
        state.putInt("capacity", capacity);
        for (String key : new String[]{Reclaimer.INLET, Reclaimer.OUTLET, Reclaimer.WATER, Reclaimer.PRESS})
            BeamWork.cell(m, state, key, Reclaimer.cell(m, key));
        BeamWork.tank(state, r);
        state.putInt("water_capacity", state.getInt("tank_capacity"));
        BeamWork.publish(m, state, "reclaimer", Reclaimer.CHARGE_FE);
    }

    static void refresh(FormedMachine m) {
        var state = MachineActivity.state(m.data()).copy();
        long phase = m.level().getGameTime() + m.controllerPos().asLong();
        int cap = state.contains("capacity") && Math.floorMod(phase, 100) != 0
                ? state.getInt("capacity") : Reclaimer.loadCap(m);
        publish(m, state, receiver(m), cap);
    }
}
