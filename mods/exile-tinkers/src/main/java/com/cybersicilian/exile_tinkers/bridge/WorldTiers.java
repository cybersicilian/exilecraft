package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.leads.ActCard;
import com.cybersicilian.exile_core.leads.ExileLeads;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Apotheosis' world tier follows the player's act (#931; docs/progression/families/gear.md hook 7). Manual tier changes
 * are off in the pack's config, so this is the only thing that moves it: on login, and each time an act opens
 * ({@link ActCard#listen}). The bands are the ledger's ({@code mechanic:apotheosis:world_tiers}).
 */
public final class WorldTiers {
    private WorldTiers() {
    }

    public static void register(IEventBus game) {
        ActCard.listen(WorldTiers::follow);
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) follow(player, ExileLeads.act(player));
        });
    }

    /** Haven acts 0-1, Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9-11. */
    public static WorldTier forAct(int act) {
        if (act <= 1) return WorldTier.HAVEN;
        if (act <= 3) return WorldTier.FRONTIER;
        if (act <= 5) return WorldTier.ASCENT;
        if (act <= 8) return WorldTier.SUMMIT;
        return WorldTier.PINNACLE;
    }

    static void follow(ServerPlayer player, int act) {
        WorldTier tier = forAct(act);
        if (WorldTier.getTier(player) != tier) WorldTier.setTier(player, tier);
    }
}
