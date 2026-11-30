package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import io.github.stainlessstasis.manifold.animation.AnimationPhase;
import io.github.stainlessstasis.manifold.animation.AnimationPhaseTransition;
import io.github.stainlessstasis.manifold.factory_component.producer.ProducerBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_power.CableAnchorProvider;
import io.github.stainlessstasis.manifold.multiblock.MultiblockControllerAccess;
import io.github.stainlessstasis.manifold.util.DirectionalOffset;
import io.github.stainlessstasis.manifold.util.FactorySounds;
import io.github.stainlessstasis.manifold.util.TickDebouncer;
import io.github.stainlessstasis.satiscraftory.menu.miner.MinerContainerData;
import io.github.stainlessstasis.satiscraftory.menu.miner.MinerMenu;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import io.github.stainlessstasis.satiscraftory.registry.SCSounds;
import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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

import static io.github.stainlessstasis.manifold.menu.MenuConstants.PLAYER_INV_X;
import static io.github.stainlessstasis.manifold.menu.MenuConstants.PLAYER_INV_Y;

public class MinerBlockEntity extends ProducerBlockEntity
        implements MultiblockControllerAccess, CableAnchorProvider, AnimationPhaseTransition,
        MenuDataProvider {
    private static final int SLOT_X = (int) (PLAYER_INV_X * 1.5);
    private static final int SLOT_Y = PLAYER_INV_Y / 2 - 10;
    private static final int BUFFER_FULL_THRESHOLD_TICKS = 100;
    private static final int SETTLE_INTERVAL_TICKS = 20;

    private @Nullable BlockPos linkedNodePos = null;
    private @Nullable ResourceLocation resourceNodeId = null;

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
            linkToResourceNode(serverLevel);
            registerPowerConsumer(serverLevel);
        }
    }

    @Override
    public List<BlockPos> getMultiblockFillerPositions() {
        Direction facing = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        return MinerBlock.MULTIBLOCK_SHAPE.absoluteFillerPositions(getBlockPos(), facing);
    }

    /**
     * Links this miner to the nearest free Resource Nodes node, or to the one it already mines (#1141), and gives its
     * producer the node's meter. A miner with no node stands idle.
     */
    private void linkToResourceNode(ServerLevel level) {
        Producer producer = getFactoryComponent();
        if (producer == null) return;
        GlobalPos self = GlobalPos.of(level.dimension(), getBlockPos());
        MinerNodeLinks links = MinerNodeLinks.get(level);
        MinerNodeLinks.Link link = links.get(self);
        if (link == null) {
            BlockPos nodePos = MinerBlock.findNearbyResourceNode(level, getBlockPos(), links);
            NodeStrainAccess.NodeView view = nodePos == null ? null : NodeStrainAccess.view(level, nodePos).orElse(null);
            if (view == null) {
                producer.setActive(false);
                return;
            }
            link = new MinerNodeLinks.Link(nodePos, view.item(), view.purity(), view.strain(), 0);
            links.put(self, link);
        }
        linkedNodePos = link.node;
        if (level.isLoaded(link.node)) {
            resourceNodeId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(link.node).getBlock());
        }
        NodeHarvestMeter.attach(links, self, producer);
        syncToClients();
    }

    /**
     * Settles the strain this miner owes its node and takes the node's real strain back (a pressurizer may have
     * relieved it, a player may have mined it), while both are loaded. A node that is gone idles the miner.
     */
    void settle(ServerLevel level) {
        Producer producer = getFactoryComponent();
        if (producer == null) return;
        GlobalPos self = GlobalPos.of(level.dimension(), getBlockPos());
        MinerNodeLinks links = MinerNodeLinks.get(level);
        MinerNodeLinks.Link link = links.get(self);
        if (link == null) {
            linkToResourceNode(level);
            return;
        }
        if (!level.isLoaded(link.node)) return;
        NodeStrainAccess.NodeView view = NodeStrainAccess.view(level, link.node).orElse(null);
        if (view == null) {
            links.remove(self);
            linkedNodePos = null;
            resourceNodeId = null;
            producer.setActive(false);
            syncToClients();
            return;
        }
        NodeStrainAccess.addStrain(level, link.node, link.owed);
        link.owed = 0;
        link.item = view.item();
        link.purity = view.purity();
        link.strain = NodeStrainAccess.strain(level, link.node).orElse(link.strain);
        links.setDirty();
        NodeHarvestMeter.pace(producer, link);
    }

    public @Nullable BlockPos getLinkedNodePos() {
        return linkedNodePos;
    }

    public @Nullable ResourceLocation getResourceNodeId() {
        return resourceNodeId;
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

        miner.tickPowerIndicator(level);
        if (Math.floorMod(level.getGameTime() + pos.asLong(), SETTLE_INTERVAL_TICKS) == 0) miner.settle(level);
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
        buf.writeVarInt(PLAYER_INV_Y);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        Producer producer = getFactoryComponent();
        return new MinerMenu(
                containerId, playerInventory, producer, getPowerDemand(),
                SLOT_X, SLOT_Y, PLAYER_INV_X, PLAYER_INV_Y,
                ContainerLevelAccess.create(serverLevel, getBlockPos()),
                new MinerContainerData(producer, serverLevel::getGameTime)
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
        if (resourceNodeId != null) {
            output.putString("ResourceNodeId", resourceNodeId.toString());
        }
        output.putBoolean("IsBlocked", bufferFullDebouncer.get());
        output.putBoolean("IsPowered", isPowered);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        ValueInput input = new ValueInput(tag, registries);
        String resourceNodeString = input.getStringOr("ResourceNodeId", "");
        if (!resourceNodeString.isEmpty()) {
            resourceNodeId = ResourceLocation.parse(resourceNodeString);
        }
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