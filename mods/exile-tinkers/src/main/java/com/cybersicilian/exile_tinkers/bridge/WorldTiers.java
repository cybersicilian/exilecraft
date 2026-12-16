package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.RingActs;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.progress.ActCard;
import com.cybersicilian.exile_core.progress.Acts;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.OptionalInt;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Apotheosis' world tier follows the player's act (#931; docs/progression/families/gear.md hook 7), held down to the
 * act of the place they stand in (Ian's Q2, 2026-12-16): the lower of the two, so a late player back in the Wake meets
 * the Wake's elites, and an early player who walks out to the Outlands meets their own act's, not the Outlands'. The
 * place's act is the first act of its ring ({@link RingActs}); where there is no ring (other layers, a world without
 * the ring layout) the player's act stands alone. Manual tier changes are off in the pack's config, so this is the
 * only thing that moves it: on login, each time an act opens ({@link ActCard#listen}) and every {@link #EVERY} ticks
 * as the player moves. The bands are the ledger's ({@code mechanic:apotheosis:world_tiers}).
 */
public final class WorldTiers {
    /** Ticks between place checks: a ring is thousands of blocks across, so every five seconds is plenty. */
    static final int EVERY = 100;

    private WorldTiers() {
    }

    public static void register(IEventBus game) {
        ActCard.listen(WorldTiers::follow);
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) follow(player, Acts.of(player));
        });
        game.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0) follow(player, Acts.of(player));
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

    /** The first act of the ring the player stands in; empty where there is no ring. */
    public static OptionalInt placeAct(ServerPlayer player) {
        return RingActs.firstAct(ExileServices.ring(player.serverLevel(), player.blockPosition()));
    }

    /** The tier for a player at {@code act}: that act's band, held down to the place's act. */
    public static WorldTier tierFor(ServerPlayer player, int act) {
        OptionalInt place = placeAct(player);
        return forAct(place.isPresent() ? Math.min(act, place.getAsInt()) : act);
    }

    static void follow(ServerPlayer player, int act) {
        WorldTier tier = tierFor(player, act);
        if (WorldTier.getTier(player) != tier) WorldTier.setTier(player, tier);
    }
}
