package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.progress.CreativeSections;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import com.cybersicilian.exile.rules.units.ElectricHeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Electric Heater (docs/progression/design-calls-power-tiers.md calls 1 and 2, #1343, #1344): it goes where a
 * Create burner goes and takes the fuel out of a heat line. FE from a wire on any side gives Heated while a basin above
 * it or a fan's air through it uses the heat ({@link ElectricHeaterBlockEntity}; rates in exile-rules
 * {@link ElectricHeat}). It carries Create's own {@link BlazeBurnerBlock#HEAT_LEVEL}, so the basin and the fan read it
 * with no mixin; its tags make it a blasting catalyst Create's air passes through. A laser beam on it gives
 * Superheated: it is in {@code #oritech:laser_powered}, and the beam reaches its {@link BeamCharge} through Oritech's
 * beam sinks. It is never a boiler heater, at any heat: it stays out of Create's {@code BoilerHeater} registry, so the
 * motor stays the one way from FE to rotation (rule 5).
 *
 * <p>Create's property means this class loads only with Create: {@code compat.CreateCompat} calls {@link #init}.
 */
public final class ElectricHeater extends BaseEntityBlock {
    public static final MapCodec<ElectricHeater> CODEC = simpleCodec(ElectricHeater::new);
    public static final EnumProperty<HeatLevel> HEAT = BlazeBurnerBlock.HEAT_LEVEL;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<ElectricHeater> BLOCK = BLOCKS.registerBlock("electric_heater", ElectricHeater::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.5f, 6f).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops().lightLevel(BlazeBurnerBlock::getLight).noOcclusion());
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final Supplier<BlockEntityType<ElectricHeaterBlockEntity>> BE = BLOCK_ENTITIES.register("electric_heater",
            () -> BlockEntityType.Builder.of(ElectricHeaterBlockEntity::new, BLOCK.get()).build(null));

    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 10, 15), box(3, 10, 3, 13, 12, 13), box(1, 10, 1, 3, 15, 3),
            box(13, 10, 1, 15, 15, 3), box(1, 10, 13, 3, 15, 15), box(13, 10, 13, 15, 15, 15), box(0, 15, 0, 16, 16, 16));

    public ElectricHeater(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(HEAT, HeatLevel.NONE));
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        BeamCharge.register();
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> BeamCharge.registerSink(BLOCK.get(), ElectricHeat.BEAM_CHARGE_FE)));
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BE.get(), ElectricHeaterBlockEntity::energyFace));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER) e.accept(ITEM);
        });
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(HEAT); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    /** A basin stands on the bars and wires meet its sides, as on a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ElectricHeaterBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BE.get(), ElectricHeaterBlockEntity::serverTick);
    }

    /** A hot heater shimmers: heat haze off its grille, now and then a tick of the coil; seething, soul-blue sparks. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        HeatLevel heat = state.getValue(HEAT);
        if (!heat.isAtLeast(HeatLevel.KINDLED) || random.nextInt(3) != 0) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6, z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        boolean seething = heat == HeatLevel.SEETHING;
        level.addParticle(seething ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, x, pos.getY() + 1.02, z, 0, 0.01, 0);
        if (random.nextInt(6) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE,
                    SoundSource.BLOCKS, 0.4f, seething ? 1.4f : 0.9f, false);
        }
    }
}
