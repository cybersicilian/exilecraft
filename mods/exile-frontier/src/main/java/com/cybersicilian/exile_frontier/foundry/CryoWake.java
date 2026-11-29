package com.cybersicilian.exile_frontier.foundry;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The pack's opening, and every return after it. A player's first login puts them in their own sealed cryopod in
 * the Wake Hall on top of the Sunken Foundry, as Iteration 1. Every death moves them on an Iteration, and
 * respawning without a bed (at the world spawn) wakes them in their pod again, with the new number on the title
 * and on the pod's panel. The cycle itself (hiss, frost, unseal, the door) is the pod's own:
 * {@link CryopodBlockEntity}.
 */
public final class CryoWake {
    private CryoWake() {
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && CryoData.get(player.getServer()).iteration(player.getUUID()) == 0) {
            wake(player);
        }
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        // A bed or anchor takes you there instead; the pods are for the world spawn.
        if (player.getRespawnPosition() == null || player.level().dimension() != Level.OVERWORLD) {
            if (player.level().dimension() == Level.OVERWORLD) {
                wake(player);
            }
        } else {
            CryoData.get(player.getServer()).nextIteration(player.getUUID());
        }
    }

    /** Moves the player on an Iteration and wakes them in their pod (or a free one, if theirs is mid-cycle). */
    static void wake(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        CryoData.Pod pod = cryo.podFor(player.getUUID());
        if (pod == null) {
            return;
        }
        ServerLevel overworld = server.overworld();
        CryopodBlockEntity be = podAt(overworld, pod);
        if (be == null || be.busy()) {
            for (CryoData.Pod other : cryo.pods()) {
                CryopodBlockEntity o = podAt(overworld, other);
                if (o != null && !o.busy()) {
                    be = o;
                    break;
                }
            }
        }
        if (be == null) {
            return;
        }
        be.wake(player, cryo.nextIteration(player.getUUID()));
    }

    /**
     * Recall (the Recurrence's reward): steps the player back into their own pod at will, from anywhere. The same
     * wake cycle, but no new Iteration, since nobody died. False if there's no free pod to take them.
     */
    public static boolean recall(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        CryoData.Pod pod = cryo.podFor(player.getUUID());
        if (pod == null) {
            return false;
        }
        CryopodBlockEntity be = podAt(server.overworld(), pod);
        if (be == null || be.busy()) {
            return false;
        }
        be.wake(player, Math.max(1, cryo.iteration(player.getUUID())));
        return true;
    }

    private static CryopodBlockEntity podAt(ServerLevel level, CryoData.Pod pod) {
        return level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be ? be : null;
    }
}
