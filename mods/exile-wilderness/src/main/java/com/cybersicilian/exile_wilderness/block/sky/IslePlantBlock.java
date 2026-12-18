package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What the Welkin's three island plants share (docs/sky-life.md, "Each isle's own plant"): each stands on soil
 * anywhere, so it can be carried home, but does what it is for only above the cloud sea ({@link #aloft}).
 * <ul>
 *   <li>{@link ParasolBloomBlock}: the Bloom Isle's flower, whose seed-parasols lift off on the air.</li>
 *   <li>{@link KitegrassBlock}: the Sky Isle's grass, leaning along its island's long axis.</li>
 *   <li>{@link MistreedBlock}: the Sky Fen's reed, which beads water out of the cloud.</li>
 * </ul>
 */
public abstract class IslePlantBlock extends Block {
    private final VoxelShape shape;

    protected IslePlantBlock(Properties properties, double height) {
        super(properties);
        shape = box(2.0, 0.0, 2.0, 14.0, height, 14.0);
    }

    /** Whether {@code pos} is in the Welkin: where these plants ripen, bead and seed. */
    public static boolean aloft(LevelReader level, BlockPos pos) {
        return level instanceof Level l && l.dimension() == Welkin.LEVEL;
    }

    /** Soil a plant of this kind roots in besides {@code #minecraft:dirt} (which holds grass, mud and moss). */
    protected boolean rootsIn(BlockState under) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.is(BlockTags.DIRT) || under.is(Blocks.FARMLAND) || rootsIn(under);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos,
                                     BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
