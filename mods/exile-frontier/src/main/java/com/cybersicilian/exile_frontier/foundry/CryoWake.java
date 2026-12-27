package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.HandOverPlace;
import com.cybersicilian.exile_core.character.SleeperWokeEvent;
import com.cybersicilian.exile_core.character.Sleepers;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.progress.ProgressTriggers;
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
 * and on the pod's panel; one who rose from a shallow grave (the boon) counts the Iteration without the pod. The
 * cycle itself (hiss, frost, unseal, the door) is the pod's own: {@link CryopodBlockEntity}. Pods and Iterations belong to characters, not accounts (docs/characters.md): each of an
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
                && !Sleepers.awaitingCreation(player)) {
            if (CryoData.get(player.getServer()).iteration(Characters.id(player)) == 0) wake(player);
            else recordWake(player);
        }
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        // A shallow grave (the boon) gives the body back where it fell: the death still counts, but no pod opens.
        if (BoonVerbs.rose(player)) {
            CryoData.get(player.getServer()).nextIteration(Characters.id(player));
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

    /**
     * A sleeper hands over in the Wake Hall (docs/characters.md): a character just made wakes in its own pod, the first
     * wake's scene and all; a kept sleeper steps out of its pod as in a recall, with no new Iteration.
     */
    @SubscribeEvent
    public static void sleeperWoke(SleeperWokeEvent event) {
        ServerPlayer player = event.player();
        if (player.isSpectator()) {
            return;
        }
        if (CryoData.get(player.getServer()).iteration(event.character()) == 0) {
            wake(player);
        } else {
            recall(player);
        }
    }

    /** Sleepers hand over only at a pod in the Wake Hall, once the hall is built (Ian, 1 Dec 2026). */
    public static final HandOverPlace AT_POD = new HandOverPlace() {
        @Override
        public boolean active(MinecraftServer server) {
            return !CryoData.get(server).pods().isEmpty();
        }

        @Override
        public boolean at(ServerPlayer player) {
            if (player.level() != player.getServer().overworld()) {
                return false;
            }
            for (CryoData.Pod pod : CryoData.get(player.getServer()).pods()) {
                if (pod.at().closerToCenterThan(player.position(), POD_REACH)) {
                    return true;
                }
            }
            return false;
        }
    };
    private static final double POD_REACH = 4.5;

    // The pod plays its narrative cue at the end. A disconnect during the scene must not lose credit.
    private static void recordWake(ServerPlayer player) {
        ProgressTriggers.hint(player, "exile_frontier:wake", ignored -> true, 1);
    }

    /** Moves the player on an Iteration and wakes them in their pod (or a free one, if theirs is mid-cycle). */
    static void wake(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        CryoData.Pod pod = cryo.podFor(Characters.id(player));
        if (pod == null) {
            ExileFrontier.LOG.warn("No wake for {}: no pods are on record (Wake Hall not built?)", player.getGameProfile().getName());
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
            ExileFrontier.LOG.warn("No wake for {}: no free cryopod at {} or any of the {} on record",
                    player.getGameProfile().getName(), pod.at(), cryo.pods().size());
            return;
        }
        int iteration = cryo.nextIteration(Characters.id(player));
        cryo.named(Characters.id(player), Characters.name(player)); // the Archive's ledger lists them (#3250)
        be.wake(player, iteration, iteration > 1);
        recordWake(player);
        ExileFrontier.LOG.info("{} wakes in the pod at {} as Iteration {}", player.getGameProfile().getName(), be.getBlockPos(), iteration);
        if (iteration == 1) {
            // The first wake is a scene (W1, docs/score-and-scenes.md): out of the pod and down the row of eleven.
            BlockPos at = be.getBlockPos();
            Scenes.play(WAKE_SCENE, Scenes.Anchor.at(new Vec3(at.getX() + 0.5, at.getY() + 0.07, at.getZ() + 0.5),
                    be.facing().toYRot()), List.of(player), null);
            // The hall's old Caretaker limps over to meet them, and greets them as the scene hands over.
            CaretakerEntity.attend(overworld, at, be.facing(), player);
        } else {
            ExileMusic.sting(player, ExileMusic.track("F03"));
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
        be.wake(player, Math.max(1, cryo.iteration(Characters.id(player))), false);
        return true;
    }

    private static CryopodBlockEntity podAt(ServerLevel level, CryoData.Pod pod) {
        return level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be ? be : null;
    }

    /** Their line in the credits (#1257): the Iteration their pod counts, once they have woken. */
    public static java.util.List<net.minecraft.network.chat.Component> credit(ServerPlayer player) {
        int n = CryoData.get(player.getServer()).iteration(Characters.id(player));
        return n <= 0 ? java.util.List.of()
                : java.util.List.of(net.minecraft.network.chat.Component.translatable("exile_frontier.credits.iteration", n));
    }
}
