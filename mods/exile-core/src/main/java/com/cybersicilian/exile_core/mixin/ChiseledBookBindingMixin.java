package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.storage.BookBinding;
import com.cybersicilian.exile_core.storage.Bookcases;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Send six binding numbers on chunk load and on native hand/hopper changes. Never mirror the inventory. */
@Mixin(ChiseledBookShelfBlockEntity.class)
abstract class ChiseledBookBindingMixin extends BlockEntity {
    @Unique private byte[] exile$bindings = new byte[0];

    private ChiseledBookBindingMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var shelf = (ChiseledBookShelfBlockEntity) (Object) this;
        var bindings = new byte[shelf.getContainerSize()];
        for (int i = 0; i < bindings.length; i++) bindings[i] = BookBinding.style(shelf.getItem(i));
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putByteArray("ExileBindings", bindings);
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Inject(method = "updateState", at = @At("TAIL"))
    private void exile$refresh(int slot, CallbackInfo ci) {
        if (level == null || level.isClientSide()) return;
        // Replacing one book with another can leave all six occupancy flags unchanged.
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void exile$read(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (!tag.contains("ExileBindings")) return;
        exile$bindings = tag.getByteArray("ExileBindings");
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override public ModelData getModelData() {
        return ModelData.builder().with(Bookcases.NATIVE_BINDINGS, exile$bindings).build();
    }
}
