package com.cybersicilian.exile_frontier.boss.tyrant;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The black sky of the Crown Charge (docs/bosses/18-arc-tyrant.md § The Crown Charge; #3453). The Tyrant's synced
 * flag ({@link ArcTyrantEntity#dark}) blacks the fog on each client ({@code client/TyrantSkyClient}); this half sends
 * the players in the fight a full storm of their own, so the sky dome itself goes to its darkest, and gives them the
 * world's real weather back when the charge ends. The world's weather is never changed.
 */
final class TyrantSky {
    private final Set<UUID> under = new HashSet<>();

    /** The charge runs: every player in the fight is under the black sky. */
    void black(List<Player> players) {
        for (Player p : players) {
            if (!(p instanceof ServerPlayer sp) || !under.add(sp.getUUID())) continue;
            sp.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 1.0F));
            sp.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 1.0F));
        }
    }

    /** The charge is over: each of them gets the level's own sky back. */
    void lift(ServerLevel level) {
        for (UUID id : under) {
            ServerPlayer sp = level.getServer().getPlayerList().getPlayer(id);
            if (sp == null || sp.level() != level) continue;
            sp.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1.0F)));
            sp.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1.0F)));
        }
        under.clear();
    }
}
