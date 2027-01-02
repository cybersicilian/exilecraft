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
    @Nullable private NativeWindow window;
    @Nullable public NativeWindow nativeWindow() { return window; }
    NativeWindow window() {
        if (window==null) window=new NativeWindow();
        return window;
    }
    private long fitRevision;
    public boolean fitted() { return rack!=null; }
    public FaceRack rack() {
        if (rack==null) rack=new FaceRack(this);
        return rack;
    }
    public long fitRevision() { return fitRevision; }
    void refitted() { fitRevision++; }

    private void refreshAppearance() { refreshAppearance(toMaster); }

    private void refreshAppearance(BlockPos offset) {
        if (level==null || !level.isClientSide || offset.equals(BlockPos.ZERO)) return;
        var at=worldPosition.offset(offset);
        if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof FormedMasterBlockEntity master)
            master.faceLayoutChanged();
    }

    // Local cache key only. A panel replacing a hatch on the same face changes its
    // clearance and its neighbours. A retained empty rate window contributes zero.
    private long faceMask() {
        long sides=0;
        if (rack!=null) for (var side:rack.faces())
            sides|=(long)rack.role(side).ordinal()<<(8*side.get3DDataValue());
        return sides;
    }

    void refreshHousing(FormedMasterBlockEntity owner,boolean clad) {
        var state=getBlockState();
        if (!isRemoved() && state.getBlock() instanceof MachineFrame && state.getValue(MachineFrame.BOUND)
                && state.getValue(MachineFrame.CLAD)!=clad && owner.getBlockPos().equals(masterPos())
                && owner.originalAt(toMaster.multiply(-1)).is(state.getBlock()))
            level.setBlock(worldPosition,state.setValue(MachineFrame.CLAD,clad),Block.UPDATE_CLIENTS);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (rack!=null) refreshAppearance();
        if (level instanceof net.minecraft.server.level.ServerLevel world && !MachineFrame.staged(getBlockState())) {
            PendingUnforms.get(world).loaded(world,this);
            // The controller handles its own chunk. A neighbouring chunk can arrive later,
            // e.g. when reopening a machine formed before the housing flag existed.
            if (getBlockState().getBlock() instanceof MachineFrame
                    && !new net.minecraft.world.level.ChunkPos(worldPosition).equals(new net.minecraft.world.level.ChunkPos(masterPos())))
                world.getServer().tell(new net.minecraft.server.TickTask(world.getServer().getTickCount(),()->{
                    if (isRemoved() || !world.hasChunkAt(worldPosition) || world.getBlockEntity(worldPosition)!=this) return;
                    FormedParts.loadedMaster(world,worldPosition).ifPresent(owner->{
                        var plan=FramePlans.fitted(owner);
                        if (plan!=null) refreshHousing(owner,MachineFrame.integrated(plan,owner.model(),toMaster.multiply(-1),owner.rotation()));
                    });
                }));
        }
        if (rack!=null) { FrameSignals.changed(this); FrameDrives.changed(this); NativeWork.changed(this); RackGrid.changed(this); }
        NativeSignals.refit(this);
        // Demand is ephemeral. A saved relay cannot enable a controller before its circuit is revalidated.
        if (rack!=null && level instanceof net.minecraft.server.level.ServerLevel server &&
                rack.faces().stream().anyMatch(side->rack.role(side)==FrameSocket.Role.RELAY))
            server.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }

    @Override public void onChunkUnloaded() {
        if (rack!=null) refreshAppearance();
        FrameSignals.forget(this);
        FrameDrives.forget(this);
        NativeWork.forget(this);
        RackGrid.forget(this);
        super.onChunkUnloaded();
    }

    @Override public void setRemoved() {
        if (rack!=null) refreshAppearance();
        FrameSignals.forget(this);
        FrameDrives.forget(this);
        NativeWork.forget(this);
        RackGrid.forget(this);
        super.setRemoved();
    }

    @Override public boolean triggerEvent(int id,int value) {
        if (id==NativeWindow.ADVANCE) {
            if (window!=null && level!=null && level.isClientSide) window.mark(value,level.getGameTime());
            return true;
        }
        if (id==FaceRack.DIAL) {
            if (level!=null && level.isClientSide && rack!=null)
                rack.dial(net.minecraft.core.Direction.from3DDataValue(value&7),((value&255)>>3)-1);
            return true;
        }
        if (id!=FaceRack.MOVE) return super.triggerEvent(id,value);
        if (rack!=null) rack.move(net.minecraft.core.Direction.from3DDataValue(value));
        return true;
    }

    private BlockPos toMaster = BlockPos.ZERO;
    private String nativeDesign="";
    final StationSupply supply=new StationSupply(this);
    public String stationFamily() {
        int end=nativeDesign.indexOf(ServicePosts.SUFFIX+"/");
        return end<0?"":nativeDesign.substring(0,end);
    }
    String nativeDesign() { return nativeDesign; }
    void nativeDesign(String key) { nativeDesign=key; }
    private BlockState original = Blocks.AIR.defaultBlockState();
    @Nullable private CompoundTag originalData;

    public FormedPartBlockEntity(BlockPos pos, BlockState state) { super(FormRegistry.PART_BE.get(), pos, state); }

    /** Set once, as the machine forms. */
    void set(BlockPos master, BlockState was, @Nullable CompoundTag data) {
        toMaster = master.subtract(worldPosition);
        original = was;
        originalData = data;
        if (rack!=null) { FrameSignals.changed(this); FrameDrives.changed(this); NativeWork.changed(this); RackGrid.changed(this); }
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public BlockPos masterPos() { return worldPosition.offset(toMaster); }

    /** Exchange a component for a fresh item of the same block, retaining its orientation. */
    public boolean replaceOriginalWithFreshSameBlock() {
        if (level == null || level.isClientSide() || original.isAir()) return false;
        originalData = null;
        setChanged();
        return true;
    }

    public BlockState original() { return original; }

    /** The original block entity's saved data, with its id; null when it had none (always null on clients). */
    @Nullable
    public CompoundTag originalData() { return originalData; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag);
        if (rack!=null) rack.write(tag,registries,false);
        if (!nativeDesign.isEmpty()) supply.save(tag);
        if (originalData != null) tag.put("data", originalData.copy());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var previousMaster=toMaster;
        long before=faceMask();
        toMaster = BlockPos.of(tag.getLong("master"));
        nativeDesign=NativeFrames.savedKey(tag.getString("native_drawing"),toMaster);
        supply.load(tag);
        original = FormedParts.readState(registries, tag.getCompound("original"));
        originalData = FormedParts.optional(tag, "data");
        if (level!=null && !level.isClientSide && rack!=null) NativeWork.forget(this,previousMaster);
        window=nativeDesign.isEmpty()?null:NativeWindow.read(tag,registries);
        var prior=rack;
        boolean previous=rack!=null;
        rack=FaceRack.read(this,tag,registries);
        if (prior!=null && rack!=null && level!=null && level.isClientSide && previousMaster.equals(toMaster))
            rack.continueMotion(prior);
        if (!previousMaster.equals(toMaster)) refreshAppearance(previousMaster);
        if (!previousMaster.equals(toMaster) || before!=faceMask()) refreshAppearance();
        fitRevision++;
        if (previous || rack!=null) { FrameSignals.changed(this); FrameDrives.changed(this); NativeWork.changed(this); RackGrid.changed(this); }
        if (previous && level!=null && !level.isClientSide && !isRemoved()) level.invalidateCapabilities(worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        if (rack!=null) rack.write(tag,registries,true);
        if (window!=null && level!=null) window.write(tag,level.getGameTime());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void writeShared(CompoundTag tag) {
        tag.putLong("master", toMaster.asLong());
        if (!nativeDesign.isEmpty()) tag.putString("native_drawing",nativeDesign);
        tag.put("original", FormedParts.writeState(original));
    }
}
