package com.cybersicilian.exile_legends.storied;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The one item a display case holds, synced to clients so the case's renderer can show it. */
public class DisplayCaseBlockEntity extends BlockEntity implements KeepsState {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("Item"); }

    private ItemStack item = ItemStack.EMPTY;

    public DisplayCaseBlockEntity(BlockPos pos, BlockState state) {
        super(StoriedInit.DISPLAY_CASE_ENTITY.get(), pos, state);
    }

    public ItemStack item() {
        return item;
    }

    /** Sets the item, updates the case's {@code storied} state, and tells clients. */
    public void setItem(ItemStack stack) {
        item = stack;
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            boolean storied = stack.has(StoriedInit.STORY.get());
            if (state.hasProperty(DisplayCaseBlock.STORIED) && state.getValue(DisplayCaseBlock.STORIED) != storied) {
                state = state.setValue(DisplayCaseBlock.STORIED, storied);
                level.setBlock(worldPosition, state, Block.UPDATE_ALL);
            }
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!item.isEmpty()) tag.put("Item", item.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        item = tag.contains("Item") ? ItemStack.parseOptional(registries, tag.getCompound("Item")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        // Always non-empty, so an emptied case still updates the client.
        tag.putBoolean("Synced", true);
        if (!item.isEmpty()) tag.put("Item", item.save(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
