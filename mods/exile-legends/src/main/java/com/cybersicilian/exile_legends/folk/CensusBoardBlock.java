package com.cybersicilian.exile_legends.folk;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Census Board: use it in a town to stand the town up on it as a world board ({@link CensusBoard}, #2146), a face
 * for each resident with their work and what is on their mind, then the dead and who waits to move in.
 */
public class CensusBoardBlock extends Block {
    public CensusBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) CensusBoard.open(server, pos, sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
