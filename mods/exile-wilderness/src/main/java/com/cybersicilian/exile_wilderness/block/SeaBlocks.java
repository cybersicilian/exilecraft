package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.block.reef.ReefGrowthBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.Nullable;

/**
 * The sea and coast biomes' own blocks (docs/biome-expansion.md § 3c, #1667): black sand (#3351), glasswort (#3350),
 * giant kelp (#3348), manganese nodules and sargassum (#3349). Shares {@link WildBlocks}' registers;
 * {@link #bootstrap()} loads the class before the registers fire.
 */
public final class SeaBlocks {
    /**
     * Black Sand Coast (#3351): volcanic sand washed for iron sand ({@code chemlib:iron_oxide_dust}), smelted in the
     * bloomery as a second road to iron.
     */
    public static final DeferredBlock<ColoredFallingBlock> BLACK_SAND = WildBlocks.BLOCKS.register("black_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFF1E2024),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.SAND).mapColor(MapColor.COLOR_BLACK).sound(SoundType.SAND)));

    /**
     * Salt Marsh (#3350): coastal halophyte succulent leached over heat at the Chemist's lab for soda ash
     * ({@code chemlib:sodium_carbonate_dust}), a flux for the glass batch beside potash.
     */
    public static final DeferredBlock<GlasswortBlock> GLASSWORT = WildBlocks.BLOCKS.register("glasswort",
            () -> new GlasswortBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission()
                    .instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY)));

    /**
     * Kelp Forest (#3348): stalks standing from the rocky floor to the surface; dried in furnace, smoker or campfire into
     * dried kelp for the Chemist's iodine leach ({@code exile_core:lab/iodine}).
     */
    public static final DeferredBlock<GiantKelpBlock> GIANT_KELP = WildBlocks.BLOCKS.register("giant_kelp",
            () -> new GiantKelpBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WATER).noCollission()
                    .instabreak().sound(SoundType.WET_GRASS).pushReaction(PushReaction.DESTROY)));

    /**
     * Trench (#3349): deep-sea polymetallic nodule yielding {@code chemlib:manganese_oxide_dust} for purple stained
     * glass.
     */
    public static final DeferredBlock<ReefGrowthBlock> MANGANESE_NODULE = WildBlocks.BLOCKS.register("manganese_nodule",
            () -> new ReefGrowthBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).noCollission()
                    .strength(0.8F).sound(SoundType.DEEPSLATE).pushReaction(PushReaction.DESTROY)));

    /**
     * Sargasso (#3349): floating brown weed mat resting on still ocean water, placeable on water and compostable.
     */
    public static final DeferredBlock<WaterlilyBlock> SARGASSUM = WildBlocks.BLOCKS.register("sargassum",
            () -> new WaterlilyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission()
                    .instabreak().sound(SoundType.WET_GRASS).pushReaction(PushReaction.DESTROY)));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(BLACK_SAND);
        WildBlocks.ITEMS.registerSimpleBlockItem(GLASSWORT);
        WildBlocks.ITEMS.registerSimpleBlockItem(GIANT_KELP);
        WildBlocks.ITEMS.registerSimpleBlockItem(MANGANESE_NODULE);
        WildBlocks.ITEMS.register("sargassum", () -> new PlaceOnWaterBlockItem(SARGASSUM.get(), new Item.Properties()));
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private SeaBlocks() {
    }

    /** Salt-marsh succulent rooting on coastal mud, sand, black sand, clay or dirt (#3350). */
    public static final class GlasswortBlock extends BushBlock {
        public static final MapCodec<GlasswortBlock> CODEC = simpleCodec(GlasswortBlock::new);
        private static final VoxelShape SHAPE = box(3.0, 0.0, 3.0, 13.0, 12.0, 13.0);

        public GlasswortBlock(Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<GlasswortBlock> codec() {
            return CODEC;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                    || state.is(Blocks.MUD) || state.is(Blocks.CLAY) || state.is(BLACK_SAND.get());
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            Vec3 offset = state.getOffset(level, pos);
            return SHAPE.move(offset.x, offset.y, offset.z);
        }
    }

    /**
     * A giant kelp stalk: always full of water, like vanilla seagrass and kelp, so no bucket drains it dry. It stands on
     * a sturdy floor or on another stalk, and a cut stalk lets every stalk above it go, leaving their water.
     */
    public static final class GiantKelpBlock extends Block implements LiquidBlockContainer {
        private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);

        public GiantKelpBlock(Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
            return fluid.is(FluidTags.WATER) && fluid.getAmount() == 8 ? super.getStateForPlacement(context) : null;
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return Fluids.WATER.getSource(false);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockPos belowPos = pos.below();
            BlockState below = level.getBlockState(belowPos);
            return below.is(this) || below.isFaceSturdy(level, belowPos, Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            if (!canSurvive(state, level, pos)) {
                return Blocks.WATER.defaultBlockState();
            }
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        }

        @Override
        public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state,
                Fluid fluid) {
            return false;
        }

        @Override
        public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
            return false;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }
}
