package com.cybersicilian.exile_legends.dead;

import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A name a grave block holds: who lies in a coffin, or whose name a headstone is carved with. */
public abstract class NamedBlockEntity extends BlockEntity implements KeepsState {
    @Nullable
    private UUID departed;
    private String name = "";


    protected NamedBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public UUID departed() {
        return departed;
    }

    public String name() {
        return name;
    }

    public void set(@Nullable UUID departed, String name) {
        this.departed = departed;
        this.name = name == null ? "" : name;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** The name goes to clients so a headstone can show it carved on its face. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (departed != null) tag.putUUID("Departed", departed);
        tag.putString("Name", name);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        departed = tag.hasUUID("Departed") ? tag.getUUID("Departed") : null;
        name = tag.getString("Name");
    }
}
