package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.SeamBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A layer's floor refuses the wrong pick outright (Ian's Q4, 2026-12-16). The seams took the layer's pick only for
 * drops ({@code requiresCorrectToolForDrops}), so the wrong pick, or a hand, still wore through them slowly, and a
 * player could dig down past the layer's act. Now a seam doesn't give at all to a tool that can't harvest it: the break
 * speed is nothing, a break that gets through anyway is cancelled, and the player gets the wrong-tool mark. The tool
 * test is the game's own ({@link Player#hasCorrectToolForDrops}), so the block tags (and Exile Tinkers' tier-8 heads,
 * which answer the harvest check) still set the line. Creative players are let through.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class SeamRefusal {
    private SeamRefusal() {
    }

    static boolean seam(BlockState state) {
        return state.is(SeamBlocks.HIVE_SEAM.get()) || state.is(SeamBlocks.MANTLE_SEAM.get()) || state.is(SeamBlocks.CORE_SEAM.get());
    }

    /** True when this player may wear through this seam: creative, or holding a pick that harvests it. */
    public static boolean mayDig(Player player, BlockState state) {
        return !seam(state) || player.isCreative() || player.hasCorrectToolForDrops(state);
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!mayDig(event.getEntity(), event.getState())) event.setNewSpeed(0.0F);
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (mayDig(event.getPlayer(), event.getState())) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer player) Cue.no(player, event.getPos(), Why.WRONG_TOOL);
    }
}
