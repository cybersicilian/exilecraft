package io.github.stainlessstasis.manifold.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;

public class MessageUtil {
    public static void warnPlayer(Player player, String translationKey, Object... args) {
        player.displayClientMessage(
                Component.translatable(translationKey, args).withStyle(ChatFormatting.RED)
        , true);
    }

    public static void warnPlayer(BlockPlaceContext context, String translationKey, Object... args) {
        if (!context.getLevel().isClientSide() && context.getPlayer() != null) {
            context.getPlayer().displayClientMessage(
                    Component.translatable(translationKey, args).withStyle(ChatFormatting.RED)
            , true);
        }
    }
}
