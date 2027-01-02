package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The reclaimer's panel and plate (#2349): on the plate, the solids in the drum, the water in the tank and the next
 * pressing, and the laser charge in pressings. Flow: solids and sludge in (a right-click puts the main hand in the inlet), water and the pressed product
 * out. Settings: Press (fertiliser or soil), then the shared Run/Hold and redstone rule. The inlet, tank and outlet are
 * real blocks, so pipes, hoppers and hands reach them too. Server side.
 */
final class ReclaimerPanel {
    static final String KEY = "exile_core.reclaimer.panel.";
    static final MachineSettings.Def PRESS_SETTING = new MachineSettings.Def("press", Items.COMPOSTER, KEY + "press", 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(PRESS_SETTING, MachineSettings.RUN, MachineSettings.REDSTONE);

    private ReclaimerPanel() {}

    /** Water in the tank and its room, in mB (0 and 0 without a tank). */
    private record Tank(int amount, int capacity) {
        float share() { return capacity <= 0 ? 0f : amount / (float) capacity; }
    }

    private static Tank tank(FormedMachine m) {
        IFluidHandler h = Reclaimer.water(m, m.level());
        if (h == null || h.getTanks() == 0) return new Tank(0, 0);
        return new Tank(h.getFluidInTank(0).getAmount(), h.getTankCapacity(0));
    }

    private static ReclaimerSpec.Product product(FormedMachine m) {
        return ReclaimerSpec.of(m.definition()).product(MachineSettings.get(m, PRESS_SETTING));
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(Reclaimer.PERIOD));
        long left = m.data().getLong(Reclaimer.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float solids = Reclaimer.solids(m);
        int cap = Reclaimer.loadCap(m);
        Tank t = tank(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.COMPOSTER, solids / Math.max(1f, cap), Math.round(solids) + "/" + cap, "", KEY + "gauge.solids"),
                new MachinePanel.Gauge(Cue.Gauge.WATER, Items.WATER_BUCKET, t.share(), Integer.toString(t.amount()), KEY + "unit.mb", KEY + "gauge.water"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, Reclaimer.charge(m) / (float) Reclaimer.CHARGE_FE,
                        Long.toString(Reclaimer.charge(m) / Reclaimer.PRESS_FE), "", KEY + "gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        ReclaimerSpec.Product p = product(m);
        if (!p.present()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_product"));
        IItemHandler outlet = Reclaimer.items(m, m.level(), Reclaimer.OUTLET);
        if (outlet == null || !ItemHandlerHelper.insertItemStacked(outlet, new ItemStack(p.item()), true).isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("outlet_full")).pointing(at(m, Reclaimer.OUTLET), ItemStack.EMPTY);
        if (Reclaimer.solids(m) < p.solids())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_solids")).pointing(at(m, Reclaimer.INLET), new ItemStack(Items.ROTTEN_FLESH));
        if (Reclaimer.sludge(m) < p.sludge())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_sludge")).pointing(at(m, Reclaimer.INLET), new ItemStack(Items.BONE_MEAL));
        if (Reclaimer.charge(m) < Reclaimer.PRESS_FE)
            return PanelReadings.powerShortage(m,
                    MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_beam"))
                            .pointing(at(m, Reclaimer.VALVE), laserGhost()));
        Tank t = tank(m);
        if (t.capacity() > 0 && t.amount() >= t.capacity())
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("water_full")).pointing(at(m, Reclaimer.WATER), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("reclaiming"));
    }

    /** Oritech's laser arm, the ghost a reclaimer with no charge asks for (#2606: Act 9 presses on the laser grid). */
    private static final ResourceLocation LASER_ARM = ResourceLocation.fromNamespaceAndPath("oritech", "laser_arm_block");

    /**
     * The laser the uncharged valve asks for, so a reclaimer formed before it drew laser power shows a missing mark at
     * rest and a look names what it lacks; empty without Oritech.
     */
    static ItemStack laserGhost() {
        return BuiltInRegistries.ITEM.getOptional(LASER_ARM).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        float solids = Reclaimer.solids(m);
        int cap = Reclaimer.loadCap(m), sludge = Reclaimer.sludge(m);
        ReclaimerSpec spec = ReclaimerSpec.of(m.definition());
        Tank t = tank(m);
        ReclaimerSpec.Product p = product(m);
        MachinePanel.Buffer in = new MachinePanel.Buffer(new ItemStack(Items.COMPOSTER, Math.max(1, Math.min(99, Math.round(solids)))),
                solids / Math.max(1f, cap), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.solids", Math.round(solids), cap));
        MachinePanel.Buffer sl = new MachinePanel.Buffer(new ItemStack(spec.sludge(), Math.max(1, Math.min(99, sludge))),
                Math.min(1f, sludge / (float) Math.max(1, cap)), Cue.Gauge.WEAR.tint, false, Component.translatable(KEY + "flow.sludge", sludge));
        MachinePanel.Buffer water = new MachinePanel.Buffer(new ItemStack(Items.WATER_BUCKET), t.share(), Cue.Gauge.WATER.tint, false,
                Component.translatable(KEY + "flow.water", t.amount(), t.capacity()));
        MachinePanel.Buffer out = new MachinePanel.Buffer(p.present() ? new ItemStack(p.item()) : ItemStack.EMPTY,
                Math.min(1f, solids / Math.max(1f, p.solids())), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.product", p.solids(), p.sludge()));
        return new MachinePanel.Flow(List.of(in.with(MachinePanel.Buffer.PUT), sl), progress(m), List.of(water, out));
    }

    /** A right-click in Flow puts the main-hand stack in the inlet. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.PUT.equals(action) || !(m.level() instanceof ServerLevel level)) return false;
        IItemHandler inlet = Reclaimer.items(m, level, Reclaimer.INLET);
        ItemStack hand = player.getMainHandItem();
        if (inlet == null || hand.isEmpty() || !Reclaimer.INSTANCE.acceptsFeed(m, hand)) return false;
        int before = hand.getCount();
        ItemStack left = ItemHandlerHelper.insertItemStacked(inlet, hand.copy(), false);
        boolean moved = left.getCount() < before;
        player.setItemInHand(InteractionHand.MAIN_HAND, left);
        if (moved) {
            MachineActivity.emit(m, "reclaim_in", 12, null, at(m, Reclaimer.INLET), hand,
                    before - left.getCount(), -1, 0);
            m.changed();
        }
        return moved;
    }

    private static BlockPos at(FormedMachine m, String part) {
        return Reclaimer.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
