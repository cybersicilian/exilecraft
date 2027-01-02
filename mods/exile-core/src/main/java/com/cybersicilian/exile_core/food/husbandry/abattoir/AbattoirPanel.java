package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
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
import com.cybersicilian.exile_core.multiblock.form.HusbandryStations;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The abattoir's panel and plate (#2352): on the plate, the stock penned on the floor, the bin's slots in use and the
 * next kill. Flow: the penned stock in, the bin's fullest stack out (a click empties the bin to the player). Settings are
 * the shared Run/Hold and redstone rule. The bin is a real barrel, so hoppers and hands reach it too. Server side.
 */
final class AbattoirPanel {
    static final String KEY = "exile_core.abattoir.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** The floor is 3x3: nine head fill it. */
    private static final int FLOOR_HEAD = 9;

    private AbattoirPanel() {}

    /** Slots in use and slots in all (0 and 0 without a bin). */
    private record Bin(int used, int slots, ItemStack most) {
        float share() { return slots <= 0 ? 0f : used / (float) slots; }
    }

    private static Bin bin(FormedMachine m) {
        IItemHandler h = HusbandryStations.combined(m,Abattoir.bin(m, m.level()));
        if (h == null) return new Bin(0, 0, ItemStack.EMPTY);
        int used = 0;
        ItemStack most = ItemStack.EMPTY;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            used++;
            if (s.getCount() > most.getCount()) most = s;
        }
        return new Bin(used, h.getSlots(), most.copy());
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(Abattoir.PERIOD));
        long left = m.data().getLong(Abattoir.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int penned = m.data().getInt(Abattoir.PENNED);
        Bin b = bin(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.LIFE, Items.LEAD, Math.min(1f, penned / (float) FLOOR_HEAD), Integer.toString(penned), "", KEY + "gauge.penned"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, b.share(), b.used() + "/" + b.slots(), "", KEY + "gauge.bin"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "", KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        IItemHandler h = Abattoir.bin(m, m.level());
        if (h == null) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_bin")).pointing(at(m, Abattoir.BIN), new ItemStack(Items.BARREL));
        if (TransferShelf.queued(m) || HusbandryStations.routes(m,h).stream().noneMatch(Abattoir::hasRoom)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("bin_full")).pointing(at(m, Abattoir.BIN), ItemStack.EMPTY);
        if (m.data().getInt(Abattoir.PENNED) == 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_stock")).pointing(at(m, Abattoir.GATE), new ItemStack(Items.LEAD));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("butchering"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        int penned = m.data().getInt(Abattoir.PENNED);
        Bin b = bin(m);
        MachinePanel.Buffer in = new MachinePanel.Buffer(new ItemStack(Items.LEAD, Math.max(1, penned)), Math.min(1f, penned / (float) FLOOR_HEAD),
                Cue.Gauge.LIFE.tint, false, Component.translatable(KEY + "flow.penned", penned));
        MachinePanel.Buffer out = new MachinePanel.Buffer(b.most(), b.share(), Cue.Gauge.FILL.tint, false,
                Component.translatable(KEY + "flow.bin", b.used(), b.slots()));
        return new MachinePanel.Flow(List.of(in), progress(m), List.of(out))
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    /** Take: the bin empties to the player. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action) || !(m.level() instanceof ServerLevel level)) return false;
        IItemHandler h = HusbandryStations.combined(m,Abattoir.bin(m, level));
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
        return Abattoir.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
