package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The corner post's view of its stockpile (empty hand on a corner post), and taking from it: a kind with one on top
 * of the pile can be lifted off into your hands, one at a time or a stack; the blocks leave the world from the top.
 * The view never puts anything in: a stockpile is stocked by setting blocks or loose items down in it.
 */
public final class StockpileView {
    /** How close you must stand to the post to take through the view. */
    private static final double TAKE_REACH_SQR = 8 * 8;

    private StockpileView() {}

    static void use(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Stockpiles.Area area = StockpileData.get(level).byCorner(pos);
        if (area == null) {
            // a bare post: a ghost of cordage says what it is for (rope four posts into a rectangle)
            Cue.show(player, pos, Cue.of(StockpileRegistry.CORDAGE));
            return;
        }
        sendView(player, pos, area);
    }

    private static void sendView(ServerPlayer player, BlockPos post, Stockpiles.Area area) {
        ServerLevel level = player.serverLevel();
        ToClient.send(player, StockpileService.INSTANCE.view(player, post, area));
        com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:board", "tally", com.cybersicilian.exile_core.hints.HintTip.Where.of(level.getBlockState(post), post));
    }

    static void take(ServerPlayer player, StockpilePayloads.Take msg) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = msg.pos();
        if (player.isSpectator() || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > TAKE_REACH_SQR) return;
        Stockpiles.Area area = StockpileData.get(level).byCorner(pos);
        if (area == null) return;
        ItemStack got = StockpileService.INSTANCE.takeFromTop(level, area, msg.item(), msg.stack() ? Integer.MAX_VALUE : 1);
        if (got.isEmpty()) {
            Cue.no(player, pos, Why.EMPTY);   // none of it on top: it is buried under other piles
        } else {
            if (!player.getInventory().add(got) && !got.isEmpty()) player.drop(got, false);
            var desk = StockpileData.block(area.stakeA());
            if (level.hasChunkAt(desk) && level.getBlockEntity(desk) instanceof StorehouseControllerBlockEntity store
                    && store.isFormed())
                com.cybersicilian.exile_core.progress.OperatorCredit.award(player, StorehouseControllerBlockEntity.DEFINITION.toString());
            InventoryLock.evict(player);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3f, 1f);
        }
        sendView(player, pos, StockpileWatcher.recompute(level, area));
    }
}
