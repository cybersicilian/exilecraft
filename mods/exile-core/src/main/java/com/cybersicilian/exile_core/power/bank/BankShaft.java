package com.cybersicilian.exile_core.power.bank;

import com.cybersicilian.exile.rules.units.RotaryDrive;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.infinity.IndustrialInfinity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A retained Create generator. It holds no charge and only drives the shaft facing away from its bank. */
public final class BankShaft extends DirectionalKineticBlock implements IBE<BankShaft.Drive> {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    private static final String NAME = "flywheel_output";
    private static final java.util.function.Supplier<net.minecraft.world.level.block.Block> THROAT =
            BLOCKS.registerBlock("manifold_throat", net.minecraft.world.level.block.Block::new,
                    Properties.of().strength(4).sound(SoundType.METAL).requiresCorrectToolForDrops());
    private static final java.util.function.Supplier<BankShaft> BLOCK = BLOCKS.registerBlock(NAME, BankShaft::new,
            Properties.of().strength(3.5f).sound(SoundType.METAL).requiresCorrectToolForDrops());
    private static final java.util.function.Supplier<BlockEntityType<Drive>> TYPE = ENTITIES.register(NAME,
            () -> BlockEntityType.Builder.of(Drive::new, BLOCK.get()).build(null));

    public static void init(IEventBus bus) {
        ITEMS.registerSimpleBlockItem(NAME, BLOCK);
        ITEMS.registerSimpleBlockItem("manifold_throat", THROAT);
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                com.simibubi.create.api.contraption.train.PortalTrackProvider.REGISTRY.register(THROAT.get(),
                        com.cybersicilian.exile_core.infinity.ManifoldRail::exit)));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    public BankShaft(Properties properties) { super(properties); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }

    @Override public Class<Drive> getBlockEntityClass() { return Drive.class; }
    @Override public BlockEntityType<Drive> getBlockEntityType() { return TYPE.get(); }

    public static final class Drive extends GeneratingKineticBlockEntity {
        private int torque;
        private int rpm;

        public Drive(BlockPos pos, BlockState state) { super(TYPE.get(), pos, state); }

        @Override public void addBehaviours(java.util.List<com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour> behaviours) {}

        @Override public float calculateAddedStressCapacity() {
            return torque;
        }

        @Override public float getGeneratedSpeed() {
            return getBlockState().getValue(FACING).getAxisDirection().getStep() * rpm;
        }

        @Override public void tick() {
            super.tick();
            if (level == null || level.isClientSide) return;
            Direction out = getBlockState().getValue(FACING);
            var master = FormedParts.loadedMaster(level, worldPosition.relative(out.getOpposite())).orElse(null);
            boolean enabled = master != null && (Banks.FLYWHEEL.id.equals(master.definition())
                    || IndustrialInfinity.FLYWHEEL.equals(master.definition())
                    || com.cybersicilian.exile_core.infinity.DimensionalManifold.ID.equals(master.definition()))
                    && master.knownLayout().isPresent()
                    && master.layout().cellsOf("outlet").stream().anyMatch(cell -> master.worldPos(cell).equals(worldPosition))
                    && level.shouldTickBlocksAt(master.controllerPos())
                    && level.isLoaded(worldPosition.relative(out))
                    && level.getBlockEntity(worldPosition.relative(out)) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity
                    && !hasSource();
            int work = 0;
            if (enabled) {
                if (IndustrialInfinity.spinning(master)) work = RotaryDrive.DIRECT.load * Banks.RPM;
                else if (Banks.FLYWHEEL.id.equals(master.definition())) work = Banks.drive(master);
            }
            int nextRpm = Math.min(Banks.RPM, work);
            if (enabled && com.cybersicilian.exile_core.infinity.DimensionalManifold.ID.equals(master.definition())) {
                nextRpm = Math.min(Banks.RPM, Math.round(Math.abs(
                        com.cybersicilian.exile_core.infinity.DimensionalManifold.speed(master))));
                work = nextRpm * RotaryDrive.DIRECT.load;
            }
            int nextTorque = nextRpm == 0 ? 0 : work / nextRpm;
            boolean speedChanged = nextRpm != rpm || nextRpm == 0 && !hasSource() && getTheoreticalSpeed() != 0;
            if (speedChanged || nextTorque != torque) {
                rpm = nextRpm;
                torque = nextTorque;
                if (speedChanged) updateGeneratedRotation();
                else notifyStressCapacityChange(torque);
            }
        }
    }
}
