package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.part.Turned;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The town's charter (#1838): the sealed parchment on its stand, facing whoever set it down ({@link CharterItem} founds the town). */
public final class CharterBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CharterBlock> CODEC = simpleCodec(CharterBlock::new);
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(box(1, 0, 2, 15, 10, 14), box(0, 10, 1, 16, 14, 15)));

    public CharterBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer reader) {
            SettlementData.get(server.getServer()).townAt(server, pos).ifPresentOrElse(town -> {
                if (!TownBook.open(reader, town, TownBook.Tab.TOWN)) Cue.no(reader, pos, Why.MISSING);
            }, () -> Cue.no(reader, pos, Why.PLACE));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }
}
