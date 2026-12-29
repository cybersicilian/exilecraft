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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One stockpile cell. Block piles retain their original save format. Crates carry an exact item variant. */
@KeepsState.Exempt("A pile has no item of its own: breaking it spills the goods it holds (StockpilePileBlock.onRemove), never an item carrying them.")
public final class StockpilePileBlockEntity extends BlockEntity {
    private ItemStack sample = ItemStack.EMPTY;
    private boolean crate;
    private int count;

    public StockpilePileBlockEntity(BlockPos pos, BlockState state) {
        super(StockpileRegistry.PILE_BE.get(), pos, state);
    }

    public Item item() { return sample.getItem(); }

    public int count() { return sample.isEmpty() ? 0 : count; }

    public boolean isCrate() { return crate; }

    boolean matches(ItemStack stack) { return ItemStack.isSameItemSameComponents(sample, stack); }

    void set(Item item, int count) {
        this.sample = new ItemStack(item);
        this.crate = false;
        this.count = Math.max(0, count);
        changed();
    }

    void pack(ItemStack stack, int amount) {
        this.sample = stack.copyWithCount(1);
        this.crate = true;
        this.count = amount;
        changed();
    }

    void add(int n) {
        count += n;
        changed();
    }

    /** The caller removes the block when the last item leaves. */
    int take(int n) {
        int t = Math.min(n, count());
        if (t > 0) add(-t);
        return t;
    }

    ItemStack one() { return sample.copy(); }

    ItemStack contents() { return sample.copyWithCount(count()); }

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
            if (crate) tag.put("crate", sample.save(registries));
            else tag.putString("item", BuiltInRegistries.ITEM.getKey(item()).toString());
            tag.putInt("count", count);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crate = tag.contains("crate");
        if (crate) {
            sample = ItemStack.parseOptional(registries, tag.getCompound("crate"));
        } else {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("item"));
            sample = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
        }
        count = Math.max(0, tag.getInt("count"));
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
