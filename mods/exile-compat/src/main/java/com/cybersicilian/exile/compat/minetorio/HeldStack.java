package com.cybersicilian.exile.compat.minetorio;

import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * A Create depot's or weighted ejector's held stack as one slot a robot reads, empties and fills ({@link DepotEnd}).
 * Create's own handler will not merge into a depot's held item, so a requester fed a few items a trip would take one
 * delivery and turn the rest away; robots stack onto it here, up to one stack. The processing buffer (fan output) is
 * left to Create's funnels.
 */
final class HeldStack implements IItemHandlerModifiable {
    private final ServerLevel level;
    private final BlockPos pos;

    private final Predicate<ItemStack> accepts;

    HeldStack(ServerLevel level, BlockPos pos, Predicate<ItemStack> accepts) {
        this.accepts = accepts;
        this.level = level;
        this.pos = pos;
    }

    private DepotBehaviour depot() {
        if (!level.isLoaded(pos)) return null;
        return BlockEntityBehaviour.get(level, pos, DepotBehaviour.TYPE);
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        DepotBehaviour depot = slot == 0 ? depot() : null;
        return depot == null ? ItemStack.EMPTY : depot.getHeldItemStack();
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        DepotBehaviour depot = slot == 0 ? depot() : null;
        if (depot == null) return;
        if (stack.isEmpty()) depot.removeHeldItem();
        else depot.setCenteredHeldItem(new TransportedItemStack(stack.copy()));
        if (level.getBlockEntity(pos) instanceof SmartBlockEntity be) be.notifyUpdate();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != 0 || stack.isEmpty() || !accepts.test(stack)) return stack;
        DepotBehaviour depot = depot();
        if (depot == null) return stack;
        ItemStack on = depot.getHeldItemStack();
        if (!on.isEmpty() && !ItemStack.isSameItemSameComponents(on, stack)) return stack;
        int room = stack.getMaxStackSize() - on.getCount();
        if (room <= 0) return stack;
        int moved = Math.min(room, stack.getCount());
        if (!simulate) setStackInSlot(0, stack.copyWithCount(on.getCount() + moved));
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 0 || amount <= 0) return ItemStack.EMPTY;
        ItemStack on = getStackInSlot(0);
        if (on.isEmpty()) return ItemStack.EMPTY;
        int taken = Math.min(amount, on.getCount());
        if (!simulate) setStackInSlot(0, on.copyWithCount(on.getCount() - taken));
        return on.copyWithCount(taken);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && accepts.test(stack);
    }
}
