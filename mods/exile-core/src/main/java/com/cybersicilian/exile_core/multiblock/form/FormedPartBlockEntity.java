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
    @Nullable private FaceRack rack;
    private long fitRevision;
    public boolean fitted() { return rack!=null; }
    public FaceRack rack() {
        if (rack==null) rack=new FaceRack(this);
        return rack;
    }
    public long fitRevision() { return fitRevision; }
    void refitted() { fitRevision++; }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof net.minecraft.server.level.ServerLevel world && !MachineFrame.staged(getBlockState()))
            PendingUnforms.get(world).loaded(world,this);
        // Demand is ephemeral. A saved relay cannot enable a controller before its circuit is revalidated.
        if (rack!=null && level instanceof net.minecraft.server.level.ServerLevel server &&
                rack.faces().stream().anyMatch(side->rack.role(side)==FrameSocket.Role.RELAY))
            server.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }

    @Override public boolean triggerEvent(int id,int value) {
        if (id!=FaceRack.MOVE) return super.triggerEvent(id,value);
        if (rack!=null) rack.move(net.minecraft.core.Direction.from3DDataValue(value));
        return true;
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
        writeShared(tag);
        if (rack!=null) rack.write(tag,registries,false);
        if (originalData != null) tag.put("data", originalData.copy());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        toMaster = BlockPos.of(tag.getLong("master"));
        original = FormedParts.readState(registries, tag.getCompound("original"));
        originalData = FormedParts.optional(tag, "data");
        boolean previous=rack!=null;
        rack=FaceRack.read(this,tag,registries);
        fitRevision++;
        if (previous && level!=null && !level.isClientSide && !isRemoved()) level.invalidateCapabilities(worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        if (rack!=null) rack.write(tag,registries,true);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void writeShared(CompoundTag tag) {
        tag.putLong("master", toMaster.asLong());
        tag.put("original", FormedParts.writeState(original));
    }
}
