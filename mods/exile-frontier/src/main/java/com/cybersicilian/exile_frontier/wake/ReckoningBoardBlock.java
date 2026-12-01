package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The Reckoning Board in the Wake Hall's wall, across the door from the Resonance panel: the Archon's tally of the
 * war plan, a deepslate tablet carved as a dial with ten Resonance studs round a copper boss, one per act, act 1 at
 * the top and on clockwise. An act's stud glows faintly once one of its bosses has fallen and burns full when all of
 * them have, so a glance across the hall says how far the group has come. Use it to read the tablet's engraving: each rung's boss by name once it has fallen or is the next to face, the rest still
 * dark ({@link BossLadder}). Part of the hall: unbreakable.
 */
public class ReckoningBoardBlock extends BaseEntityBlock {
    public static final MapCodec<ReckoningBoardBlock> CODEC = simpleCodec(ReckoningBoardBlock::new);
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING =
            HorizontalDirectionalBlock.FACING;

    /** Set by the client init: opens the board's screen. Server code never calls it. */
    public static volatile Consumer<ReckoningBoardBlockEntity> openScreen = b -> {
    };

    public ReckoningBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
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
        return new ReckoningBoardBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, FrontierRegistries.RECKONING_BOARD_ENTITY.get(), ReckoningBoardBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof ReckoningBoardBlockEntity board) {
                openScreen.accept(board);
            }
            return InteractionResult.SUCCESS;
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.6F, 0.8F);
        return InteractionResult.CONSUME;
    }
}
