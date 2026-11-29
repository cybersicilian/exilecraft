package com.cybersicilian.exile_legends.folk;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The Census Board: right-click it in a town to read who lives there, their work, and what is on their mind. */
public class CensusBoardBlock extends Block {
    public CensusBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) FolkHooks.showCensus(player, server, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
