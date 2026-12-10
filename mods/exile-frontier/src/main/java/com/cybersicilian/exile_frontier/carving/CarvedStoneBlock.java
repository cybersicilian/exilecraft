package com.cybersicilian.exile_frontier.carving;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A fieldstone with words cut into its dressed face ({@link #FACING}): a cairn's epitaph, a marker. The letters are
 * drawn on the face by {@code client.CarvedStoneRenderer}, so they read as cut, not as a sign hung on the stone.
 * Placed by structures with {@link #place}; scenery, so it can't be broken. Gepetto's cairn is the first (#2270).
 */
public class CarvedStoneBlock extends BaseEntityBlock {
    public static final MapCodec<CarvedStoneBlock> CODEC = simpleCodec(CarvedStoneBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public CarvedStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    /** Sets a stone at {@code at}, its face to {@code facing}, cut with these lines. */
    public static void place(ServerLevel level, BlockPos at, Direction facing, List<Component> lines) {
        level.setBlock(at, FrontierRegistries.CARVED_STONE.get().defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof CarvedStoneBlockEntity stone) {
            stone.carve(lines);
        }
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarvedStoneBlockEntity(pos, state);
    }
}
