package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.api.StockpileAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Everything stored in a box of a level ({@link StockpileAccess}: stockpiles, piles, item containers, remote stores)
 * as one item handler, so logistics that speak {@link IItemHandler} (an AE2 storage bus, a Create funnel, the recipe
 * rack) reach all of it at once. One slot per kind held, plus a free slot; a slot's count is the whole amount of that
 * kind (it may exceed a stack). Inserting into any slot stores by the stockpile rules (blocks to stockpiles, items to
 * containers); extracting takes that kind from anywhere in the box. The view is read at most once a tick.
 *
 * <p>Remote stores can nest (a factory inside a factory), so reading one inside another is limited to
 * {@link #MAX_DEPTH} levels, which also stops a loop.
 */
public final class BoxItemHandler implements IItemHandler {
    /** How many remote stores deep a read may go. */
    public static final int MAX_DEPTH = 4;
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private final ServerLevel level;
    private final BlockPos min, max;
    private final StockpileAccess access;
    private List<ItemStack> kinds = List.of();
    private long readAt = Long.MIN_VALUE;

    public BoxItemHandler(ServerLevel level, BlockPos min, BlockPos max, StockpileAccess access) {
        this.level = level;
        this.min = min.immutable();
        this.max = max.immutable();
        this.access = access;
    }

    /** Whether a read now would be too deep (the caller should treat the store as empty). */
    static boolean tooDeep() { return DEPTH.get()[0] >= MAX_DEPTH; }

    private List<ItemStack> kinds() {
        long now = level.getGameTime();
        if (now == readAt) return kinds;
        readAt = now;
        int[] depth = DEPTH.get();
        if (depth[0] >= MAX_DEPTH) return kinds = List.of();
        depth[0]++;
        try {
            List<ItemStack> out = new ArrayList<>();
            for (Map.Entry<ResourceLocation, Long> e : access.contents(level, min, max).entrySet()) {
                Item item = BuiltInRegistries.ITEM.get(e.getKey());
                if (item == Items.AIR || e.getValue() <= 0) continue;
                out.add(new ItemStack(item, (int) Math.min(Integer.MAX_VALUE, e.getValue())));
            }
            return kinds = out;
        } finally {
            depth[0]--;
        }
    }

    private void changed() { readAt = Long.MIN_VALUE; }

    @Override
    public int getSlots() { return kinds().size() + 1; }

    @Override
    public ItemStack getStackInSlot(int slot) {
        List<ItemStack> k = kinds();
        return slot >= 0 && slot < k.size() ? k.get(slot).copy() : ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || tooDeep()) return stack;
        int[] depth = DEPTH.get();
        depth[0]++;
        try {
            ItemStack left = access.put(level, min, max, stack, simulate);
            if (!simulate && left.getCount() != stack.getCount()) changed();
            return left;
        } finally {
            depth[0]--;
        }
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        List<ItemStack> k = kinds();
        if (amount <= 0 || slot < 0 || slot >= k.size() || tooDeep()) return ItemStack.EMPTY;
        ItemStack kind = k.get(slot);
        int[] depth = DEPTH.get();
        depth[0]++;
        try {
            ItemStack got = access.take(level, min, max, s -> s.is(kind.getItem()), Math.min(amount, kind.getMaxStackSize()), simulate);
            if (!simulate && !got.isEmpty()) changed();
            return got;
        } finally {
            depth[0]--;
        }
    }

    @Override
    public int getSlotLimit(int slot) { return Integer.MAX_VALUE; }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) { return true; }
}
