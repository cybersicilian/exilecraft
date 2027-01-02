package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * The evaporation tower's panel and plate (#2341): on the plate, the brine held, the hearth's heat and the outlet. Flow
 * is the brine in (a right-click pours the main hand's bucket) and the outlet's crystals out (a click takes a stack);
 * the shared Run/Hold and redstone rule are its settings. The State band names what stops it: no brine, a cold hearth,
 * a full outlet. Server side.
 */
final class TowerPanel {
    static final String KEY = "exile_core.evaporation_tower.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** The most rungs a hearth gives (starfire), for the heat dial. */
    private static final int MAX_RUNGS = 4;

    private TowerPanel() {}

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(EvaporationTower.PERIOD));
        long left = m.data().getLong(EvaporationTower.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int brine = EvaporationTower.brine(m), cap = EvaporationTower.tankCap(m), rungs = EvaporationTower.rungs(m);
        FormedStock s = EvaporationTower.stock(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.WATER, Brine.BUCKET.get(), brine / (float) Math.max(1, cap),
                        Integer.toString(brine), KEY + "unit.mb", KEY + "gauge.brine"),
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.BLAZE_POWDER, rungs / (float) MAX_RUNGS,
                        Integer.toString(EvaporationTower.rate(m)), KEY + "unit.mb_cycle", KEY + "gauge.heat"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.SUGAR, s.table().size() / (float) s.slots(),
                        Integer.toString(s.made()), "", KEY + "gauge.outlet"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (EvaporationTower.brine(m) <= 0) return pointing(MachinePanel.Kind.STARVED, "brine", m, EvaporationTower.INLET, new ItemStack(Brine.BUCKET.get()));
        if (EvaporationTower.rungs(m) <= 0) return pointing(MachinePanel.Kind.STARVED, "cold", m, EvaporationTower.HEARTH, new ItemStack(Items.BLAZE_POWDER));
        FormedStock s = EvaporationTower.stock(m);
        int mb = Math.min(EvaporationTower.rate(m), EvaporationTower.brine(m));
        Evaporation.Boil next = Evaporation.boil(m.data().getInt(EvaporationTower.BOILED), mb);
        if (!EvaporationTower.canStore(next, EvaporationTower.crystals(next), s)) return pointing(MachinePanel.Kind.BLOCKED, "full", m, EvaporationTower.OUTLET, ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.boiling", EvaporationTower.rate(m), EvaporationTower.stages(m)));
    }

    private static MachinePanel.State pointing(MachinePanel.Kind kind, String why, FormedMachine m, String part, ItemStack wanted) {
        MachinePanel.State s = MachinePanel.State.of(kind, Component.translatable(KEY + "why." + why));
        return EvaporationTower.cell(m, part).map(p -> s.pointing(p, wanted)).orElse(s);
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        int brine = EvaporationTower.brine(m), cap = EvaporationTower.tankCap(m);
        List<MachinePanel.Buffer> in = List.of(new MachinePanel.Buffer(new ItemStack(Brine.BUCKET.get()), brine / (float) Math.max(1, cap),
                Cue.Gauge.WATER.tint, false, Component.translatable(KEY + "flow.brine", brine, cap)));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack i : EvaporationTower.stock(m).table())
            out.add(new MachinePanel.Buffer(i.copy(), i.getCount() / (float) i.getMaxStackSize(), Cue.Gauge.PROGRESS.tint, false,
                    Component.translatable(KEY + "flow.outlet", i.getCount(), i.getHoverName())));
        return new MachinePanel.Flow(in, progress(m), out)
                .controls(MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    /** Take a stack from the outlet, or pour the main hand's brine in. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        switch (action) {
            case MachinePanels.PUT -> {
                return FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, EvaporationTower.tank(m));
            }
            case MachinePanels.TAKE -> {
                if (!MachinePanels.OUT.equals(arg)) return false;
                FormedStock s = EvaporationTower.stock(m);
                List<ItemStack> lifted = s.lift(value);
                if (lifted.isEmpty()) return false;
                lifted.forEach(i -> MachinePanels.give(player, i));
                EvaporationTower.save(m, s);
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}
