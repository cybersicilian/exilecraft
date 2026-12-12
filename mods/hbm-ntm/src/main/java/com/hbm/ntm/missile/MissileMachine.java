package com.hbm.ntm.missile;

import com.hbm.ntm.cycle.CycleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The launch pad's and the ABM battery's shared body (#2528): a few typed slots any pipe, funnel or arm fills (taking
 * out is by hand only, so a hopper cannot steal a warhead), and an FE store filled from the grid.
 */
abstract class MissileMachine extends BlockEntity implements IItemHandler {
    final NonNullList<ItemStack> items;
    final CycleBlock.Store energy;

    MissileMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity) {
        super(type, pos, state);
        items = NonNullList.withSize(slots, ItemStack.EMPTY);
        energy = new CycleBlock.Store(capacity, capacity / 20, 0);
    }

    /** Whether {@code stack} belongs in {@code slot}. */
    abstract boolean fits(int slot, ItemStack stack);

    /** How many {@code slot} holds. */
    int limit(int slot) { return 1; }

    @Override
    public int getSlots() { return items.size(); }

    @Override
    public ItemStack getStackInSlot(int slot) { return items.get(slot); }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !fits(slot, stack)) return stack;
        ItemStack in = items.get(slot);
        if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(in, stack)) return stack;
        int room = Math.min(limit(slot), stack.getMaxStackSize()) - in.getCount();
        if (room <= 0) return stack;
        int moved = Math.min(room, stack.getCount());
        if (!simulate) {
            items.set(slot, stack.copyWithCount(in.getCount() + moved));
            setChanged();
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

    @Override
    public int getSlotLimit(int slot) { return limit(slot); }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) { return fits(slot, stack); }

    /** Puts what {@code hand} holds into the first slot it fits; true when any went in. */
    boolean offer(Player player, ItemStack hand) {
        for (int s = 0; s < items.size(); s++) {
            ItemStack left = insertItem(s, hand, false);
            if (left.getCount() != hand.getCount()) {
                if (!player.getAbilities().instabuild) hand.setCount(left.getCount());
                return true;
            }
        }
        return false;
    }

    /** Hands everything back to {@code player}. */
    void empty(Player player) {
        for (int s = 0; s < items.size(); s++) {
            if (!items.get(s).isEmpty()) player.getInventory().placeItemBackInInventory(items.get(s));
            items.set(s, ItemStack.EMPTY);
        }
        setChanged();
    }

    void drop(Level level) {
        for (ItemStack s : items) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s);
        items.replaceAll(s -> ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        tag.putInt("fe", energy.getEnergyStored());
        for (int s = 0; s < items.size(); s++) {
            if (!items.get(s).isEmpty()) tag.put("slot" + s, items.get(s).save(regs));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        energy.set(tag.getInt("fe"));
        for (int s = 0; s < items.size(); s++) {
            items.set(s, tag.contains("slot" + s) ? ItemStack.parseOptional(regs, tag.getCompound("slot" + s)) : ItemStack.EMPTY);
        }
    }
}
