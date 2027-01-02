package com.cybersicilian.exile_core.soil.gantry;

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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The field gantry's panel and plate (#2353): on the plate, the drive, the bin and how far along the plot the gantry
 * stands. Flow: seed in, the bin's largest harvest stack out (a click takes the harvest, leaving the seed). Settings
 * are the shared Run/Hold and redstone rule. The bin is a real barrel, so hoppers and hands reach it too. Server side.
 */
final class GantryPanel {
    static final String KEY = "exile_core.field_gantry.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private GantryPanel() {}

    /** A seed the gantry sows: an item that places a crop, a stem or an aged crop ({@link GantryCrops#seed}). */
    static boolean seed(ItemStack s) {
        return s.getItem() instanceof BlockItem bi && GantryCrops.seed(bi.getBlock().defaultBlockState());
    }

    /** The bin's seed count, slots in use, slots in all and its largest harvest stack. */
    private record Bin(int seeds, int used, int slots, ItemStack harvest) {
        float share() { return slots <= 0 ? 0f : used / (float) slots; }
    }

    private static Bin bin(FormedMachine m) {
        IItemHandler h = FieldGantry.bin(m, m.level());
        if (h == null) return new Bin(0, 0, 0, ItemStack.EMPTY);
        int seeds = 0, used = 0;
        ItemStack harvest = ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            used++;
            if (seed(s)) seeds += s.getCount();
            else if (s.getCount() > harvest.getCount()) harvest = s;
        }
        return new Bin(seeds, used, h.getSlots(), harvest.copy());
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(FieldGantry.PERIOD));
        long left = m.data().getLong(FieldGantry.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float rpm = FieldGantry.speed(m);
        Bin b = bin(m);
        int rows = FieldGantry.rows(m).size(), row = rows == 0 ? 0 : Math.floorMod(m.data().getInt(FieldGantry.HEAD_ROW), rows) + 1;
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.WHEAT, FieldGantry.rowShare(m), row + "/" + rows, "", KEY + "gauge.row"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, b.share(), b.used() + "/" + b.slots(), "", KEY + "gauge.bin"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.STICK, Math.min(1f, Math.abs(rpm) / 256f), Integer.toString(Math.round(Math.abs(rpm))),
                        KEY + "unit.rpm", KEY + "gauge.drive"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (Math.abs(FieldGantry.speed(m)) < FieldGantry.MIN_RPM)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_drive")).pointing(at(m, FieldGantry.DRIVE), ItemStack.EMPTY);
        IItemHandler h = FieldGantry.bin(m, m.level());
        if (h == null) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_bin")).pointing(at(m, FieldGantry.BIN), new ItemStack(Items.BARREL));
        if (GantryLoad.pending(m) || !FieldGantry.hasRoom(h)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("bin_full")).pointing(at(m, FieldGantry.BIN), ItemStack.EMPTY);
        if (bin(m).seeds() == 0)
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("reaping_only")).pointing(at(m, FieldGantry.BIN), new ItemStack(Items.WHEAT_SEEDS));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("working"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        Bin b = bin(m);
        MachinePanel.Buffer in = new MachinePanel.Buffer(new ItemStack(Items.WHEAT_SEEDS, Math.max(1, Math.min(99, b.seeds()))), Math.min(1f, b.seeds() / 64f),
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.seeds", b.seeds()));
        MachinePanel.Buffer out = new MachinePanel.Buffer(b.harvest(), b.share(), Cue.Gauge.FILL.tint, false,
                Component.translatable(KEY + "flow.bin", b.used(), b.slots()));
        return new MachinePanel.Flow(List.of(in), progress(m), List.of(out))
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    /** Take: the harvest comes out to the player; the seed stays for sowing. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action) || !(m.level() instanceof ServerLevel level)) return false;
        IItemHandler h = FieldGantry.bin(m, level);
        if (h == null) return false;
        boolean took = false;
        for (int i = 0; i < h.getSlots(); i++) {
            if (h.getStackInSlot(i).isEmpty() || seed(h.getStackInSlot(i))) continue;
            ItemStack out = h.extractItem(i, h.getStackInSlot(i).getCount(), false);
            MachinePanels.give(player, out);
            took |= !out.isEmpty();
        }
        return took;
    }

    private static BlockPos at(FormedMachine m, String part) {
        return FieldGantry.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
