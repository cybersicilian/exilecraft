package com.cybersicilian.exile_core.website.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.website.WebsiteCommand;
import com.cybersicilian.exile_core.website.WebsiteNet.Ready;
import com.cybersicilian.exile_core.website.WebsiteNet.Request;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class WebsiteButton {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Component LABEL = Component.literal("Website ↗");
    private static final Component HELP = Component.literal("Open the World Almanac signed in as your Minecraft player.");
    private static Pending pending;

    private WebsiteButton() {}

    private record Pending(PauseScreen screen, ClientPacketListener connection, Button button,
                           long deadline, String ticket, String proof) {
        boolean current() {
            var game = Minecraft.getInstance();
            return game.screen == screen && game.getConnection() == connection && Util.getMillis() < deadline;
        }

        @Override public String toString() { return "Website sign-in"; }
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen pause) || !pause.showsPauseMenu()) return;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(Request.TYPE) || !connection.hasChannel(Ready.TYPE)
                || connection.getCommands().getRoot().getChild(WebsiteCommand.NAME) == null) return;
        // Opposite the host's API Keys control. Leave /website available on crowded layouts.
        if (pause.children().stream().anyMatch(child -> child instanceof AbstractWidget w && w.visible
                && w.getX() < 88 && w.getY() < 28 && w.getRight() > 4 && w.getBottom() > 4)) return;
        pending = null;
        event.addListener(Button.builder(LABEL, button -> {
            if (Minecraft.getInstance().getConnection() != connection || pending != null) return;
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String ticket = HexFormat.of().formatHex(bytes);
            pending = new Pending(pause, connection, button, Util.getMillis() + 12000, ticket, proof(ticket));
            button.setTooltip(Tooltip.create(HELP));
            button.active = false;
            button.setMessage(Component.literal("Opening…"));
            PacketDistributor.sendToServer(new Request(pending.proof));
        }).bounds(6, 6, 80, 20).tooltip(Tooltip.create(HELP)).build());
    }

    static String proof(String ticket) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(ticket.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (pending != null && !pending.current()) finish(false);
    }

    public static void receive(Ready reply) {
        if (pending != null && pending.proof.equals(reply.proof())) finish(reply.accepted() && pending.current());
    }

    private static void finish(boolean open) {
        Pending click = pending;
        pending = null;
        click.button.active = true;
        click.button.setMessage(open ? LABEL : Component.literal("Retry ↗"));
        if (open) {
            // The server cannot supply a URL or initiate a launch independently.
            Util.getPlatform().openUri(URI.create(WebsiteCommand.SITE + "/world#play=" + click.ticket));
        } else {
            click.button.setTooltip(Tooltip.create(Component.literal("Wait a few seconds and retry, or use /website in chat.")));
        }
    }
}
