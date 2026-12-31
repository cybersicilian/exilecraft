package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import io.github.stainlessstasis.manifold.animation.AnimationPhase;
import io.github.stainlessstasis.manifold.animation.AnimationPhaseTransition;
import io.github.stainlessstasis.manifold.factory_component.machine.MachinePace;
import io.github.stainlessstasis.manifold.factory_component.producer.ProducerBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_power.CableAnchorProvider;
import io.github.stainlessstasis.manifold.multiblock.MultiblockControllerAccess;
import io.github.stainlessstasis.manifold.multiblock.MultiblockFillerBlockEntity;
import io.github.stainlessstasis.manifold.util.DirectionalOffset;
import io.github.stainlessstasis.manifold.util.FactorySounds;
import io.github.stainlessstasis.manifold.util.TickDebouncer;
import io.github.stainlessstasis.satiscraftory.menu.miner.MinerContainerData;
import io.github.stainlessstasis.satiscraftory.menu.miner.MinerMenu;
import io.github.stainlessstasis.satiscraftory.menu.miner.OreSample;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import io.github.stainlessstasis.satiscraftory.registry.SCSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import io.github.stainlessstasis.manifold.port.ValueInput;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import io.github.stainlessstasis.manifold.port.ValueOutput;
import net.minecraft.world.phys.Vec3;
import io.github.stainlessstasis.manifold.port.MenuDataProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static io.github.stainlessstasis.manifold.menu.MenuConstants.PLAYER_INV_X;

public class MinerBlockEntity extends ProducerBlockEntity
        implements MultiblockControllerAccess, CableAnchorProvider, AnimationPhaseTransition,
        MenuDataProvider {
    /** The output slot and the player's inventory on the miner's brass panel (MinerScreen draws round them). */
    public static final int SLOT_X = 12;
    public static final int SLOT_Y = 14;
    public static final int INV_Y = 112;
    /** Sample windows on the panel: the richest kinds under the drill. */
    public static final int MAX_SAMPLES = 6;
    private static final int BUFFER_FULL_THRESHOLD_TICKS = 100;
    // Filler changes need not reach the controller. Stagger the perimeter check separately from geology.
    private static final int SITE_REFRESH_TICKS = 40;
    /** A loaded miner reads its ground again this often (a day), so ground a player has dug out counts. */
    private static final int RESCAN_INTERVAL_TICKS = 24000;

    /** The last scan of the ground, cached so the miner keeps its pace unloaded; null until the first scan. */
    private @Nullable GroundScan.Result scan = null;
    /** The kind the player picked (#1271, "Player picks the ore"); null mines the commonest. */
    private @Nullable String chosenKind = null;
    private long lastScanTick = 0L;

    public final MinerAnimationStates animationStates = new MinerAnimationStates();
    public AnimationPhase animationPhase = AnimationPhase.IDLE;
    public boolean hasDescended = false;

    private final TickDebouncer bufferFullDebouncer = new TickDebouncer(false, BUFFER_FULL_THRESHOLD_TICKS);
    private boolean isPowered = false;
    private boolean previousPowered = false;

    public static final Vec3 PARTICLE_LOCAL_OFFSET = new Vec3(0, 0, -4);
    public static final long PARTICLE_INTERVAL_MS = 10L;
    public static final double PARTICLE_JITTER = 0.3d;
    private final Vec3 particleOffset;
    private long lastParticleTime = -1L;

    public static final Vec3 CABLE_ANCHOR_LOCAL_OFFSET = new Vec3(-11, 139, -63.5).scale(1/16f);
    private final Vec3 cableAnchorPos;

    public MinerBlockEntity(BlockPos pos, BlockState state) {
        this(SCBlockEntities.MINER.get(), pos, state);
    }

    public MinerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : Direction.NORTH;
        this.particleOffset = DirectionalOffset.toWorld(facing, PARTICLE_LOCAL_OFFSET);
        this.cableAnchorPos = Vec3.atLowerCornerOf(getBlockPos()).add(getCableOffset(state, CABLE_ANCHOR_LOCAL_OFFSET));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            if (scan == null) scanGround(serverLevel);
            else applyScan(serverLevel);
            registerPowerConsumer(serverLevel);
        }
    }

    @Override
    public List<BlockPos> getMultiblockFillerPositions() {
        Direction facing = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        return MinerBlock.MULTIBLOCK_SHAPE.absoluteFillerPositions(getBlockPos(), facing);
    }

    /** Where the drill bites: the column the miner's scanner reads is centred here. */
    public static BlockPos drillHead(BlockPos pos, Direction facing) {
        Vec3 offset = DirectionalOffset.toWorld(facing, PARTICLE_LOCAL_OFFSET);
        return BlockPos.containing(pos.getX() + 0.5 + offset.x, pos.getY(), pos.getZ() + 0.5 + offset.z);
    }

    public BlockPos drillHead() {
        return drillHead(getBlockPos(), getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    /**
     * Reads the ground under the drill (#1271) and caches what it found; the engine keeps the pace it sets while the
     * miner is unloaded.
     */
    GroundScan.Result scanGround(ServerLevel level) {
        GroundScan.Result result = GroundScan.scan(level, drillHead());
        scan = result;
        lastScanTick = level.getGameTime();
        setChanged();
        applyScan(level);
        return result;
    }

    /** Sets the producer's item and pace from the cached scan and the player's pick; lean ground idles it. */
    // Recomputed on load from the saved choice, ground scan and actual buffer.
    private boolean awaitingDrain;

    private void applyScan(ServerLevel level) {
        Producer producer = getFactoryComponent();
        if (producer == null) return;
        awaitingDrain = false;
        GroundScan.Vein vein = vein();
        if (vein == null) {
            producer.setActive(false);
        } else {
            var next = GroundScan.yieldOf(level, BuiltInRegistries.BLOCK.get(vein.block()), drillHead());
            if (producer.getBufferedCount() > 0 && !next.equals(producer.getItemId())) {
                // Keep the previous stack extractable under its original item id.
                producer.setActive(false);
                awaitingDrain = true;
                syncToClients();
                return;
            }
            producer.setItemId(next);
            refreshInterval(level, producer, vein);
            producer.setActive(true);
        }
        syncToClients();
    }

    /** Only the next interval changes. Keep the paid deadline and the ore in the output buffer. */
    private void refreshInterval(ServerLevel level, Producer producer, GroundScan.Vein vein) {
        long base = OreRichness.intervalTicks(vein.ore());
        if (base <= 0) return;
        long fastest = OreRichness.intervalTicks(Integer.MAX_VALUE);
        long ticks = base;
        if (base > fastest) {
            double pace = installedPace(level);
            if (Double.isFinite(pace) && pace > 0) ticks = Math.max(fastest, MachinePace.ticks(base, pace));
        }
        if (producer.getInterval() != ticks) producer.setInterval(ticks);
    }

    /** No chunk loads, no free speed from a partial or foreign multiblock, holes are excluded from the footprint. */
    private double installedPace(ServerLevel level) {
        var cells = getMultiblockFillerPositions();
        for (var cell : cells) {
            if (!level.isLoaded(cell) || !(level.getBlockEntity(cell) instanceof MultiblockFillerBlockEntity filler)
                    || !getBlockPos().equals(filler.getControllerPos())) return 0;
        }
        var footprint = new java.util.ArrayList<BlockPos>(cells.size() + 1);
        footprint.add(getBlockPos());
        footprint.addAll(cells);
        return MachinePace.site(level, footprint);
    }

    /**
     * The player picks a kind on the panel (a sample window or the selector knob, #1271). Only a kind the ground
     * offers can be picked; returns whether it was.
     */
    public boolean chooseOre(ServerLevel level, String kind) {
        if (!offered().contains(kind)) return false;
        chosenKind = kind;
        setChanged();
        applyScan(level);
        return true;
    }

    /** The panel's sample windows: the richest kinds under the drill, commonest first, lean ones after. */
    public List<OreSample> samples() {
        if (scan == null) return List.of();
        Map<String, Integer> counts = new TreeMap<>();
        scan.veins().forEach((kind, vein) -> counts.put(kind, vein.ore()));
        return OreChoice.ranked(counts, MAX_SAMPLES).stream()
                .map(kind -> new OreSample(kind, scan.veins().get(kind).block(), counts.get(kind)))
                .toList();
    }

    /** The kinds worth mining here, commonest first. */
    public List<String> offered() {
        return scan == null ? List.of() : scan.offered();
    }

    /** The kind mined: the player's pick while the ground offers it, else the commonest; null on lean ground. */
    public @Nullable String getOreKind() {
        return OreChoice.resolve(offered(), chosenKind);
    }

    /** The mined kind's ore count; on lean ground, the commonest kind's (for the too-lean message). */
    public int getOreCount() {
        GroundScan.Vein vein = vein();
        return vein != null ? vein.ore() : scan == null ? 0 : scan.mostOre();
    }

    /** The ore block mined (drill particles). */
    public @Nullable ResourceLocation getOreBlockId() {
        GroundScan.Vein vein = vein();
        return vein == null ? null : vein.block();
    }

    private @Nullable GroundScan.Vein vein() {
        String kind = getOreKind();
        return kind == null || scan == null ? null : scan.veins().get(kind);
    }

    @Override
    public void onEnterStartup(long gameTime) {
        if (!hasDescended) {
            animationStates.startupDescend.start((int) gameTime);
        } else {
            animationStates.startupAlreadyDescended.start((int) gameTime);
        }
        FactorySounds.playLocal(this, particleOffset, SCSounds.MINER_STARTUP.value(), 1f, 1f);
    }

    @Override
    public void onEnterLoop(long gameTime) {
        animationStates.startupDescend.stop();
        animationStates.startupAlreadyDescended.stop();
        hasDescended = true;
        lastParticleTime = -1L;
    }

    @Override
    public void onEnterCooldown(long gameTime) {
        FactorySounds.playLocal(this, particleOffset, SCSounds.MINER_COOLDOWN.value(), 1f, 1f);
    }

    public void setLastParticleTime(long animationMilliseconds) {
        lastParticleTime = animationMilliseconds;
    }

    public long getLastParticleTime() {
        return lastParticleTime;
    }

    public Vec3 getParticleOffset() {
        return particleOffset;
    }


    public boolean isBufferFull() {
        if (level instanceof ServerLevel) {
            return getFactoryComponent().isBufferFull();
        } else {
            return bufferFullDebouncer.get();
        }
    }

    public boolean isPowered() {
        if (level instanceof ServerLevel) {
            return getFactoryComponent().isPowered();
        } else {
            return isPowered;
        }
    }

    @Override
    public Vec3 getCableAnchorPos() {
        return cableAnchorPos;
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, MinerBlockEntity miner) {
        Producer producer = miner.getFactoryComponent();
        if (producer == null) return;

        if (miner.bufferFullDebouncer.update(producer.isBufferFull())) {
            miner.syncToClients();
        }

        boolean powered = producer.isPowered();
        if (powered != miner.previousPowered) {
            miner.isPowered = powered;
            miner.previousPowered = powered;
            miner.syncToClients();
        }

        if (miner.awaitingDrain && producer.getBufferedCount() == 0) miner.applyScan(level);
        miner.tickPowerIndicator(level);
        if (level.getGameTime() - miner.lastScanTick >= RESCAN_INTERVAL_TICKS) miner.scanGround(level);
        else if (!miner.awaitingDrain && Math.floorMod(level.getGameTime() + pos.asLong(), SITE_REFRESH_TICKS) == 0) {
            var current = miner.vein();
            if (current != null) miner.refreshInterval(level, producer, current);
        }
    }

    @Override
    public void writeClientSideData(@Nullable AbstractContainerMenu menu, @NotNull RegistryFriendlyByteBuf buf) {
        Producer producer = getFactoryComponent();
        buf.writeResourceLocation(producer.getItemId());
        buf.writeVarLong(producer.getInterval());
        buf.writeDouble(getPowerDemand());
        buf.writeVarInt(SLOT_X);
        buf.writeVarInt(SLOT_Y);
        buf.writeVarInt(PLAYER_INV_X);
        buf.writeVarInt(INV_Y);
        OreSample.LIST_CODEC.encode(buf, samples());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        Producer producer = getFactoryComponent();
        List<OreSample> samples = samples();
        List<String> kinds = samples.stream().map(OreSample::kind).toList();
        return new MinerMenu(
                containerId, playerInventory, producer, getPowerDemand(),
                SLOT_X, SLOT_Y, PLAYER_INV_X, INV_Y,
                ContainerLevelAccess.create(serverLevel, getBlockPos()),
                new MinerContainerData(producer, serverLevel::getGameTime, () -> kinds.indexOf(getOreKind())),
                samples, kind -> chooseOre(serverLevel, kind)
        );
    }

    @Override
    public @NotNull Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        ValueOutput output = new ValueOutput(tag, registries);
        if (scan != null) {
            CompoundTag veins = new CompoundTag();
            scan.veins().forEach((kind, vein) -> {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Ore", vein.ore());
                entry.putString("Block", vein.block().toString());
                veins.put(kind, entry);
            });
            tag.put("Veins", veins);
            output.putLong("LastScan", lastScanTick);
        }
        if (chosenKind != null) output.putString("ChosenOre", chosenKind);
        output.putBoolean("IsBlocked", bufferFullDebouncer.get());
        output.putBoolean("IsPowered", isPowered);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        ValueInput input = new ValueInput(tag, registries);
        scan = null; // a miner saved before the ore pick has no veins and rescans as it loads
        if (tag.contains("Veins", Tag.TAG_COMPOUND)) {
            CompoundTag veins = tag.getCompound("Veins");
            Map<String, GroundScan.Vein> read = new TreeMap<>();
            for (String kind : veins.getAllKeys()) {
                CompoundTag entry = veins.getCompound(kind);
                read.put(kind, new GroundScan.Vein(entry.getInt("Ore"), ResourceLocation.parse(entry.getString("Block"))));
            }
            scan = new GroundScan.Result(read);
            lastScanTick = input.getLongOr("LastScan", 0L);
        }
        String chosen = input.getStringOr("ChosenOre", "");
        chosenKind = chosen.isEmpty() ? null : chosen;
        bufferFullDebouncer.restore(input.getBooleanOr("IsBlocked", false));
        isPowered = input.getBooleanOr("IsPowered", false);
        previousPowered = isPowered;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    private void syncToClients() {
        if (level != null) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}