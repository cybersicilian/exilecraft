package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperWokeEvent;
import com.cybersicilian.exile_core.character.Sleepers;
import com.cybersicilian.exile_core.scene.Scenes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The pack's opening, and every return after it. A player's first login puts them in their own sealed cryopod in
 * the Wake Hall on top of the Sunken Foundry, as Iteration 1. Every death moves them on an Iteration, and
 * respawning without a bed (at the world spawn) wakes them in their pod again, with the new number on the title
 * and on the pod's panel. The cycle itself (hiss, frost, unseal, the door) is the pod's own:
 * {@link CryopodBlockEntity}. Pods and Iterations belong to characters, not accounts (docs/characters.md): each of an
 * account's sleepers has its own, keyed by {@link Characters#id}, and a newly made one wakes here as Iteration 1.
 */
public final class CryoWake {
    /** The first wake's scene: {@code data/exile_frontier/exile/scenes/wake.json}. */
    static final ResourceLocation WAKE_SCENE = ResourceLocation.fromNamespaceAndPath("exile_frontier", "wake");

    private CryoWake() {
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && CryoData.get(player.getServer()).iteration(Characters.id(player)) == 0
                && !Sleepers.awaitingCreation(player)) {   // a new account wakes once its creation screen is done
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
            CryoData.get(player.getServer()).nextIteration(Characters.id(player));
        }
    }

    /** A character just made (an account's first, or a new sleeper) wakes in its own pod, the first wake's scene and all. */
    @SubscribeEvent
    public static void sleeperWoke(SleeperWokeEvent event) {
        ServerPlayer player = event.player();
        if (event.fresh() && !player.isSpectator() && CryoData.get(player.getServer()).iteration(event.character()) == 0) {
            wake(player);
        }
    }

    /** Moves the player on an Iteration and wakes them in their pod (or a free one, if theirs is mid-cycle). */
    static void wake(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        CryoData.Pod pod = cryo.podFor(Characters.id(player));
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
        int iteration = cryo.nextIteration(Characters.id(player));
        be.wake(player, iteration);
        if (iteration == 1) {
            // The first wake is a scene (W1, docs/score-and-scenes.md): out of the pod and down the row of eleven.
            BlockPos at = be.getBlockPos();
            Scenes.play(WAKE_SCENE, Scenes.Anchor.at(new Vec3(at.getX() + 0.5, at.getY() + 0.07, at.getZ() + 0.5),
                    be.facing().toYRot()), List.of(player), null);
        }
    }

    /**
     * Recall (the Recurrence's reward): steps the player back into their own pod at will, from anywhere. The same
     * wake cycle, but no new Iteration, since nobody died. False if there's no free pod to take them.
     */
    public static boolean recall(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        CryoData.Pod pod = cryo.podFor(Characters.id(player));
        if (pod == null) {
            return false;
        }
        CryopodBlockEntity be = podAt(server.overworld(), pod);
        if (be == null || be.busy()) {
            return false;
        }
        be.wake(player, Math.max(1, cryo.iteration(Characters.id(player))));
        return true;
    }

    private static CryopodBlockEntity podAt(ServerLevel level, CryoData.Pod pod) {
        return level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be ? be : null;
    }
}
