package net.vansen.fastserverpings;

import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;
import net.vansen.fastserverpings.pipeline.FastPing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One server-list entry's ping: shows a fresh cached result at once (stale-while-revalidate), shares an in-flight
 * ping between entries of the same address, and fills the entry in from the status before the pong arrives.
 */
public final class ServerListPing {
    private static final long CACHE_TTL_MS = 15_000;
    private static final int ATTEMPTS = 3;
    private static final Component CANT_CONNECT = Component.translatable("multiplayer.status.cannot_connect").withColor(-65536);
    private static final Component RETRYING = Component.literal("Failed to ping server, retrying...").withStyle(ChatFormatting.YELLOW);

    private record Cached(FastPing.Status status, long atMs) {}

    private static final ConcurrentHashMap<String, Cached> CACHE = new ConcurrentHashMap<>();
    /** Pings in flight by address, so spamming Refresh neither duplicates pings nor trips rate limits. */
    private static final ConcurrentHashMap<String, CompletableFuture<FastPing.Status>> ACTIVE = new ConcurrentHashMap<>();

    private ServerListPing() {}

    public static void ping(ServerData entry, Runnable serverListUpdater, Runnable stateUpdater) {
        String key = entry.ip;
        Cached cached = CACHE.get(key);
        if (cached != null && System.currentTimeMillis() - cached.atMs() < CACHE_TTL_MS) {
            apply(entry, cached.status().status(), serverListUpdater);
            entry.ping = cached.status().ping();
        } else {
            entry.motd = Component.translatable("multiplayer.status.pinging");
            entry.ping = -1;
            entry.playerList = List.of();
        }

        CompletableFuture<FastPing.Status> ping;
        try {
            ServerAddress address = ServerAddress.parseString(key);
            ping = ACTIVE.computeIfAbsent(key, k -> FastPing.pingWithRetry(address, ATTEMPTS,
                    early -> { apply(entry, early, serverListUpdater); stateUpdater.run(); },
                    () -> { entry.motd = RETRYING; entry.ping = -1; }));
        } catch (RuntimeException e) {
            fail(entry);
            return;
        }
        ping.whenComplete((s, err) -> {
            ACTIVE.remove(key, ping);
            if (err != null) {
                fail(entry);
                return;
            }
            CACHE.put(key, new Cached(s, System.currentTimeMillis()));
            apply(entry, s.status(), serverListUpdater);
            entry.ping = s.ping();
            stateUpdater.run();
        });
    }

    private static void fail(ServerData entry) {
        entry.motd = CANT_CONNECT;
        entry.status = CommonComponents.EMPTY;
        entry.ping = -1;
    }

    /** Writes a status into the entry as vanilla's {@code handleStatusResponse} does. */
    private static void apply(ServerData entry, ServerStatus s, Runnable serverListUpdater) {
        entry.motd = s.description();
        s.version().ifPresentOrElse(v -> {
            entry.version = Component.literal(v.name());
            entry.protocol = v.protocol();
        }, () -> {
            entry.version = Component.translatable("multiplayer.status.old");
            entry.protocol = 0;
        });
        s.players().ifPresentOrElse(p -> {
            entry.status = ServerStatusPinger.formatPlayerCount(p.online(), p.max());
            entry.players = p;
            entry.playerList = playerList(p);
        }, () -> entry.status = Component.translatable("multiplayer.status.unknown").withStyle(ChatFormatting.DARK_GRAY));
        s.favicon().ifPresent(f -> {
            if (!Arrays.equals(f.iconBytes(), entry.getIconBytes())) {
                entry.setIconBytes(ServerData.validateIcon(f.iconBytes()));
                serverListUpdater.run();
            }
        });
    }

    private static List<Component> playerList(ServerStatus.Players p) {
        if (p.sample().isEmpty()) return List.of();
        List<Component> list = new ArrayList<>(p.sample().size() + 1);
        p.sample().forEach(profile -> list.add(Component.literal(profile.getName())));
        if (p.sample().size() < p.online()) {
            list.add(Component.translatable("multiplayer.status.and_more", p.online() - p.sample().size()));
        }
        return list;
    }
}
