package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.minecraft.world.item.Item;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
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

    private record Well(FluidStack display, int mb, int limit) {
        float share() { return Math.clamp(mb / (float) Math.max(1, limit), 0f, 1f); }
        Item icon() { return display.isEmpty() || display.getFluid().getBucket() == null || display.getFluid().getBucket() == Items.AIR
                ? Items.BUCKET : display.getFluid().getBucket(); }
    }

    private static Well well(FormedMachine m) {
        var r = BoreWork.receiver(m);
        var lens = BoreSpec.of(m.definition()).lens(DeepBore.calibration(m)).orElse(null);
        if (lens != null && !lens.fluidLens()) lens = null;
        if (r == null || r.tank().getTanks() == 0)
            return lens == null ? null : new Well(new FluidStack(lens.fluid(), 1), 0, 0);
        var liquid = r.tank().getFluidInTank(0);
        if (lens == null && !r.pending() && liquid.isEmpty()) return null;
        var shown = liquid.isEmpty() ? r.held() : liquid;
        if (shown.isEmpty() && lens != null) shown = new FluidStack(lens.fluid(), 1);
        return new Well(shown, liquid.getAmount(), r.tank().getTankCapacity(0));
    }

    static boolean room(IItemHandler bin, BoreSpec spec, BoreSpec.Lens lens) {
        if (bin == null) return false;
        boolean ore = lens != null && lens.spoil() != Items.AIR;
        if (ore && spec.oreShare() > 0 &&
                ItemHandlerHelper.insertItemStacked(bin, new ItemStack(lens.spoil()), true).isEmpty()) return true;
        if (!ore || spec.oreShare() < 1)
            for (var item : spec.rubble())
                if (ItemHandlerHelper.insertItemStacked(bin, new ItemStack(item), true).isEmpty()) return true;
        return false;
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(DeepBore.PERIOD));
        long left = m.data().getLong(DeepBore.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    private static float chargeShare(FormedMachine m) { return Math.min(1f, DeepBore.charge(m) / (float) DeepBore.CHARGE_FE); }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Spoil s = spoil(m);
        Well w = well(m);
        var display = w != null && (BoreWork.pending(m)
                || BoreSpec.of(m.definition()).lens(DeepBore.calibration(m)).filter(BoreSpec.Lens::fluidLens).isPresent())
                ? new MachinePanel.Gauge(Cue.Gauge.FILL, w.icon(), w.share(), w.mb() + "/" + w.limit(),
                        "exile_core.machine.unit.mb", KEY + "gauge.well")
                : new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, s.share(), s.used() + "/" + s.slots(), "", KEY + "gauge.spoil");
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, chargeShare(m), Long.toString(DeepBore.charge(m)), "exile_core.machine.unit.fe", KEY + "gauge.charge"),
                display,
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (BoreWork.pending(m))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("well_wait")).pointing(at(m, DeepBore.WELL), ItemStack.EMPTY);
        if (DeepBore.charge(m) < DeepBore.CUT_FE)
            return PanelReadings.powerShortage(m,
                    MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_beam"))
                            .pointing(at(m, DeepBore.PORT), ItemStack.EMPTY));
        var spec = BoreSpec.of(m.definition());
        var lens = spec.lens(DeepBore.calibration(m)).orElse(null);
        if (lens != null && lens.fluidLens()) {
            var r = BoreWork.receiver(m);
            if (r == null || MeteredOutlet.quote(r.tank(), new FluidStack(lens.fluid(), lens.mb()), 1, lens.mb(), 0) <= 0)
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("well_full")).pointing(at(m, DeepBore.WELL), ItemStack.EMPTY);
        } else if (!room(DeepBore.items(m, m.level()), spec, lens))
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
        var w = well(m);
        var barrel = out.with(MachinePanel.Buffer.TAKE);
        if (w == null) return new MachinePanel.Flow(List.of(in), progress(m), List.of(barrel));
        var well = new MachinePanel.Buffer(new ItemStack(w.icon()), w.share(), Cue.Gauge.FILL.tint, false,
                Component.translatable(KEY + "flow.well", w.mb(), w.limit()), 0, w.mb() + " mB");
        return new MachinePanel.Flow(List.of(in), progress(m), List.of(barrel, well));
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
