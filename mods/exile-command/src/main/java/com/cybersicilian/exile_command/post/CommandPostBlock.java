package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The command post: a map table. Used where its rules hold, it opens the tactical view. */
public final class CommandPostBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 11, 0, 16, 14, 16),
            Block.box(1, 0, 1, 3, 11, 3), Block.box(13, 0, 1, 15, 11, 3),
            Block.box(1, 0, 13, 3, 11, 15), Block.box(13, 0, 13, 15, 11, 15));

    public CommandPostBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.PASS;
        Optional<Component> problem = PostRules.problem(server, pos);
        if (problem.isPresent()) {
            Cue.no(sp, pos, Why.PLACE);
            return InteractionResult.CONSUME;
        }
        Sessions.open(sp, pos);
        return InteractionResult.CONSUME;
    }
}
