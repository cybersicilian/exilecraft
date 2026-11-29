package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A pile in a stockpile cell: one kind of block and how many (2 to {@code per_cell}). */
@KeepsState.Exempt("A pile has no item of its own: breaking it spills the blocks it holds (StockpilePileBlock.onRemove), never an item carrying them.")
public final class StockpilePileBlockEntity extends BlockEntity {
    private Item item = Items.AIR;
    private int count;

    public StockpilePileBlockEntity(BlockPos pos, BlockState state) {
        super(StockpileRegistry.PILE_BE.get(), pos, state);
    }

    public Item item() { return item; }

    public int count() { return item == Items.AIR ? 0 : count; }

    void set(Item item, int count) {
        this.item = item;
        this.count = Math.max(0, count);
        changed();
    }

    void add(int n) { set(item, count + n); }

    /** Takes up to {@code n}; returns how many were taken. The caller removes the block when it reaches zero. */
    int take(int n) {
        int t = Math.min(n, count());
        if (t > 0) set(item, count - t);
        return t;
    }

    /** The blocks as items, for spilling. */
    ItemStack contents() { return count() == 0 ? ItemStack.EMPTY : new ItemStack(item, count); }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            if (level instanceof net.minecraft.server.level.ServerLevel sl) {
                StockpileData data = StockpileData.get(sl);
                var area = data.containing(worldPosition);
                if (area != null) StockpileWatcher.schedule(sl, StockpileData.block(area.stakeA()));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (count() > 0) {
            tag.putString("item", BuiltInRegistries.ITEM.getKey(item).toString());
            tag.putInt("count", count);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("item"));
        item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        count = tag.getInt("count");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
