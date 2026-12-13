package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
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
 * A Seal winch (docs/bosses/11-ender-dragon.md § The haul): the artificers' harpoon and crank, four of them about the
 * End's portal. With an empty hand it fires its harpoon along your look; once its chain is on the dragon, holding it
 * turns the crank (let go when it roars). The fight keeps its reload, its chain and its hands ({@link DragonSeal});
 * with no dragon to haul it does nothing.
 */
public class SealWinchBlock extends Block {
    public SealWinchBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        DragonSeal fight = DragonSeal.ofWinch(server, pos);
        if (fight == null || !user.getMainHandItem().isEmpty()) {
            Cue.no(user, pos, fight == null ? Why.TIME : Why.PLACE);
            return InteractionResult.CONSUME;
        }
        fight.use(server, pos, user);
        return InteractionResult.CONSUME;
    }
}
