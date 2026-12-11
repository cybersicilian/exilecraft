package com.cybersicilian.exile_scp.glowbulb;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A picked glowbulb set down as a light (#1059): it glows without fuel and wilts, a stage about a day
 * ({@link GlowbulbRules#WILT_ONE_IN}), dimming from 14 to 3 and gone on the fourth day, so a home lit by glowbulbs
 * keeps a bed of the plants. It stands on any sturdy top face. Broken while fresh it gives the bulb back; once it has
 * wilted it gives nothing.
 */
public class GlowbulbBlock extends Block {
    public static final MapCodec<GlowbulbBlock> CODEC = simpleCodec(GlowbulbBlock::new);
    public static final IntegerProperty WILT = IntegerProperty.create("wilt", 0, 3);
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 7, 11);

    public GlowbulbBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(WILT, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WILT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(GlowbulbRules.WILT_ONE_IN) != 0) return;
        int wilt = state.getValue(WILT);
        if (wilt < 3) level.setBlock(pos, state.setValue(WILT, wilt + 1), Block.UPDATE_CLIENTS);
        else level.removeBlock(pos, false);
    }
}
