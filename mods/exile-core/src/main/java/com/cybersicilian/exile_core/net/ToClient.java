package com.cybersicilian.exile_core.net;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends a play payload only to a player whose connection negotiated its channel. GameTest mock players
 * ({@code GameTestHelper.makeMockServerPlayerInLevel}) and FakePlayers have no negotiated channels, and NeoForge
 * throws ("Payload ... may not be sent to the client!") rather than drop the packet, which breaks login handlers and
 * per-tick syncs for them. Use this for anything sent on login, on tick, or to a player another mod may have made.
 */
public final class ToClient {
    private ToClient() {}

    /** True when the payload was sent; false when the player cannot receive it. */
    public static boolean send(ServerPlayer player, CustomPacketPayload payload) {
        if (!canReceive(player, payload.type())) return false;
        PacketDistributor.sendToPlayer(player, payload);
        return true;
    }

    public static boolean canReceive(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return !(player instanceof FakePlayer) && player.connection != null && player.connection.hasChannel(type);
    }
}
