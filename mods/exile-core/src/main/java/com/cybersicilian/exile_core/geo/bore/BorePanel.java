package com.cybersicilian.exile_core.geo.bore;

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
 * The Deep Bore's panel and plate (#2347): on the plate, the beam charge, the spoil barrel and the next cut. Flow: the
 * lens in (shown, set and taken at the lens itself), the barrel's fullest stack out (a click empties the barrel to the
 * player). Settings are the shared Run/Hold and redstone rule. Server side.
 */
final class BorePanel {
    static final String KEY = "exile_core.deep_bore.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private BorePanel() {}

    /** Slots in use, slots in all and the fullest stack (0, 0 and empty without a barrel). */
    private record Spoil(int used, int slots, ItemStack most) {
        float share() { return slots <= 0 ? 0f : used / (float) slots; }
    }

    private static Spoil spoil(FormedMachine m) {
        IItemHandler h = DeepBore.items(m, m.level());
        if (h == null) return new Spoil(0, 0, ItemStack.EMPTY);
        int used = 0;
        ItemStack most = ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            used++;
            if (s.getCount() > most.getCount()) most = s;
        }
        return new Spoil(used, h.getSlots(), most.copy());
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(DeepBore.PERIOD));
        long left = m.data().getLong(DeepBore.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    private static float chargeShare(FormedMachine m) { return Math.min(1f, DeepBore.charge(m) / (float) DeepBore.CHARGE_FE); }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Spoil s = spoil(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, chargeShare(m), Long.toString(DeepBore.charge(m)), "exile_core.machine.unit.fe", KEY + "gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, s.share(), s.used() + "/" + s.slots(), "", KEY + "gauge.spoil"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (DeepBore.charge(m) < DeepBore.CUT_FE)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_beam")).pointing(at(m, DeepBore.PORT), ItemStack.EMPTY);
        IItemHandler h = DeepBore.items(m, m.level());
        if (h == null || spoil(m).used() >= spoil(m).slots())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("spoil_full")).pointing(at(m, DeepBore.SPOIL), ItemStack.EMPTY);
        if (DeepBore.calibration(m).isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("no_lens")).pointing(at(m, DeepBore.LENS), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("boring"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        Spoil s = spoil(m);
        ItemStack lens = DeepBore.calibration(m);
        MachinePanel.Buffer in = new MachinePanel.Buffer(lens, chargeShare(m), Cue.Gauge.FUEL.tint, false,
                lens.isEmpty() ? Component.translatable(KEY + "flow.no_lens") : Component.translatable(KEY + "flow.lens", lens.getHoverName()));
        MachinePanel.Buffer out = new MachinePanel.Buffer(s.most(), s.share(), Cue.Gauge.FILL.tint, false,
                Component.translatable(KEY + "flow.spoil", s.used(), s.slots()));
        return new MachinePanel.Flow(List.of(in), progress(m), List.of(out))
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    /** Take: the spoil barrel empties to the player. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action) || !(m.level() instanceof ServerLevel level)) return false;
        IItemHandler h = DeepBore.items(m, level);
        if (h == null) return false;
        boolean took = false;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack out = h.extractItem(i, h.getStackInSlot(i).getCount(), false);
            MachinePanels.give(player, out);
            took |= !out.isEmpty();
        }
        return took;
    }

    private static BlockPos at(FormedMachine m, String part) {
        return DeepBore.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
