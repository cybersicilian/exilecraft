package com.cybersicilian.exile_core.mixin.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.Connection;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets vanilla's mock player take mods' payloads. {@code GameTestHelper.makeMockServerPlayerInLevel} joins over an
 * embedded connection that never negotiated NeoForge's channels, so the first payload any mod sends a joining player
 * throws "Payload ... may not be sent to the client!" and the test fails before it starts: Exile Core's ledger HUD
 * (#243), Iron's Spellbooks' config sync, and Moonlight's fluid sync, which failed 26 Frontier tests once Moonlight
 * loaded in dev runs (exile-frontier, 2026-12-13). The connection is set up as a fully compatible NeoForge client
 * before the join, as {@link com.cybersicilian.exile_core.api.MockPlayers#join} already does for its players.
 *
 * <p>The player is also logged out when its test ends, passed or failed. Vanilla never removes one, so a leaked
 * creative mock player stood in later tests' ground: within 48 blocks it played a Frontier boss's reveal and held the
 * boss, and it filled rooms that should have been empty (GameTest triage, 2026-12-14).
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

    @Inject(method = "makeMockServerPlayerInLevel", at = @At("RETURN"))
    private void exile$logOutAtTheEnd(CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer player = cir.getReturnValue();
        ((GameTestHelper) (Object) this).testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                leave();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                leave();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }

            private void leave() {
                if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) {
                    player.server.getPlayerList().remove(player);
                }
            }
        });
    }
}
