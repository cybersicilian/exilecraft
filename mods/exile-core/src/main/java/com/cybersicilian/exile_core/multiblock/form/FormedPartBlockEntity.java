package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.keep.KeepsState;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One formed cell's memory (#2298): the block it was, that block's own block entity data (so a chest in the frame
 * comes back full), and the master's offset from it. Clients get the block but not its data: enough to dig it.
 */
@KeepsState.Exempt("Breaking it unforms the machine and puts back the block it was, with that block's own data (FormedBlock).")
public final class FormedPartBlockEntity extends BlockEntity {
    // Lazily shared by every lookup of this physical module, never stored on the network side.
    private boolean demand;
    boolean demand() { return demand; }
    void demand(boolean next) {
        if (demand==next) return;
        demand=next;
        setChanged();
        if (level!=null) level.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());
    }
    private long fitRevision;
    /** A grip and a cached handler both expire if a socket is removed and refitted. */
    public long fitRevision() { return fitRevision; }
    void refitted() { fitRevision++; demand(false); }

    @Nullable private FrameRates rates;
    FrameRates rates(MachineFrame frame) {
        if (rates==null) rates=new FrameRates(this,frame.units);
        return rates;
    }

    private BlockPos toMaster = BlockPos.ZERO;
    private BlockState original = Blocks.AIR.defaultBlockState();
    @Nullable private CompoundTag originalData;

    public FormedPartBlockEntity(BlockPos pos, BlockState state) { super(FormRegistry.PART_BE.get(), pos, state); }

    /** Set once, as the machine forms. */
    void set(BlockPos master, BlockState was, @Nullable CompoundTag data) {
        toMaster = master.subtract(worldPosition);
        original = was;
        originalData = data;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public BlockPos masterPos() { return worldPosition.offset(toMaster); }

    public BlockState original() { return original; }

    /** The original block entity's saved data, with its id; null when it had none (always null on clients). */
    @Nullable
    public CompoundTag originalData() { return originalData; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (demand) tag.putBoolean("charge_request",true);
        writeShared(tag);
        if (originalData != null) tag.put("data", originalData.copy());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        demand=tag.getBoolean("charge_request");
        toMaster = BlockPos.of(tag.getLong("master"));
        original = FormedParts.readState(registries, tag.getCompound("original"));
        originalData = FormedParts.optional(tag, "data");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void writeShared(CompoundTag tag) {
        tag.putLong("master", toMaster.asLong());
        tag.put("original", FormedParts.writeState(original));
    }
}
