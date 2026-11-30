package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The stockpile cells in a box as item slots, for code that gathers from {@link IItemHandler}s (the recipe rack's
 * craft from nearby, #270): one slot per cell that holds something, top layer first as {@link StockpileService#take}
 * takes, each reading a plain block or a pile ({@link StockpileService#held}). Taking lifts from the world; nothing
 * goes in through here ({@link StockpileService#put} places blocks by the stockpile rules).
 */
public final class StockpileCells implements IItemHandler {
    private final Level level;
    private final List<BlockPos> cells;

    private StockpileCells(Level level, List<BlockPos> cells) {
        this.level = level;
        this.cells = cells;
    }

    /** The cells holding something in the box, top layer first; none on the client. */
    public static StockpileCells in(Level level, BlockPos min, BlockPos max) {
        List<BlockPos> out = new ArrayList<>();
        if (level instanceof ServerLevel sl) {
            for (Stockpiles.Area area : StockpileData.get(sl).touching(min, max)) {
                List<Pos> in = area.cellsIn(StockpileData.pos(min), StockpileData.pos(max));
                for (int i = in.size() - 1; i >= 0; i--) {
                    BlockPos bp = StockpileData.block(in.get(i));
                    if (level.isLoaded(bp) && StockpileService.held(level, bp, level.getBlockState(bp)) != null) out.add(bp);
                }
            }
        }
        return new StockpileCells(level, out);
    }

    @Override
    public int getSlots() { return cells.size(); }

    @Override
    public ItemStack getStackInSlot(int slot) {
        BlockPos bp = cells.get(slot);
        StockpileService.Held h = StockpileService.held(level, bp, level.getBlockState(bp));
        return h == null ? ItemStack.EMPTY : new ItemStack(h.item(), h.count());
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        BlockPos bp = cells.get(slot);
        BlockState s = level.getBlockState(bp);
        StockpileService.Held h = StockpileService.held(level, bp, s);
        if (h == null || amount <= 0) return ItemStack.EMPTY;
        int want = Math.min(amount, Math.min(h.count(), new ItemStack(h.item()).getMaxStackSize()));
        int got = simulate ? want : StockpileService.takeFrom(level, bp, s, h, want);
        return got == 0 ? ItemStack.EMPTY : new ItemStack(h.item(), got);
    }

    @Override
    public int getSlotLimit(int slot) { return 64; }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) { return false; }
}
