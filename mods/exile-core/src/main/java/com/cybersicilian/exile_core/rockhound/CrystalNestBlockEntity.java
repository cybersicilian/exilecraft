package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A crystal nest's gem (#1513): set by the pocket that places it, saved, and sent to clients so the nest can show it. */
@KeepsState.Exempt("Worldgen only: a gem pocket places it with its gem; it has no item, and a pick gives the rough (#1513).")
public class CrystalNestBlockEntity extends BlockEntity {
    private static final String FIND = "find";
    private @Nullable NestFind find;
    /** The client's cached stack of {@link #find}, drawn every frame. */
    private @Nullable ItemStack shown;

    public CrystalNestBlockEntity(BlockPos pos, BlockState state) { super(CrystalNests.BE.get(), pos, state); }

    public Optional<NestFind> find() { return Optional.ofNullable(find); }

    /** Sets the nest's gem (worldgen, a command, a test). */
    public void set(NestFind find) {
        this.find = find;
        this.shown = null;
        setChanged();
    }

    /** The rough the nest shows; empty for a nest without a gem. */
    public ItemStack shown() {
        if (shown == null) shown = find == null ? ItemStack.EMPTY : find.shown();
        return shown;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (find != null) NestFind.CODEC.encodeStart(NbtOps.INSTANCE, find).ifSuccess(t -> tag.put(FIND, t));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        find = tag.contains(FIND) ? NestFind.CODEC.parse(NbtOps.INSTANCE, tag.get(FIND)).result().orElse(null) : null;
        shown = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
