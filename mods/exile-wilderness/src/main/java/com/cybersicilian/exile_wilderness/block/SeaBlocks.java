package com.cybersicilian.exile_wilderness.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;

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

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(BLACK_SAND);
        WildBlocks.ITEMS.registerSimpleBlockItem(GLASSWORT);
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
}
