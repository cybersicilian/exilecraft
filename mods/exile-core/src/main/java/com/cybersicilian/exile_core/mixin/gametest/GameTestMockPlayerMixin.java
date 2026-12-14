package com.cybersicilian.exile_core.mixin.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Lets vanilla's mock player take mods' payloads. {@code GameTestHelper.makeMockServerPlayerInLevel} joins over an
 * embedded connection that never negotiated NeoForge's channels, so the first payload any mod sends a joining player
 * throws "Payload ... may not be sent to the client!" and the test fails before it starts: Exile Core's ledger HUD
 * (#243), Iron's Spellbooks' config sync, and Moonlight's fluid sync, which failed 26 Frontier tests once Moonlight
 * loaded in dev runs (exile-frontier, 2026-12-13). The connection is set up as a fully compatible NeoForge client
 * before the join, as {@link com.cybersicilian.exile_core.api.MockPlayers#join} already does for its players.
 */
@Mixin(GameTestHelper.class)
public abstract class GameTestMockPlayerMixin {
    @ModifyArg(method = "makeMockServerPlayerInLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;placeNewPlayer(Lnet/minecraft/network/Connection;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/network/CommonListenerCookie;)V"),
            index = 0)
    private Connection exile$negotiated(Connection connection) {
        NetworkRegistry.configureMockConnection(connection);
        return connection;
    }
}
