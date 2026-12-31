package com.cybersicilian.exile_core.api;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.character.Sleepers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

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

    /**
     * A survival player logged in to the test's level, standing at the level's spawn until moved. They wake as a made
     * character (a body in the creation pod takes no harm) without the 60 ticks of safety a joining player has (see
     * {@link #vulnerable}; standing outside the test's ticking chunks, they would never count those down), so a test
     * can hurt them at once.
     */
    public static ServerPlayer join(GameTestHelper helper, String name) {
        var server = helper.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(testConnection(), player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Sleepers.wakeUnmade(player);
        return vulnerable(player);
    }

    /** A fresh, payload-aware transport for a test player, including actors added directly to a level. */
    public static Connection testConnection() {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(new MockClientSink(), connection);
        NetworkRegistry.configureMockConnection(connection);
        return connection;
    }

    /**
     * Ends the 60 ticks of safety every joining player has. Until then {@code ServerPlayer.hurt} returns before any
     * damage event fires, so a test that a hit is refused passes on nothing and one that a hit lands fails (#1761).
     */
    public static ServerPlayer vulnerable(ServerPlayer player) {
        try {
            java.lang.reflect.Field field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            field.setAccessible(true);
            field.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ServerPlayer has no spawnInvulnerableTime field", e);
        }
        return player;
    }

    /** Logs the player out again (logout events fire, the player list drops them). */
    public static void leave(ServerPlayer player) {
        player.getServer().getPlayerList().remove(player);
    }

    /** Stands a player at {@code at} with {@code skill} at {@code level} and the given perk ids ("history.lecture"). */
    public static ServerPlayer trained(ServerPlayer player, BlockPos at, Skill skill, int level, String... perks) {
        player.moveTo(at.getCenter());
        ExileXp.of(player).progress().restoreXp(skill, XpCurve.xpForLevel(level));
        for (String perk : perks) ExileXp.of(player).progress().restorePerk(perk);
        return player;
    }

    /**
     * A tick after the players join (so their login has settled), runs {@code check}, which sets them up and returns
     * what went wrong or null; then logs them out and ends the test.
     */
    public static void check(GameTestHelper helper, List<ServerPlayer> players, Supplier<@Nullable String> check) {
        helper.runAfterDelay(1, () -> {
            String wrong;
            try {
                wrong = check.get();
            } finally {
                players.forEach(MockPlayers::leave);
            }
            if (wrong != null) helper.fail(wrong);
            else helper.succeed();
        });
    }
}
