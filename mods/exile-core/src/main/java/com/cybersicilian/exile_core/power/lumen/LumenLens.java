package com.cybersicilian.exile_core.power.lumen;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.power.lumen.client.LumenClient;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The Lumen Lens, Belt Mk3 (#2419, docs/plans/belt-power.md § Mk3, Act 9): a laser beam into it (Oritech's Enderic
 * Laser, through the fork's {@code BeamSinks} as {@link BeamCharge} hands it) makes a lumen out of its front, a channel of
 * solid light that carries items, creatures, fluids and gases up to 32 blocks, through glass, turned by Laser Mirrors.
 * Funnels, chutes, arms and pipes feed it on its four sides. The rules are exile-rules {@code belt/Lumen}; the block
 * entity is {@link LumenLensBlockEntity}. Placed, it faces the way the player looks: the lumen runs away from them.
 */
public final class LumenLens extends BaseEntityBlock {
    public static final MapCodec<LumenLens> CODEC = simpleCodec(LumenLens::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<LumenLens> BLOCK = BLOCKS.registerBlock("lumen_lens", LumenLens::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.5f, 6f).sound(SoundType.AMETHYST)
                    .requiresCorrectToolForDrops().lightLevel(s -> 7));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final Supplier<BlockEntityType<LumenLensBlockEntity>> BE = BLOCK_ENTITIES.register("lumen_lens",
            () -> BlockEntityType.Builder.of(LumenLensBlockEntity::new, BLOCK.get()).build(null));

    public LumenLens(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        BeamCharge.register();
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BE.get(), LumenLensBlockEntity::items);
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BE.get(), LumenLensBlockEntity::fluids);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER) e.accept(ITEM);
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> BeamCharge.registerSink(BLOCK.get(), LumenLens::beam)));
        if (FMLEnvironment.dist == Dist.CLIENT) LumenClient.init(modBus);
    }

    /** The beam on the lens: the lens takes its need of the shot, and notes it landed. */
    private static long beam(BlockEntity be, long fe) {
        if (!(be instanceof LumenLensBlockEntity lens) || be.getLevel() == null) return 0;
        return lens.take(fe, be.getLevel().getGameTime());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getNearestLookingDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, neighbor, from, moved);
        if (level.getBlockEntity(pos) instanceof LumenLensBlockEntity be) be.retrace();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof LumenLensBlockEntity be) {
            be.spill(level);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new LumenLensBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BE.get(), LumenLensBlockEntity::serverTick);
    }
}
