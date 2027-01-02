package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.DriveConversion;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** The ordinary pulley and lens retain their belt use. On a machine they occupy adjacent
 * cells. Neither changes the frame or exports power. A disconnected fitting can be mined. */
public final class DriveAttachments {
    private DriveAttachments() {}
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty COUPLED = BooleanProperty.create("coupled");
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    private static final DeferredBlock<Mount> MOTOR = BLOCKS.registerBlock("drive_pulley", Mount::new, properties());
    private static final DeferredBlock<Lens> LENS = BLOCKS.registerBlock("beam_face", Lens::new, properties());
    private static final Supplier<BlockEntityType<Node>> NODE = TYPES.register("exterior_drive",
            () -> BlockEntityType.Builder.of(Node::new, MOTOR.get(), LENS.get()).build(null));
    private static volatile boolean provider;

    public static boolean opticalReady() { return provider; }
    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.COPPER)
                .strength(2, 5).pushReaction(PushReaction.BLOCK).noOcclusion();
    }

    public static Item pulley() { return attachment(MOTOR.get(), "exile_core.drive.motor"); }
    public static Item lens() { return attachment(LENS.get(), "exile_core.drive.optical"); }
    private static Item attachment(Block block, String help) {
        return new BlockItem(block, new Item.Properties()) {
            @Override public void appendHoverText(ItemStack stack, TooltipContext context,
                                                  List<Component> lines, TooltipFlag flags) {
                super.appendHoverText(stack, context, lines, flags);
                lines.add(Component.translatable(help));
            }
        };
    }

    /** Wired from the optional belt registration. No Create class is linked on Core-only installs. */
    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        TYPES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK, NODE.get(), Node::terminal));
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            provider = BeamCharge.hasSource() && BeamCharge.registerSink(LENS.get(), DriveAttachments::absorb);
        }));
    }

    private static class Mount extends BaseEntityBlock {
        private static final MapCodec<Mount> CODEC = simpleCodec(Mount::new);
        Mount(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }
        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            b.add(FACING);
        }
        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Node(p, s); }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        @Override protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return s.getValue(FACING).getAxis() == Direction.Axis.X
                    ? Block.box(0, 2, 2, 16, 14, 14) : Block.box(2, 2, 0, 14, 14, 16);
        }
        @Override protected BlockState rotate(BlockState s, Rotation r) {
            return s.setValue(FACING, r.rotate(s.getValue(FACING)));
        }
        @Override protected BlockState mirror(BlockState s, Mirror m) {
            return rotate(s, m.getRotation(s.getValue(FACING)));
        }

        @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
            Direction face = ctx.getClickedFace();
            Level world = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            if (!face.getAxis().isHorizontal() || !world.isLoaded(pos) || !world.getBlockState(pos).isAir()) return null;
            boolean lens = this instanceof Lens;
            BlockPos behind = pos.relative(face.getOpposite());
            if (!world.isLoaded(behind)) return null;
            boolean coupled = lens && motor(world.getBlockState(behind), face);
            BlockPos socket = coupled ? behind.relative(face.getOpposite()) : behind;
            if (!world.isLoaded(socket) || !(world.getBlockEntity(socket) instanceof FormedPartBlockEntity part)
                    || !part.fitted()) return null;
            Role role = lens && !coupled ? Role.RECEIVER : Role.SHAFT;
            if (part.rack().role(face) != role) return null;
            if (world instanceof ServerLevel level) {
                FramePort port = FramePort.resolve(level, socket, face, role, role);
                if (port == null || !(ctx.getPlayer() instanceof ServerPlayer p) || !p.mayBuild() || p.isSpectator()
                        || !p.canInteractWithBlock(behind, 1) || !level.mayInteract(p, socket)
                        || !level.mayInteract(p, port.link().master().controllerPos())) return null;
                if (lens && !provider) {
                    p.displayClientMessage(Component.translatable("exile_core.drive.no_beam"), true);
                    return null;
                }
            }
            BlockState placed = defaultBlockState().setValue(FACING, face);
            return lens ? placed.setValue(COUPLED, coupled) : placed;
        }
    }

    private static final class Lens extends Mount {
        private static final MapCodec<Lens> CODEC = simpleCodec(Lens::new);
        Lens(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(COUPLED, false));
        }
        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(COUPLED);
        }
    }

    private static boolean motor(BlockState state, Direction face) {
        return state.is(MOTOR.get()) && state.getValue(FACING) == face;
    }

    private static long absorb(BlockEntity entity, long offered) {
        if (!provider || !(entity instanceof Node optical) || !optical.getBlockState().is(LENS.get())
                || !(entity.getLevel() instanceof ServerLevel level) || !optical.active(level)) return 0;
        BlockPos source = BeamCharge.source();
        Direction face = optical.facing();
        if (source == null || !level.isLoaded(source)) return 0;
        BlockPos delta = source.subtract(optical.getBlockPos());
        int axial = delta.getX() * face.getStepX() + delta.getZ() * face.getStepZ();
        int across = delta.getX() * face.getStepZ() - delta.getZ() * face.getStepX();
        if (axial <= 0 || Math.abs(across) > axial || Math.abs(delta.getY()) > axial) return 0;
        return optical.take(level, offered);
    }

    /** Only the master or native receiver ever owns work. A fresh lens cannot replay a shot. */
    @KeepsState.Exempt("Only live drive telemetry. Paid work stays with the formed machine.")
    public static final class Node extends BlockEntity {
        private long at = Long.MIN_VALUE;
        private int offered, applied;
        private boolean busy;
        private final IEnergyStorage terminal = new Motor();
        Node(BlockPos pos, BlockState state) { super(NODE.get(), pos, state); }
        public Direction facing() { return getBlockState().getValue(FACING); }
        public boolean recent(long now) { return at >= 0 && now >= at && now - at < 2; }
        public int input(long now) { return recent(now) ? offered : 0; }
        public int useful(long now) { return recent(now) ? applied : 0; }

        private void pulse(ServerLevel level, int incoming, int used) {
            at = level.getGameTime();
            offered = incoming;
            applied = used;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
            var tag = new CompoundTag();
            if (level != null && recent(level.getGameTime())) {
                tag.putLong("at", at);
                tag.putInt("input", offered);
                tag.putInt("useful", applied);
            }
            return tag;
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
            super.loadAdditional(tag, provider);
            at = tag.contains("at") && level != null && level.isClientSide ? tag.getLong("at") : Long.MIN_VALUE;
            offered = tag.getInt("input");
            applied = tag.getInt("useful");
        }

        private boolean active(ServerLevel server) {
            return level == server && server.getServer().isSameThread() && !isRemoved()
                    && server.isLoaded(worldPosition) && server.shouldTickBlocksAt(worldPosition)
                    && server.getBlockEntity(worldPosition) == this;
        }

        private boolean behindLens() {
            var front = worldPosition.relative(facing());
            if (level == null || !level.isLoaded(front)) return true;
            var s = level.getBlockState(front);
            return s.is(LENS.get()) && s.getValue(FACING) == facing() && s.getValue(COUPLED);
        }

        private @Nullable IEnergyStorage terminal(@Nullable Direction side) {
            return side != null && side == facing() && getBlockState().is(MOTOR.get())
                    ? terminal : null;
        }

        private @Nullable FramePort port(ServerLevel server, Role role) {
            var frame = worldPosition.relative(facing().getOpposite());
            if (!server.isLoaded(frame) || !server.shouldTickBlocksAt(frame)) return null;
            var port = FramePort.resolve(server, frame, facing(), role, role);
            if (port == null || !port.open()) return null;
            var m = port.link().master();
            return MachineSettings.running(m) && server.shouldTickBlocksAt(m.controllerPos()) ? port : null;
        }

        /** A motor accepts only a useful impulse. A side wire cannot impersonate a lens. */
        private int motor(int input, boolean optical, boolean simulate, int shot) {
            if (busy || !(level instanceof ServerLevel server) || !active(server) || !getBlockState().is(MOTOR.get())
                    || input < DriveConversion.MOTOR_FE || behindLens() != optical) return 0;
            busy = true;
            try {
                FramePort port = port(server, Role.SHAFT);
                if (port == null || !(port.link().behaviour() instanceof HandProcess job)) return 0;
                var m = port.link().master();
                var governor = m.governor();
                if (!governor.acceptsPower() || governor.power(terminal) < DriveConversion.MOTOR_FE) return 0;
                if (!DriveTurns.open(m) || !job.wantsDrive(m)) return 0;
                if (!port.open() || !active(server) || behindLens() != optical || !DriveTurns.open(m)) return 0;
                if (simulate) return DriveConversion.MOTOR_FE;
                int n = DriveTurns.motor(m, port, worldPosition, optical, shot);
                if (n == 0) return 0;
                governor.charged(DriveConversion.MOTOR_FE);
                pulse(server, DriveConversion.MOTOR_FE, n);
                return DriveConversion.MOTOR_FE;
            } finally {
                busy = false;
            }
        }

        /** Use a fresh, metered FE capability on the paid receiver, including on a partial charge. */
        private int take(ServerLevel server, long offered) {
            int useful = DriveConversion.delivered(offered);
            if (busy || useful == 0 || at == server.getGameTime()) return 0;
            var behind = worldPosition.relative(facing().getOpposite());
            if (!server.isLoaded(behind) || !server.shouldTickBlocksAt(behind)) return 0;
            int packet = Math.toIntExact(Math.min(Integer.MAX_VALUE, offered));
            busy = true;
            try {
                int used;
                if (getBlockState().getValue(COUPLED)) {
                    if (!(server.getBlockEntity(behind) instanceof Node node)
                            || !DriveAttachments.motor(node.getBlockState(), facing())) return 0;
                    used = node.motor(useful, true, false, packet);
                } else {
                    var port = port(server, Role.RECEIVER);
                    if (port == null) return 0;
                    var receiver = server.getCapability(Capabilities.EnergyStorage.BLOCK, behind, facing());
                    if (receiver == null || !port.open() || !receiver.canReceive()) return 0;
                    used = receiver.receiveEnergy(useful, false);
                }
                if (used <= 0) return 0;
                pulse(server, packet, used);
                return DriveConversion.incident(used);
            } finally {
                busy = false;
            }
        }

        private final class Motor implements IEnergyStorage {
            @Override public int receiveEnergy(int n, boolean simulate) { return motor(n, false, simulate, 0); }
            @Override public int extractEnergy(int n, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return 0; }
            @Override public int getMaxEnergyStored() { return DriveConversion.MOTOR_FE; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() {
                return level instanceof ServerLevel server && active(server) && getBlockState().is(MOTOR.get()) && !behindLens();
            }
        }
    }
}
