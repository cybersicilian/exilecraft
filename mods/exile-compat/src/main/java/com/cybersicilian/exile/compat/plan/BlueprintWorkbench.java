package com.cybersicilian.exile.compat.plan;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A drafting station. The book belongs to the player, even after the bench is broken. */
public final class BlueprintWorkbench extends Block {
    public BlueprintWorkbench(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) PlanNetwork.open(server, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
