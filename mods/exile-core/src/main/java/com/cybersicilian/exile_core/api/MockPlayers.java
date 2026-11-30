package com.cybersicilian.exile_core.api;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Logged-in server players for GameTests, for any pack mod (#243).
 *
 * <p>Vanilla's {@code GameTestHelper.makeMockServerPlayerInLevel()} joins over an embedded connection that never
 * negotiated NeoForge channels, so the first mod payload a login handler sends ({@code exile_core:ledger_hud}, then
 * attachment sync) throws "Payload ... may not be sent to the client!". These players join the same way but over a
 * connection set up as a fully compatible NeoForge client ({@link NetworkRegistry#configureMockConnection}), so they
 * are listed in the player list, fire login events and take every payload. Unlike a FakePlayer they are real
 * {@link ServerPlayer}s in {@code PlayerList.players}, so rules that read listed players see them.
 *
 * <p>Call {@link #leave} when the test ends: a player left in the list outlives the test.
 */
public final class MockPlayers {
    private MockPlayers() {
    }

    /** A survival player logged in to the test's level, standing at the level's spawn until moved. */
    public static ServerPlayer join(GameTestHelper helper, String name) {
        var server = helper.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** Logs the player out again (logout events fire, the player list drops them). */
    public static void leave(ServerPlayer player) {
        player.getServer().getPlayerList().remove(player);
    }
}
