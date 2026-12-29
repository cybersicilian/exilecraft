package com.cybersicilian.exile_core.website;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Only the online-mode host can vouch for a player. Never echo a link to a command source or an operator. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class WebsiteCommand {
    public static final String NAME = "website";
    private static final String SITE = "https://mc.iancaltabiano.com";
    private static final Map<ServerPlayer, Long> NEXT = new WeakHashMap<>();

    private WebsiteCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        String directory = System.getenv("CREDENTIALS_DIRECTORY");
        if (directory == null || !Files.isRegularFile(Path.of(directory, "website-issuer"))) return;
        event.getDispatcher().register(Commands.literal(NAME)
                .requires(source -> source.getServer().isDedicatedServer() && source.getServer().usesAuthentication()
                        && source.getEntity() instanceof ServerPlayer && !(source.getEntity() instanceof FakePlayer))
                .executes(context -> open(context.getSource().getPlayerOrException(), Path.of(directory, "website-issuer"))));
    }

    private static int open(ServerPlayer player, Path credential) {
        var server = player.getServer();
        var profile = player.getGameProfile();
        UUID id = profile.getId();
        String name = profile.getName();
        if (server == null || server.getPlayerList().getPlayer(id) != player) return 0;
        long now = Util.getMillis();
        if (now < NEXT.getOrDefault(player, 0L)) {
            player.sendSystemMessage(Component.literal("Wait a few seconds before requesting another link."));
            return 0;
        }
        NEXT.put(player, now + 10000);
        player.sendSystemMessage(Component.literal("Requesting a private website link…"));
        CompletableFuture.supplyAsync(() -> issue(credential, id, name), Util.ioPool())
                .whenCompleteAsync((ticket, error) -> {
                    if (server.getPlayerList().getPlayer(id) != player) return;
                    if (error != null || ticket == null) {
                        player.sendSystemMessage(Component.literal("Website unavailable. Try /website again in a moment."));
                        return;
                    }
                    var link = Component.literal("Open Website as " + name + " ↗")
                            .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, SITE + "/world#connect=" + ticket)));
                    player.sendSystemMessage(Component.empty().append(link).append("  Private link · 2 minutes · Don’t share it."));
                }, server);
        return 1;
    }

    private static String issue(Path credential, UUID id, String name) {
        try {
            String key = Files.readString(credential).strip();
            if (!key.matches("[A-Za-z0-9_-]{64}")) return null;
            JsonObject player = new JsonObject();
            player.addProperty("uuid", id.toString());
            player.addProperty("name", name);
            var request = HttpRequest.newBuilder(URI.create(SITE + "/v1/account/issue"))
                    .timeout(Duration.ofSeconds(7)).header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(player.toString())).build();
            try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
                    .followRedirects(HttpClient.Redirect.NEVER).build()) {
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200 && response.body().matches("[0-9a-f]{64}") ? response.body() : null;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException unavailable) {
            // No exception details, credentials or tickets in chat or server logs.
        }
        return null;
    }
}
