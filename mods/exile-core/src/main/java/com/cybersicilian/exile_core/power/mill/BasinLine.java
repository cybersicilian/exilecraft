package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor.Pass;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** One shared bowl, one active grind. The other stones increase bite, not recipe count.
 * Only execution can roll a recipe, spend a turn, shrink a stack or publish output. */
final class BasinLine implements QueuedProcessor.Line {
    private final FormedMachine machine;
    private final FormedStock stock;
    @Nullable private final BasinRecipes.Plan plan;
    private boolean spent;

    BasinLine(FormedMachine m) {
        machine=m;
        stock=MillstoneBasin.stock(m);
        plan=BasinRecipes.get(m.level(),stock.kind());
    }

    @Override public String unit() { return "grist"; }
    @Override public Component name(int index) { return Component.translatable(MillstoneBasin.TEXT+"grind"); }
    @Override public List<ItemStack> inputs() {
        return stock.count()>0 ? List.of(stock.kind().copy()) : List.of();
    }
    @Override public boolean accepts(ItemStack stack) { return BasinRecipes.get(machine.level(),stack)!=null; }

    MachinePanel.Recipe bill() {
        if (plan==null) return MachinePanel.Recipe.NONE;
        return PanelReadings.batch(stock.kind(),plan.primary(),plan.ticks(BasinDrive.speed(machine,true)),
                MillstoneBasin.bite(machine),0,0,"");
    }

    boolean turn() {
        return plan!=null && BasinDrive.advance(machine,plan,stock.kind());
    }

    @Override public Pass pass(int index, ItemStack filter, int budget, int target, boolean execute) {
        if (spent || index!=0 || budget<=0) return Pass.stop(Status.WAITING);
        if (!(machine.level() instanceof ServerLevel level) || !MachineSettings.running(machine)) return Pass.stop(Status.PAUSED);
        if (stock.count()==0 || !filter.isEmpty() && !ItemStack.isSameItemSameComponents(filter,stock.kind()))
            return Pass.stop(Status.INPUT);
        if (plan==null) return Pass.stop(Status.RECIPE);
        int max=Math.min(Math.min(stock.count(),budget),MillstoneBasin.bite(machine));
        if (target>0) {
            if (plan.primary().isEmpty()) return Pass.stop(Status.RECIPE);
            int deficit=target-stock.onTable(plan.primary());
            if (deficit<=0) return Pass.stop(Status.STOCKED);
            max=Math.min(max,Math.ceilDiv(deficit,plan.primary().getCount()));
        }
        var reserved=new ArrayList<ItemStack>();
        int units=0;
        for (;units<max;units++) {
            reserved.addAll(plan.ceiling());
            if (!stock.fits(reserved)) break;
        }
        if (units==0) return Pass.stop(Status.FULL);
        var bill=bill();
        if (!execute) return new Pass(Status.READY,units,bill);
        if (!BasinDrive.charged(machine,plan,stock.kind())) return Pass.stop(Status.POWER);

        // No calls to a foreign handler between quote and debit. The roll and table are local.
        var consumed=stock.kind().copy();
        var produced=new ProcessWork.Batch();
        var products=new ArrayList<ItemStack>();
        for (int i=0;i<units;i++) for (var result:plan.roll().apply(level.random)) {
            if (result.isEmpty()) continue;
            products.add(result.copy());
            produced.add(result);
        }
        spent=true;
        BasinDrive.debit(machine);
        stock.use(units);
        // A provider extending the advertised drops must never turn a paid batch into a free retry.
        var excess=new ArrayList<ItemStack>();
        for (var stack:products) {
            int left=stock.lay(stack);
            if (left>0) excess.add(stack.copyWithCount(left));
        }
        MillstoneBasin.save(machine,stock);
        var at=machine.controllerPos();
        for (var stack:excess) net.minecraft.world.Containers.dropItemStack(level,at.getX()+.5,at.getY()+1,at.getZ()+.5,stack);
        ProcessWork.commit(machine,Math.max(1,plan.ticks(BasinDrive.speed(machine,true))),
                new ProcessWork.Batch().add(consumed,units),produced);
        MachineRecord.add(machine,units);
        BasinRecipes.record(level,BasinDrive.shaft(machine),products);
        machine.changed();
        return new Pass(Status.READY,units,bill);
    }
}
