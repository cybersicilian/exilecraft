package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** One shaft stroke and its local warp and cloth beam, in bolts. */
final class LoomLine implements QueuedProcessor.Line {
    private final FormedMachine machine;
    private final FormedStock stock;
    private boolean spent;

    LoomLine(FormedMachine machine) {
        this.machine = machine;
        this.stock = PowerLoom.stock(machine);
    }

    @Override public String unit() { return "bolts"; }
    @Override public Component name(int plan) { return Component.translatable("exile_core.machine.production.weave"); }
    @Override public boolean accepts(ItemStack input) { return PowerLoom.weave(input).isPresent(); }
    @Override public List<ItemStack> inputs() {
        return stock.count() > 0 ? List.of(stock.kind().copy()) : List.of();
    }

    @Override public QueuedProcessor.Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
        if (spent || plan != 0 || budget <= 0) return QueuedProcessor.Pass.stop(Status.WAITING);
        if (!MachineSettings.running(machine)) return QueuedProcessor.Pass.stop(Status.PAUSED);
        ItemStack input = stock.kind();
        // A pinned target can remain satisfied even after the last yarn has been consumed.
        ItemStack sample = filter.isEmpty() ? input : filter;
        var selected = PowerLoom.weave(sample).orElse(null);
        if (target > 0 && selected != null && stock.onTable(selected.out()) >= target)
            return QueuedProcessor.Pass.stop(Status.STOCKED);
        if (stock.count() == 0 || !filter.isEmpty() && !ItemStack.isSameItemSameComponents(filter, input))
            return QueuedProcessor.Pass.stop(Status.INPUT);
        var weave = PowerLoom.weave(input).orElse(null);
        if (weave == null) return QueuedProcessor.Pass.stop(Status.RECIPE);
        int mounted = PowerLoom.mountedBolts(machine);
        if (PowerLoom.speed(machine) < PowerLoom.MIN_RPM || mounted <= 0)
            return QueuedProcessor.Pass.stop(Status.POWER);
        int jobs = Math.max(1, MachinePanels.upgrades(machine).stats().jobs());
        int limit = Math.min(budget, Math.min(stock.count() / weave.in(), jobs * mounted));
        if (limit <= 0) return QueuedProcessor.Pass.stop(Status.INPUT);
        int deficit = target > 0 ? target - stock.onTable(weave.out()) : 0;
        var outputs = new ArrayList<ItemStack>();
        int units = 0;
        while (units < limit) {
            outputs.add(weave.out().copy());
            if (!stock.fits(outputs)) break;
            units++;
            if (target > 0 && (long) units * weave.out().getCount() >= deficit) break;
        }
        if (units == 0) return QueuedProcessor.Pass.stop(Status.FULL);
        var bill = PanelReadings.batch(input.copyWithCount(weave.in()), weave.out(),
                PanelReadings.period(machine, PowerLoom.BASE_TICKS), jobs, 0, 0, "");
        if (!execute) return new QueuedProcessor.Pass(Status.READY, units, bill);
        spent = true;
        ItemStack consumed = input.copy();
        stock.use(units * weave.in());
        for (int i = 0; i < units; i++) stock.lay(weave.out().copy());
        ProcessWork.commit(machine, PanelReadings.period(machine, PowerLoom.BASE_TICKS),
                new ProcessWork.Batch().add(consumed, units * weave.in()),
                new ProcessWork.Batch().add(weave.out(), units * weave.out().getCount()));
        MachineRecord.add(machine, units);
        PowerLoom.save(machine, stock);
        machine.level().playSound(null, machine.controllerPos(), SoundEvents.UI_LOOM_SELECT_PATTERN,
                SoundSource.BLOCKS, 0.8f, 0.8f);
        return new QueuedProcessor.Pass(Status.READY, units, bill);
    }
}
