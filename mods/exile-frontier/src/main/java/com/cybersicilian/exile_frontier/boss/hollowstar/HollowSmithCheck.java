package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A smith checks what the wearer actually has, without opening or consuming anything. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class HollowSmithCheck {
    private static final String KEY = "exile_frontier.hollow_check.";
    private HollowSmithCheck() {}

    @SubscribeEvent
    public static void inspect(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()
                || player.isSpectator() || !event.getLevel().getBlockState(event.getPos()).is(Blocks.SMITHING_TABLE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer serverPlayer) {
            var protection = HollowGear.protection(serverPlayer);
            Cue.read(serverPlayer, List.of(Component.translatable(KEY + "title"),
                    line("draw", protection.draw()), line("heat", protection.heat()),
                    line("arc", protection.arc()), line("glare", protection.glare())));
        }
    }

    private static Component line(String threat, boolean protectedAgainst) {
        return Component.translatable(KEY + threat + (protectedAgainst ? ".yes" : ".no"));
    }
}
