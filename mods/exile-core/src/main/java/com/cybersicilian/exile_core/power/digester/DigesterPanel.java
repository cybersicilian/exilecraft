package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The biogas digester's panel and plate (#2356): on the plate, the load in the tank, the gas in the dome and the next
 * digestion. Flow: the load in (a right-click feeds the main hand straight in), the gas and the sludge out. Settings are
 * the shared Run/Hold and redstone rule. The hatch, dome and outlet are real blocks, so their own contents are taken
 * there, by hand or by pipe. Server side.
 */
final class DigesterPanel {
    static final String KEY = "exile_core.biogas_digester.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private DigesterPanel() {}

    /** Gas in the dome and its room, in mB (0 and 0 without a dome). */
    private record Dome(int amount, int capacity) {
        float share() { return capacity <= 0 ? 0f : amount / (float) capacity; }
    }

    private static Dome dome(FormedMachine m) {
        IFluidHandler h = BiogasDigester.dome(m, m.level());
        if (h == null || h.getTanks() == 0) return new Dome(0, 0);
        return new Dome(h.getFluidInTank(0).getAmount(), h.getTankCapacity(0));
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(BiogasDigester.PERIOD));
        long left = m.data().getLong(BiogasDigester.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    private static Item rot() { return ExileFood.ROT.get(); }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float load = BiogasDigester.load(m);
        int cap = BiogasDigester.loadCap(m);
        Dome d = dome(m);
        DigesterFeed.Spec spec = DigesterFeed.Spec.of(BiogasDigester.ID);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, rot(), load / Math.max(1f, cap), Math.round(load) + "/" + cap, "", KEY + "gauge.load"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, spec.bucket().getItem(), d.share(), Integer.toString(d.amount()), KEY + "unit.mb",
                        KEY + "gauge.gas"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        DigesterFeed.Spec spec = DigesterFeed.Spec.of(BiogasDigester.ID);
        if (spec.gas(1).isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_gas"));
        if (BiogasDigester.load(m) < 1)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_feed")).pointing(at(m, BiogasDigester.HATCH), new ItemStack(rot()));
        Dome d = dome(m);
        if (d.capacity() == 0 || d.amount() + spec.gasPerUnit() > d.capacity())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("dome_full")).pointing(at(m, BiogasDigester.DOME), ItemStack.EMPTY);
        if (m.data().getFloat(BiogasDigester.SLUDGE) >= 2 * spec.unitsPerSludge())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("outlet_full")).pointing(at(m, BiogasDigester.OUTLET), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("digesting"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        float load = BiogasDigester.load(m);
        int cap = BiogasDigester.loadCap(m);
        Dome d = dome(m);
        DigesterFeed.Spec spec = DigesterFeed.Spec.of(BiogasDigester.ID);
        float sludge = m.data().getFloat(BiogasDigester.SLUDGE);
        MachinePanel.Buffer in = new MachinePanel.Buffer(new ItemStack(rot(), Math.max(1, Math.min(99, Math.round(load)))), load / Math.max(1f, cap),
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.load", Math.round(load), cap));
        MachinePanel.Buffer gas = new MachinePanel.Buffer(spec.bucket(), d.share(), Cue.Gauge.FUEL.tint, false,
                Component.translatable(KEY + "flow.gas", d.amount(), d.capacity()));
        MachinePanel.Buffer out = new MachinePanel.Buffer(new ItemStack(spec.sludge()), Math.min(1f, sludge / spec.unitsPerSludge()), Cue.Gauge.WEAR.tint,
                false, Component.translatable(KEY + "flow.sludge"));
        return new MachinePanel.Flow(List.of(in), progress(m), List.of(gas, out))
                .controls(MachinePanel.Buffer.PUT, 0);
    }

    /** A right-click in Flow feeds the main-hand stack straight into the tank. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.PUT.equals(action) || !(m.level() instanceof ServerLevel)) return false;
        return BiogasDigester.feed(m, player.getMainHandItem()) > 0;
    }

    private static BlockPos at(FormedMachine m, String part) {
        return BiogasDigester.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
