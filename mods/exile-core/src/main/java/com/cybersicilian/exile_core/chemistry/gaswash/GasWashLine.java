package com.cybersicilian.exile_core.chemistry.gaswash;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** One deadline's stock snapshot; the plant's supply remains the only debit owner. */
final class GasWashLine implements QueuedProcessor.Line {
    private final FormedMachine machine;
    private final FormedStock stock;
    private final ProcessWork.Operation work = new ProcessWork.Operation();
    private int remainingWidth;
    private final int period;
    private int made;

    GasWashLine(FormedMachine machine) {
        this.machine = machine;
        stock = GasWashPlant.stock(machine);
        remainingWidth = (int) Math.min(Integer.MAX_VALUE, (long) Math.max(1, PanelReadings.stats(machine).jobs()) * GasWashPlant.BATCH);
        period = PanelReadings.period(machine, GasWashPlant.BASE_TICKS);
    }

    @Override public String unit() { return "ores"; }
    @Override public Component name(int plan) { return Component.translatable("exile_core.gas_wash.production.wash"); }
    @Override public boolean accepts(ItemStack stack) { return !GasWashPlant.metal(machine.level(), stack).isEmpty(); }
    @Override public List<ItemStack> inputs() {
        var result = new ArrayList<ItemStack>();
        for (int i = 0; i < stock.kinds(); i++) result.add(stock.kind(i).copy());
        return result;
    }

    @Override public QueuedProcessor.Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
        var supply = GasWashPlant.supply(machine);
        var gas = GasWashPlant.available(supply, GasWashPlant.acidGrade(machine));
        int per = GasWashPlant.yieldFor(gas, GasWashPlant.acidGrade(machine));
        if (target > 0 && !filter.isEmpty() && accepts(filter)
                && stock.onTable(GasWashPlant.metal(machine.level(), filter)) >= target)
            return QueuedProcessor.Pass.stop(Status.STOCKED);
        var reason = Status.INPUT;
        for (int i = 0; i < stock.kinds(); i++) {
            var ore = stock.kind(i).copy();
            if (!filter.isEmpty() && !ItemStack.isSameItemSameComponents(ore, filter)) continue;
            var metal = GasWashPlant.metal(machine.level(), ore);
            if (metal.isEmpty()) { reason = Status.RECIPE; continue; }
            int shortfall = target - stock.onTable(metal);
            if (target > 0 && shortfall <= 0) { reason = Status.STOCKED; continue; }
            if (per == 0) { reason = Status.FLUID; continue; }
            int limit = Math.min(Math.min(remainingWidth, budget), stock.count(i));
            int count = 0;
            for (int n = 1; n <= limit; n++) {
                if ((long) n * GasWashPlant.gasPerOre() > gas.getAmount()) { reason = Status.FLUID; break; }
                if ((long) n * GasWashPlant.fePerOre() > supply.fe()) { reason = Status.POWER; break; }
                if ((long) n * per > Integer.MAX_VALUE) break;
                if (!stock.fits(List.of(metal.copyWithCount(n * per)))) { reason = Status.FULL; break; }
                count = n;
                if (target > 0 && (long) n * per >= shortfall) break;
            }
            if (count == 0) continue;
            int fluid = count * GasWashPlant.gasPerOre(), fe = count * GasWashPlant.fePerOre();
            var output = metal.copyWithCount(count * per);
            if (!execute) {
                var bill = PanelReadings.batch(ore.copyWithCount(count), output, period, 1, fe, fluid,
                        gas.getFluid().defaultFluidState().is(GasWashPlant.ACID) ? "acid" : "oxygen");
                return new QueuedProcessor.Pass(Status.READY, count, bill);
            }
            if (!supply.spend(gas, fluid, fe)) return QueuedProcessor.Pass.stop(Status.FLUID);
            remainingWidth -= count;
            stock.use(i, count);
            stock.lay(output.copy());
            work.input().add(ore, count).fluid(gas, fluid);
            work.output().add(metal, count * per);
            made = (int) Math.min(Integer.MAX_VALUE, (long) made + (long) count * per);
            return QueuedProcessor.Pass.ready(count);
        }
        return QueuedProcessor.Pass.stop(reason);
    }

    @Override public void finish(int units) {
        if (units <= 0) return;
        ProcessWork.commit(machine, period, work.input(), work.output());
        MachineRecord.add(machine, made);
        GasWashPlant.save(machine, stock);
        machine.level().playSound(null, machine.controllerPos(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
                SoundSource.BLOCKS, 0.8f, 1f);
    }
}
