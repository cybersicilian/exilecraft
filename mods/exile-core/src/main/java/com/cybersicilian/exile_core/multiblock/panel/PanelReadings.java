package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Quantity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Quantities and actionable stops shared by the plate, panel and Works table. */
public final class PanelReadings {
    private static final String KEY = "exile_core.machine.reading.";
    private PanelReadings() {}

    public static BlockPos at(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
    }

    public static MachinePanel.Gauge gauge(Cue.Gauge dial, Item icon, long amount, long capacity, String unit, String key) {
        float share = Math.clamp(amount / (float) Math.max(1, capacity), 0f, 1f);
        String figure = Long.toString(amount);
        if (capacity > 0 && (unit.equals("fe") || unit.equals("mb"))) figure += "/" + capacity;
        return new MachinePanel.Gauge(dial, icon, share, figure,
                unit.isEmpty() ? "" : "exile_core.machine.unit." + unit, KEY + key);
    }

    public static MachinePanel.Gauge count(Item icon, int amount, int capacity, String key) {
        return new MachinePanel.Gauge(Cue.Gauge.FILL, icon, Math.clamp(amount / (float) Math.max(1, capacity), 0f, 1f),
                amount + "/" + capacity, "", KEY + key);
    }

    public static List<MachinePanel.Gauge> supplies(IFluidHandler tank, IEnergyStorage power, String fluid) {
        return List.of(gauge(Cue.Gauge.FILL, Items.BUCKET, tank.getFluidInTank(0).getAmount(), tank.getTankCapacity(0), "mb", fluid),
                gauge(Cue.Gauge.FUEL, Items.REDSTONE, power.getEnergyStored(), power.getMaxEnergyStored(), "fe", "power"));
    }

    public static MachinePanel.State state(MachinePanel.Kind kind, String key, Object... args) {
        return MachinePanel.State.of(kind, Component.translatable(KEY + key, args));
    }

    public static MachinePanel.State need(FormedMachine m, String part, Item icon, String key, Object... args) {
        return state(MachinePanel.Kind.STARVED, key, args).pointing(at(m, part), new ItemStack(icon));
    }

    /** Call only at a confirmed shortage. Stored power still works if its supplier goes away. */
    public static MachinePanel.State powerShortage(FormedMachine m, MachinePanel.State shortage) {
        return powerShortage(shortage, FormedBeams.receiverUnavailable(m.definition()));
    }

    static MachinePanel.State powerShortage(MachinePanel.State shortage, boolean unavailable) {
        if (!unavailable || shortage.kind() != MachinePanel.Kind.STARVED) return shortage;
        // Keep the same comparator state and physical target. Suppress the unusable item prompt.
        return new MachinePanel.State(shortage.kind(), Component.translatable(KEY + "laser_unavailable"),
                shortage.at(), ItemStack.EMPTY);
    }

    public static MachinePanel.State full(FormedMachine m, String part) {
        return state(MachinePanel.Kind.BLOCKED, "full").pointing(at(m, part), ItemStack.EMPTY);
    }

    public static MachinePanel.State making(ItemStack stack) {
        return state(MachinePanel.Kind.WORKING, "making", stack.getCount(), stack.getHoverName());
    }

    /** Persist the interval that was actually scheduled. Speed changes apply to the next cycle. */
    public static void schedule(FormedMachine m, String next, long now, int ticks) {
        BatchClock.schedule(m.data(), next, now, ticks);
    }

    public static float progress(FormedMachine m, String next, int fallback) {
        return BatchClock.progress(m.data(), next, m.level().getGameTime(), fallback);
    }

    public static int period(FormedMachine m, int fallback) {
        return BatchClock.period(m.data(), fallback);
    }

    /** Keep the displayed recipe tied to the selected job, its actual unit costs and scheduled duration. */
    public static MachinePanel.Recipe batch(ItemStack input, ItemStack output, int ticks, int limit,
                                            int power, int fluid, String reagent) {
        if (input.isEmpty()) return MachinePanel.Recipe.NONE;
        var costs = new ArrayList<Quantity>();
        costs.add(Quantity.items(input));
        if (fluid > 0) costs.add(measure(Items.BUCKET, fluid, "mb", reagent));
        if (power > 0) costs.add(measure(Items.REDSTONE, power, "fe", "power"));
        return new MachinePanel.Recipe(output.isEmpty() ? List.of() : List.of(output), false, false,
                new MachinePanel.Batch(List.copyOf(costs), output.isEmpty() ? List.of() : List.of(Quantity.items(output)), ticks, limit));
    }

    /** A rack pass can split stock across several real products. Limit counts
     * independent jobs per cycle, never the number of stacks one job produces. */
    public static MachinePanel.Recipe machining(ItemStack input, List<ItemStack> products,
                                                  int ticks, int limit, int power) {
        if (input.isEmpty() || products.isEmpty()) return MachinePanel.Recipe.NONE;
        var costs = new ArrayList<Quantity>();
        costs.add(Quantity.items(input));
        if (power > 0) costs.add(measure(Items.REDSTONE, power, "fe", "power"));
        var queue = products.stream().filter(p -> !p.isEmpty()).map(ItemStack::copy).toList();
        if (queue.isEmpty()) return MachinePanel.Recipe.NONE;
        var made = queue.stream().map(Quantity::items).toList();
        return new MachinePanel.Recipe(queue, false, false,
                new MachinePanel.Batch(List.copyOf(costs), made, Math.max(0, ticks), Math.max(1, limit)));
    }

    public static Quantity measure(Item icon, int count, String unit, String key) {
        var figure = Component.literal(unit.equals("fe") ? PhysicalUnits.stored(count) : Integer.toString(count));
        if (!unit.isEmpty() && !unit.equals("fe"))
            figure.append(" ").append(Component.translatable("exile_core.machine.unit." + unit));
        return new Quantity(new ItemStack(icon), figure, Component.translatable(KEY + key),
                switch (unit) { case "mb" -> "tank"; case "fe" -> "charge"; default -> ""; },count);
    }

    /** The body already polls the footprint. Reading a preview must not rescan a large frame for each row. */
    public static UpgradeStats stats(FormedMachine m) {
        if (m instanceof FormedMasterBlockEntity master && master.body().upgrades() != null)
            return master.body().upgrades().stats();
        return MachinePanels.upgrades(m).stats();
    }

    /** The inlet itself checks candidates, including the currently fitted parts. Show
     * compatible choices on the requirement only while a different fluid can be admitted.
     * A tag is never used to determine the contents of a vessel or predict the yield. */
    public static MachinePanel.Recipe inlet(MachinePanel.Recipe recipe,IFluidHandler tank,List<TagKey<Fluid>> groups) {
        var batch=recipe.batch();
        if (batch==null || tank.getTanks()!=1 || !tank.getFluidInTank(0).isEmpty()
                || batch.costs().stream().noneMatch(q->q.channel().equals("tank"))) return recipe;
        var accepted=new java.util.LinkedHashSet<Fluid>();
        for (var key:groups) {
            var pool=BuiltInRegistries.FLUID.getTag(key);
            if (pool.isEmpty()) continue;
            for (var holder:pool.get()) {
                var fluid=holder.value();
                if (fluid.defaultFluidState().isSource() && tank.isFluidValid(0,new FluidStack(fluid,1)))
                    accepted.add(fluid);
                if (accepted.size()>=8) break;
            }
            if (accepted.size()>=8) break;
        }
        if (accepted.isEmpty()) return recipe;
        var list=Component.empty();
        int n=0;
        for (var fluid:accepted) {
            if (n++>0) list.append(", ");
            list.append(PanelResource.fluidName(new FluidStack(fluid,1)));
        }
        var note=Component.translatableWithFallback("exile_core.machine.dial.accepts","Accepts %s",list);
        var costs=new ArrayList<Quantity>(batch.costs());
        for (int i=0;i<costs.size();i++) {
            var cost=costs.get(i);
            if (!cost.channel().equals("tank")) continue;
            var name=cost.name().copy().append(" · ").append(note);
            costs.set(i,new Quantity(cost.icon(),cost.figure(),name,cost.channel(),cost.amount()));
        }
        return new MachinePanel.Recipe(recipe.queue(),recipe.locked(),recipe.selectable(),
                new MachinePanel.Batch(List.copyOf(costs),batch.products(),batch.ticks(),batch.limit()));
    }
}
