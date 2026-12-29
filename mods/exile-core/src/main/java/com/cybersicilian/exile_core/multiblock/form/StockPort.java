package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The same single-kind bed and product table for players and transport. Read returns a
 * detached snapshot. Only a successful non-simulated transfer writes it back. A player
 * can reclaim an input, but an extractor can only pull completed work.
 */
public record StockPort(String inlet, String outlet, int slots, Supplier<FormedStock> read,
                        Consumer<FormedStock> save, Predicate<ItemStack> accepts, IntSupplier capacity) {
    private static final String KEY = "exile_core.machine.stock.";

    @Nullable
    public IItemHandler face(String part) {
        if (inlet.equals(part)) return new Feed();
        if (!outlet.isEmpty() && outlet.equals(part)) return new FormedTableFace(read, save, slots);
        return null;
    }

    /** The same acceptance and capacity check for a stroke by hand and an automated insertion. */
    public int load(FormedStock stock, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !accepts.test(stack) || !stock.bedTakes(stack)) return 0;
        int moved = stock.load(stack, capacity.getAsInt());
        if (moved > 0 && !simulate) save.accept(stock);
        return moved;
    }

    private final class Feed implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return slot == 0 ? capacity.getAsInt() : 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && !stack.isEmpty() && accepts.test(stack);
        }
        @Override public ItemStack getStackInSlot(int slot) {
            if (slot != 0) return ItemStack.EMPTY;
            var stock = read.get();
            return stock.kind().copyWithCount(stock.count());
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty()) return stack;
            ItemStack left = stack.copy();
            load(read.get(), left, simulate);
            return left;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    }

    public boolean act(ServerPlayer player, String action, String side, int index) {
        if (player.isSpectator() || !player.isAlive() || index < 0) return false;
        if (MachinePanels.IN.equals(side) && index == 0) {
            var stock = read.get();
            if (MachinePanels.PUT.equals(action)) return load(stock, player.getMainHandItem(), false) > 0;
            if (!MachinePanels.TAKE.equals(action) || stock.count() == 0) return false;
            var taken = stock.kind().copyWithCount(Math.min(stock.count(), stock.kind().getMaxStackSize()));
            stock.use(taken.getCount());
            save.accept(stock);
            MachinePanels.give(player, taken);
            return true;
        }
        if (outlet.isEmpty() || !MachinePanels.OUT.equals(side) || !MachinePanels.TAKE.equals(action) || index >= slots)
            return false;
        var stack = new FormedTableFace(read, save, slots).extractItem(index, Integer.MAX_VALUE, false);
        if (stack.isEmpty()) return false;
        MachinePanels.give(player, stack);
        return true;
    }

    public MachinePanel.Flow flow(float progress) {
        var stock = read.get();
        int cap = Math.max(1, capacity.getAsInt());
        var kind = stock.kind();
        var shown = kind.copyWithCount(Math.min(stock.count(), kind.getMaxStackSize()));
        var bed = new MachinePanel.Buffer(shown, Math.min(1f, (float) stock.count() / cap), Cue.Gauge.FILL.tint,
                false, Component.translatable(KEY + "input", stock.count(), cap),
                MachinePanel.Buffer.PUT | (stock.count() > 0 ? MachinePanel.Buffer.TAKE : 0), stock.count() + "/" + cap);
        var out = new ArrayList<MachinePanel.Buffer>();
        for (var stack : stock.table())
            out.add(new MachinePanel.Buffer(stack.copy(), (float) stack.getCount() / stack.getMaxStackSize(),
                    Cue.Gauge.PROGRESS.tint, false, Component.translatable(KEY + "output"), MachinePanel.Buffer.TAKE));
        if (!outlet.isEmpty() && out.isEmpty())
            out.add(new MachinePanel.Buffer(ItemStack.EMPTY, 0, Cue.Gauge.PROGRESS.tint, false, Component.translatable(KEY + "output")));
        return new MachinePanel.Flow(List.of(bed), progress, List.copyOf(out));
    }
}
