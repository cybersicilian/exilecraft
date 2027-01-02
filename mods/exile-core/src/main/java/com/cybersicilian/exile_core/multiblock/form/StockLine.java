package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor.Pass;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** One shared inventory snapshot per deadline. Commit each successful lane before quoting the next. */
public record StockLine(FormedMachine machine, FormedStock stock, String unit, @Nullable MachineSettings.Def selector,
                        int width, int period, String charge, @Nullable String gas, Predicate<ItemStack> acceptsInput,
                        Quote quote, IntConsumer finishPasses, ProcessWork.Operation work) implements QueuedProcessor.Line {
    public StockLine(FormedMachine machine, FormedStock stock, String unit, @Nullable MachineSettings.Def selector,
                     int width, int period, String charge, @Nullable String gas, Predicate<ItemStack> acceptsInput,
                     Quote quote, IntConsumer finishPasses) {
        this(machine, stock, unit, selector, width, period, charge, gas, acceptsInput, quote, finishPasses,
                new ProcessWork.Operation());
    }

    public record Cost(int inputs, List<ItemStack> products, int fe, int fluid) {}
    public interface Quote {
        @Nullable Cost make(ItemStack input, int plan, int units);
    }

    @Override public int plans() { return selector == null ? 1 : selector.options(); }
    @Override public int selected() { return selector == null ? 0 : MachineSettings.get(machine, selector); }
    @Override public Component name(int plan) {
        return Component.translatable(selector == null ? "exile_core.machine.production.sinter" : selector.key() + "." + plan);
    }
    @Override public boolean accepts(ItemStack s) { return acceptsInput.test(s); }
    @Override public List<ItemStack> inputs() {
        var inputs = new ArrayList<ItemStack>();
        for (int i = 0; i < stock.kinds(); i++) inputs.add(stock.kind(i));
        return inputs;
    }
    @Override public void finish(int units) {
        if (units <= 0) return;
        ProcessWork.commit(machine, period, work.input(), work.output());
        finishPasses.accept(units);
    }

    @Override public Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
        return pass(plan,filter,budget,target,execute,null);
    }

    /** A bolted-on head owns one additional feed and its transmission. Its quote
     * checks the full output and charge before the first mutation. */
    Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute,
              com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row<FrameTool> head) {
        // The last input may already have been used to meet a pinned target.
        if (target > 0 && !filter.isEmpty() && accepts(filter)) {
            var sample = quote.make(filter, plan, 1);
            if (sample != null && !sample.products.isEmpty() && stock.onTable(sample.products.getFirst()) >= target)
                return Pass.stop(Status.STOCKED);
        }
        var reason = Status.INPUT;
        for (int i = 0; i < stock.kinds(); i++) {
            var input = stock.kind(i);
            if (!filter.isEmpty() && !ItemStack.isSameItemSameComponents(input, filter)) continue;
            if (!accepts(input)) { reason = Status.RECIPE; continue; }
            // Try the widest affordable pass. For stock targets, take the smallest pass reaching the mark.
            int limit = Math.min(Math.min(head==null?width:1, budget), stock.count(i));
            Cost best = null;
            int used = 0;
            for (int n = 1; n <= limit; n++) {
                var cost = quote.make(input, plan, n);
                if (cost == null || cost.products.isEmpty()) { reason = Status.RECIPE; continue; }
                if (head!=null) cost=new Cost(cost.inputs,cost.products,head.tool().value().cost(cost.fe),cost.fluid);
                if (cost.inputs > stock.count(i)) { reason = Status.INPUT; break; }
                var primary = cost.products.getFirst();
                int shortfall = target - stock.onTable(primary);
                if (target > 0 && shortfall <= 0) { reason = Status.STOCKED; break; }
                if (cost.fe > FormedEnergyFaces.Charge.stored(machine, charge)) { reason = Status.POWER; break; }
                if (cost.fluid > 0 && (gas == null || FormedFluidFaces.Tank.held(machine, gas).getAmount() < cost.fluid)) {
                    reason = Status.FLUID;
                    break;
                }
                if (!stock.fits(cost.products)) { reason = Status.FULL; break; }
                best = cost;
                used = n;
                if (target > 0 && primary.getCount() >= shortfall) break;
            }
            if (best == null) continue;
            if (!execute) {
                var material = input.copyWithCount(best.inputs);
                var bill = best.fluid == 0
                        ? PanelReadings.machining(material, best.products, period, 1, best.fe)
                        : PanelReadings.batch(material, best.products.getFirst(), period, 1, best.fe, best.fluid, "acid".equals(gas) ? "acid" : "argon");
                return new Pass(Status.READY, used, bill);
            }
            if (best.fe > 0 && !FormedEnergyFaces.Charge.spend(machine, charge, best.fe)) return Pass.stop(Status.POWER);
            var drained = FluidStack.EMPTY;
            if (best.fluid > 0) {
                drained = FormedFluidFaces.Tank.use(machine, gas, best.fluid);
                work.input().fluid(drained, drained.getAmount());
            }
            work.input().add(input, best.inputs);
            work.output().addAll(best.products);
            var debit = PaidLanes.Debit.paid(input, best, drained);
            stock.use(i, best.inputs);
            for (var product : best.products) stock.lay(product.copy());
            if (head!=null && machine.level() instanceof net.minecraft.server.level.ServerLevel level)
                RackGrid.paid(level,head,SawStations.stone(machine)?machine.data().getDouble("saw_stroke_j")
                        :(double)best.fe*com.cybersicilian.exile.rules.units.EnergyUnits.JOULES_PER_FE);
            return Pass.paid(used, debit);
        }
        return Pass.stop(reason);
    }
}
