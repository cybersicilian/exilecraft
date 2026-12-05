package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile_core.crafting.LogStumps;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The first bench (Ian, 2026-12-02; docs/act0-first-hour.md): use a knife on the top of a log, not sneaking, and the
 * top is stripped: the log becomes that wood's crafting stump where it stands, its grid facing you ({@link LogStumps}).
 * Any carving knife does it ({@code #exile_tinkers:carving_knives}); a bare knapped blade is the first one, so the
 * first hour needs no crafting grid at all. A log still in its bark sheds a strip, as any stripping does
 * ({@link BarkStrips}); a log already stripped gives none.
 */
public final class StumpCut {
    private StumpCut() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack knife = event.getItemStack();
        if (event.getFace() != Direction.UP || player.isSecondaryUseActive() || !knife.is(Act0.CARVING_KNIVES)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState log = level.getBlockState(pos);
        Optional<String> wood = LogStumps.woodOf(log);
        if (wood.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer cutter)) {
            return;
        }
        BlockState bare = log.getToolModifiedState(new UseOnContext(level, player, event.getHand(), BarkStrips.axe(),
                event.getHitVec()) {}, ItemAbilities.AXE_STRIP, true);
        LogStumps.cut(server, pos, wood.get(), player.getDirection().getOpposite(), cutter);
        if (bare != null && bare != log) {
            Block.popResourceFromFace(server, pos, Direction.UP, new ItemStack(Act0.BARK_STRIP.get()));
        }
        WorkpieceBlock.wear(cutter, event.getHand(), knife);
    }
}
