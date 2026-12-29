package com.cybersicilian.exile_core.website.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.website.WebsiteCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Use the server's advertised command. Keep Minecraft's normal link preview and consent. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class WebsiteButton {
    private WebsiteButton() {}

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen pause) || !pause.showsPauseMenu()) return;
        var game = Minecraft.getInstance();
        var connection = game.getConnection();
        if (connection == null || connection.getCommands().getRoot().getChild(WebsiteCommand.NAME) == null) return;
        // Opposite the host's API Keys control. Leave /website available on crowded layouts.
        if (pause.children().stream().anyMatch(child -> child instanceof AbstractWidget w && w.visible
                && w.getX() < 88 && w.getY() < 28 && w.getRight() > 4 && w.getBottom() > 4)) return;
        event.addListener(Button.builder(Component.literal("Website ↗"), button -> {
            if (game.getConnection() != connection) return;
            game.setScreen(new ChatScreen(""));
            connection.sendCommand(WebsiteCommand.NAME);
        }).bounds(6, 6, 80, 20).tooltip(Tooltip.create(
                Component.literal("Get a private Minecraft sign-in link in chat."))).build());
    }
}
