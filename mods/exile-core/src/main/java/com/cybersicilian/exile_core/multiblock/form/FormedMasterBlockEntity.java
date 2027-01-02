package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The formed machine (#2298, docs/multiblocks.md § How forming works): which definition it formed from and how it is
 * turned, the block every replaced cell held (by offset from here, for drawing it), the controller cell's own block
 * entity data, and the behaviour's {@link #data()}. Clients get all of it but the controller cell's data.
 */
@KeepsState.Exempt("Breaking any cell unforms the machine and puts every cell back as it was (FormedBlock); nothing is left to carry.")
public final class FormedMasterBlockEntity extends BlockEntity implements FormedMachine {
    public static final ResourceLocation UNFORMED = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "unformed");

    private ResourceLocation definition = UNFORMED;
    private int rotation;
    private String model = "";
    private Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
    private long materialRevision;
    private long housingRevision;

    /** Local client invalidation. Ordinary progress and dial packets do not change the mesh. */
    void faceLayoutChanged() { housingRevision++; }
    public long housingRevision() { return housingRevision; }
    @Nullable FrameSignals.Commands commands;
    private java.util.List<BlockPos> sockets = java.util.List.of();

    /** Only rescan the paid materials when forming or receiving a changed material palette. */
    private void materialsChanged() {
        materialRevision++;
        commands=null;
        sockets = originals.entrySet().stream().filter(e -> e.getValue().getBlock() instanceof MachineFrame)
                .map(Map.Entry::getKey).toList();
    }

    public java.util.List<BlockPos> frameOffsets() { return sockets; }

    /** Changes when the construction changes. A working-state packet alone preserves the cached skin. */
    public long materialRevision() { return materialRevision; }
    @Nullable private CompoundTag ownData;
    private CompoundTag data = new CompoundTag();
    private boolean unforming;
    // Old worlds predate routed kept cells. Only an explicit new build owns them.
    private boolean sealedStores;
    boolean sealedStores() { return sealedStores; }
    @Nullable private FormLayout layout;
    @Nullable private AABB box;
    /** What the body shows: state, why-mark, forming time, fitted upgrades, grade (#2547). */
    private final FormedBody body = new FormedBody();
    /** Client: the chunk is going, so a removal is no unforming. */
    private boolean unloading;
    /** Client: plays the unforming when a formed master goes from the world (set by {@code form/client/FormPlayback}). */
    public static volatile java.util.function.Consumer<FormedMasterBlockEntity> onUnformedClient = be -> {};

    public FormedMasterBlockEntity(BlockPos pos, BlockState state) { super(FormRegistry.MASTER_BE.get(), pos, state); }

    /** Set once, as the machine forms: {@code originals} by offset from here, the controller cell (0,0,0) included. */
    void form(ResourceLocation definition, int rotation, String model, Map<BlockPos, BlockState> originals, @Nullable CompoundTag ownData) {
        this.definition = definition;
        this.rotation = rotation;
        this.model = model;
        this.originals.clear();
        this.originals.putAll(originals);
        materialsChanged();
        this.ownData = ownData;
        sealedStores=!sockets.isEmpty();
        invalidate();
        FrameOptics.onFormation(this);
        KeptStores.reconcile(this);
        body.formed(this, level == null ? 0 : level.getGameTime());   // the client plays the forming from here (#2547)
        if (level != null && !level.isClientSide()) {
            body.read(this, true);
            MachinePlates.refresh(this);   // the control part's plate (#2552)
        }
    }

    /** What the body shows (#2547); a behaviour with no panel source sets its state here, then calls {@link #changed}. */
    public FormedBody body() { return body; }

    @Override
    public ResourceLocation definition() { return definition; }

    /** The definition's form block; on a client without the server's data, one that knows only the model. */
    @Override
    public FormSpec spec() { return FormTable.INSTANCE.get(definition).orElseGet(() -> new FormSpec(null, model, Map.of(), null)); }

    @Override
    public int rotation() { return rotation; }

    /** The layout; it needs the definition's pattern, which is server data, so a remote client has none. */
    @Override
    public FormLayout layout() {
        return knownLayout().orElseThrow(() -> new IllegalStateException("no multiblock definition " + definition + " here"));
    }

    public Optional<FormLayout> knownLayout() {
        if (layout == null) layout = MultiblockTable.INSTANCE.get(definition).map(d -> {
            var modular=sockets.isEmpty()?null:FramePlans.fittedVariant(this,d);
            return new FormLayout(modular==null?d.pattern():modular.pattern(), rotation, spec());
        }).orElse(null);
        return Optional.ofNullable(layout);
    }

    /** Querying redstone must not build thousands of BlockPos objects each tick for the largest frames. */
    @Nullable private FormLayout signalLayout;
    private List<BlockPos> signalCells = List.of();

    @Override
    public List<BlockPos> signalCells() {
        var current = layout();
        if (signalLayout != current) {
            signalCells = List.copyOf(FormedMachine.super.signalCells());
            signalLayout = current;
        }
        return signalCells;
    }

    private final PortGovernor governor = new PortGovernor(this);

    public PortGovernor governor() { return governor; }

    @Override
    public Level level() { return level; }

    @Override
    public BlockPos controllerPos() { return worldPosition; }

    @Override
    public CompoundTag data() { return data; }

    @Override
    public void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The formed model's id, empty when the frame's own blocks are drawn. */
    public String model() { return model; }

    /** The block each replaced cell held, by offset from here. */
    public Map<BlockPos, BlockState> originals() { return Collections.unmodifiableMap(originals); }

    public BlockState originalAt(BlockPos offset) { return originals.getOrDefault(offset, Blocks.AIR.defaultBlockState()); }

    /** The controller cell's original block entity data, with its id (server only). */
    @Nullable
    CompoundTag ownData() { return ownData; }

    public boolean unforming() { return unforming; }

    void markUnforming() {
        unforming=true;
        KeptStores.reconcile(this);
    }

    Fittings.Profile mountProfile;
    final Map<Fittings.Mount, Optional<Fittings.Site>> sites = new LinkedHashMap<>();
    int lastReading = -1;
    Fittings.Profile lastProfile;

    @Nullable private FormedBehaviour connected;

    /** Parts can be queried before the master is installed, and datapacks can replace an existing process. */
    void reconnect(@Nullable FormedBehaviour behaviour) {
        connected = behaviour;
        KeptStores.reconcile(this);
        invalidateFaces();
    }

    /** Wake networks which cache availability when an operator changes an item valve. */
    public void invalidateFaces() {
        if (level == null || level.isClientSide()) return;
        for (var offset : originals.keySet()) {
            var at = worldPosition.offset(offset);
            if (level.isLoaded(at)) level.invalidateCapabilities(at);
        }
    }

    final PanelControl controls = new PanelControl();

    void serverTick() {
        if (unforming) return;
        var current = FormBehaviours.of(definition).orElse(null);
        if (current != connected) reconnect(current);
        if (level != null && !sockets.isEmpty() && (level.getGameTime() + worldPosition.asLong()) % 5 == 0)
            controls.poll(this);
        if (current != null && current.ticks()) current.serverTick(this);
        if (level == null) return;
        long beat = level.getGameTime() + worldPosition.asLong();
        if (Math.floorMod(beat, MachinePlates.REFRESH_TICKS) == 0) {
            // Resolve the drive before sampling the public stroke, including a stop or a restart.
            boolean poseChanged = body.read(this, Math.floorMod(beat, FormedBody.UPGRADE_TICKS) == 0);
            MachinePlates.refresh(this);
            if (poseChanged) changed();
            Dispatch.tick(this);
            Fittings.refresh(this);
        }
    }

    /**
     * A machine formed before its definition named a control part, or before plates existed, gets its plate as it
     * loads (#2588), not only when it forms or ticks: a machine with no ticker would otherwise keep none until re-formed.
     * Read on the next tick, not in the middle of loading its chunk.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server) || definition.equals(UNFORMED)) return;
        server.getServer().tell(new TickTask(server.getServer().getTickCount(), () -> {
            if (isRemoved() || unforming || knownLayout().isEmpty()) return;
            // A saved frame can gain a ticking behaviour in a later version. Keep its data and originals.
            if (!getBlockState().getValue(FormedMasterBlock.TICKING)
                    && FormBehaviours.of(definition).filter(FormedBehaviour::ticks).isPresent()
                    && server.hasChunkAt(worldPosition) && server.getBlockEntity(worldPosition)==this)
                server.setBlock(worldPosition,getBlockState().setValue(FormedMasterBlock.TICKING,true),
                        Block.UPDATE_CLIENTS);
            reconnect(FormBehaviours.of(definition).orElse(null));
            RackDispatch.restore(this);
            boolean relooked = body.relook(this);
            // Older saves predate the mesh flag. Reconcile loaded frame states only.
            if (!sockets.isEmpty()) {
                var plan=FramePlans.fitted(this);
                if (plan!=null)
                    for (var offset:sockets) {
                        var pos=worldPosition.offset(offset);
                        if (server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                            part.refreshHousing(this,MachineFrame.integrated(plan,model,offset,rotation));
                    }
            }
            boolean poseChanged = body.read(this, true);
            MachinePlates.refresh(this);
            if (poseChanged || relooked) changed();
        }));
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) FormBehaviours.of(definition).ifPresent(b -> b.unloaded(this));
        super.onChunkUnloaded();
        unloading = true;
    }

    /** A formed master leaving a client's world for any reason but its chunk going has unformed: play it back. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide() && !unloading && !definition.equals(UNFORMED)) onUnformedClient.accept(this);
    }

    /** Every replaced cell, a block wider (a formed model may stand proud of its frame). */
    public AABB renderBox() {
        if (box == null) {
            AABB b = new AABB(worldPosition);
            for (BlockPos o : originals.keySet()) b = b.minmax(new AABB(worldPosition.offset(o)));
            float reach = body().look().signature().map(s -> 1.5f * s.scale()).orElse(0f);   // a scaled part's sweep
            box = b.inflate(1 + Math.ceil(reach));
        }
        return box;
    }

    private void invalidate() {
        sites.clear();
        lastReading = -1;
        layout = null;
        box = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag, false);
        if (ownData != null) tag.put("own", ownData.copy());
        if (sealedStores) tag.putByte("keptPorts",(byte)1);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sealedStores=tag.getByte("keptPorts")==1;
        var previous = originals;
        int previousTurn = rotation;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("definition"));
        definition = id == null ? UNFORMED : id;
        rotation = tag.getInt("rotation");
        model = tag.getString("model");
        originals = new LinkedHashMap<>();
        for (Tag t : tag.getList("originals", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BlockState state = FormedParts.readState(registries, c.getCompound("state"));
            if (c.contains("offsets", Tag.TAG_LONG_ARRAY)) {
                for (long at : c.getLongArray("offsets")) originals.put(BlockPos.of(at), state);
            } else originals.put(BlockPos.of(c.getLong("at")), state);
        }
        if (previousTurn != rotation || !previous.equals(originals)) materialsChanged();
        ownData = FormedParts.optional(tag, "own");
        data = tag.getCompound("data");
        body.load(tag.getCompound("body"));
        invalidate();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag, true);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void writeShared(CompoundTag tag, boolean network) {
        tag.putString("definition", definition.toString());
        tag.putInt("rotation", rotation);
        tag.putString("model", model);
        ListTag list = new ListTag();
        // Keep the save format stable. On the wire send each repeated block state
        // just once, even when thousands of frame blocks share it.
        if (network && originals.size() > 128) {
            var groups = new LinkedHashMap<BlockState, it.unimi.dsi.fastutil.longs.LongArrayList>();
            originals.forEach((at, state) -> groups.computeIfAbsent(state,
                    key -> new it.unimi.dsi.fastutil.longs.LongArrayList()).add(at.asLong()));
            groups.forEach((state, offsets) -> {
                CompoundTag c = new CompoundTag();
                c.putLongArray("offsets", offsets.toLongArray());
                c.put("state", FormedParts.writeState(state));
                list.add(c);
            });
        } else originals.forEach((at, state) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("at", at.asLong());
            c.put("state", FormedParts.writeState(state));
            list.add(c);
        });
        tag.put("originals", list);
        long now = level == null ? 0 : level.getGameTime();
        var state = ProcessWork.snapshot(data, now, network);
        MachineActivity.project(definition, state, now, network);
        // Tracking clients do not hold a panel lease; keep receipts in server saves only.
        if (network && state.contains("production_orders", Tag.TAG_COMPOUND))
            state.getCompound("production_orders").remove("dispatch_receipts");
        if (network && level != null && !level.isClientSide) {
            int slot = OrderBook.nextStockSlot(this);
            if (slot > 0) state.putInt("process_slot", slot);
        }
        tag.put("data", state);
        tag.put("body", body.save());
    }
}
