package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.List;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.items.IItemHandler;

/** A public counter exposes only the building's own pile cells, never arbitrary inventories inside its bounds. */
public final class StockpileCounter implements IItemHandler {
    private final ServerLevel level;
    private final BlockPos desk;
    private final Stockpiles.Area area;
    private final List<BlockPos> cells;
    private final StockpileCells inventory;
    private final IntSupplier allowance;

    public StockpileCounter(ServerLevel level, BlockPos desk, Stockpiles.Area area, List<BlockPos> cells, IntSupplier allowance) {
        this.level = level;
        this.desk = desk.immutable();
        this.area = area;
        this.cells = List.copyOf(cells);
        this.inventory = new StockpileCells(level, this.cells);
        this.allowance = allowance;
    }

    /** Re-forming replaces the area. A previously cached handler must close even at identical coordinates. */
    private int limit(int slot) {
        if (slot < 0 || slot >= cells.size() || !level.isLoaded(desk)) return 0;
        var data = StockpileData.get(level);
        var pos = cells.get(slot);
        if (area != data.byStake(desk) || !data.isFixed(area) || data.owner(area) != null
                || !LoadedBlockGrid.ready(level, pos) || data.containing(pos) != area) return 0;
        return allowance.getAsInt();
    }

    @Override public int getSlots() { return cells.size(); }
    @Override public ItemStack getStackInSlot(int slot) {
        return limit(slot) > 0 ? inventory.getStackInSlot(slot) : ItemStack.EMPTY;
    }
    @Override public int getSlotLimit(int slot) {
        return limit(slot) > 0 ? Math.max(Stockpiles.crateCapacity(64), StockpileData.get(level).perCell(area)) : 0;
    }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty() || limit(slot) <= 0) return false;
        // Converting a named or component-bearing block to a plain world block would lose its identity.
        return !StorageRules.isPlaceable(stack) || stack.getItem() instanceof BlockItem block
                && !(block.getBlock() instanceof EntityBlock) && stack.getComponentsPatch().isEmpty();
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        int amount = Math.min(stack.getCount(), limit(slot));
        var left = StockpileService.INSTANCE.putPile(level, cells.get(slot), stack.copyWithCount(amount), simulate);
        return stack.copyWithCount(stack.getCount() - amount + left.getCount());
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int count = Math.min(amount, limit(slot));
        return count <= 0 ? ItemStack.EMPTY : inventory.extractItem(slot, count, simulate);
    }
}
