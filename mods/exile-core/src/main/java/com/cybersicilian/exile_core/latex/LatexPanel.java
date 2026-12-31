package com.cybersicilian.exile_core.latex;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The latex works' panel and plate (#2351): on the plate, the latex waiting in the intake, the batches on the racks,
 * how dry they are and the press's charge (#2618). Flow: latex in, sheets out (a click empties the output barrel to the player). Settings are the
 * shared Run/Hold and redstone rule. Server side.
 */
final class LatexPanel {
    static final String KEY = "exile_core.latex_works.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private LatexPanel() {}

    private static int latex(FormedMachine m, LatexWorks.Spec spec) {
        IItemHandler h = LatexWorks.items(m, m.level(), LatexWorks.INTAKE);
        return h == null ? 0 : LatexWorks.count(h, spec.latex());
    }

    private static int sheets(FormedMachine m, LatexWorks.Spec spec) {
        IItemHandler h = LatexWorks.items(m, m.level(), LatexWorks.OUTPUT);
        return h == null ? 0 : LatexWorks.count(h, spec.sheet());
    }

    /** How dry the hanging batches are, 0 to 1; 0 with none hanging. */
    static float dryness(FormedMachine m) {
        if (m.data().getInt(LatexWorks.HANGING) <= 0) return 0f;
        long start = m.data().getLong(LatexWorks.STARTED), end = m.data().getLong(LatexWorks.DRY_AT);
        if (end <= start) return 1f;
        return Math.max(0f, Math.min(1f, (m.level().getGameTime() - start) / (float) (end - start)));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        LatexWorks.Spec spec = LatexWorks.Spec.of(m.definition());
        int latex = latex(m, spec), hanging = m.data().getInt(LatexWorks.HANGING), racks = Math.max(1, LatexWorks.rackLimit(m));
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, spec.latex(), Math.min(1f, latex / ((float) spec.perSheet() * racks)),
                        Integer.toString(latex), "", KEY + "gauge.latex"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.OAK_FENCE, Math.min(1f, hanging / (float) racks), hanging + "/" + racks, "", KEY + "gauge.racks"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, dryness(m), Math.round(dryness(m) * 100) + "%", "", KEY + "gauge.dry"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.REDSTONE, LatexWorks.charge(m) / (float) LatexWorks.CAPACITY,
                        LatexWorks.charge(m) + "/" + LatexWorks.CAPACITY, KEY + "unit.fe", KEY + "gauge.charge"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (!(m.level() instanceof ServerLevel level)) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.empty());
        LatexWorks.Spec spec = LatexWorks.Spec.of(m.definition());
        if (m.data().getInt(LatexWorks.HANGING) > 0) {
            if (dryness(m) < 1f) return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("drying"));
            // The press tests one sheet of output space before it tries to spend energy.
            if (!LatexWorks.outletReady(m, level, spec))
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("output_full")).pointing(at(m, LatexWorks.OUTPUT), ItemStack.EMPTY);
            if (LatexWorks.charge(m) < LatexWorks.feFor(m, spec))
                return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("power")).pointing(at(m, LatexWorks.POWER), new ItemStack(Items.REDSTONE));
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("ready"));
        }
        if (latex(m, spec) < spec.perSheet())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_latex")).pointing(at(m, LatexWorks.INTAKE), new ItemStack(spec.latex()));
        if (LatexWorks.availableLatex(m, level, spec) < spec.perSheet())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("intake_locked")).pointing(at(m, LatexWorks.INTAKE), new ItemStack(spec.latex()));
        if (!LatexWorks.waterReady(m, level, spec))
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_water")).pointing(at(m, LatexWorks.WATER), new ItemStack(Items.WATER_BUCKET));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("setting"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        LatexWorks.Spec spec = LatexWorks.Spec.of(m.definition());
        int latex = latex(m, spec), sheets = sheets(m, spec);
        MachinePanel.Buffer in = new MachinePanel.Buffer(latex == 0 ? ItemStack.EMPTY : new ItemStack(spec.latex(), Math.min(64, latex)), latex > 0 ? 1f : 0f,
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.latex", latex));
        MachinePanel.Buffer out = new MachinePanel.Buffer(sheets == 0 ? ItemStack.EMPTY : new ItemStack(spec.sheet(), Math.min(64, sheets)), sheets > 0 ? 1f : 0f,
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.sheets", sheets));
        return new MachinePanel.Flow(List.of(in), dryness(m), List.of(out))
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    /** Take: the output barrel empties to the player. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action)) return false;
        IItemHandler h = LatexWorks.items(m, m.level(), LatexWorks.OUTPUT);
        if (h == null) return false;
        boolean took = false;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack out = h.extractItem(i, h.getStackInSlot(i).getCount(), false);
            MachinePanels.give(player, out);
            took |= !out.isEmpty();
        }
        return took;
    }

    private static BlockPos at(FormedMachine m, String part) { return LatexWorks.cell(m, part).orElse(m.controllerPos()); }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
