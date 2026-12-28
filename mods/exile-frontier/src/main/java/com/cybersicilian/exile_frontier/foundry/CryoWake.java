package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.HandOverPlace;
import com.cybersicilian.exile_core.character.SleeperWokeEvent;
import com.cybersicilian.exile_core.character.Sleepers;
import com.cybersicilian.exile_core.hints.ExileHints;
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
 * A character first wakes as Iteration 1. Death advances the count even with a bed or a shallow grave.
 * At world spawn the character prefers their recorded pod, borrows a free one or wakes in the aisle.
 * Each sleeper on an account has a separate record keyed by {@link Characters#id}.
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
            CryoData cryo = CryoData.get(player.getServer());
            if (cryo.iteration(Characters.id(player)) == 0) {
                wake(player);
            } else {
                WakePlacement.rejoin(player, cryo.pods());
                recordWake(player);
            }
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
     * Hand-over in the Wake Hall gives a new character the first wake scene. Kept sleepers return without
     * advancing their Iteration.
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

    /** A wake advances the Iteration even when every door is in use. */
    static void wake(ServerPlayer player) {
        arrive(player, true);
    }

    /** Recall and character hand-over use the same landing rules without counting a death. */
    public static boolean recall(ServerPlayer player) {
        return arrive(player, false);
    }

    private static boolean arrive(ServerPlayer player, boolean advance) {
        MinecraftServer server = player.getServer();
        CryoData cryo = CryoData.get(server);
        var id = Characters.id(player);
        CryoData.Pod home = cryo.podFor(id);
        if (home == null) return false; // No Wake Hall in this world. Keep vanilla placement.
        ServerLevel overworld = server.overworld();
        CryopodBlockEntity be = WakePlacement.freePod(overworld, player, home, cryo.pods());
        boolean landed = be != null || WakePlacement.land(overworld, player, home);
        if (!landed && !advance) return false;
        int iteration = advance ? cryo.nextIteration(id) : Math.max(1, cryo.iteration(id));
        if (be != null) {
            be.wake(player, iteration, advance && iteration > 1);
        } else if (!landed) {
            ExileFrontier.LOG.warn("No safe Wake Hall floor for {}, keeping their existing position", id);
        }
        if (!advance) return true;
        cryo.named(id, Characters.name(player));
        // Without a cycling block entity there is no end-of-cycle callback to grant the hints and credit.
        if (be == null) ExileHints.fire(player, "exile_frontier:wake", String.valueOf(iteration));
        else recordWake(player);
        if (!landed) return false;
        ExileFrontier.LOG.info("{} wakes at {} as Iteration {}", player.getGameProfile().getName(),
                player.blockPosition(), iteration);
        if (iteration == 1) {
            // The camera tour follows the wall even when the sleeper is standing in the aisle.
            BlockPos at = be == null ? home.at() : be.getBlockPos();
            var out = be == null ? home.out() : be.facing();
            Scenes.play(WAKE_SCENE, Scenes.Anchor.at(new Vec3(at.getX() + 0.5, at.getY() + 0.07, at.getZ() + 0.5),
                    out.toYRot()), List.of(player), null);
            CaretakerEntity.attend(overworld, at, out, player);
        } else {
            ExileMusic.sting(player, ExileMusic.track("F03"));
        }
        return true;
    }

    /** Their line in the credits (#1257): the Iteration their pod counts, once they have woken. */
    public static java.util.List<net.minecraft.network.chat.Component> credit(ServerPlayer player) {
        int n = CryoData.get(player.getServer()).iteration(Characters.id(player));
        return n <= 0 ? java.util.List.of()
                : java.util.List.of(net.minecraft.network.chat.Component.translatable("exile_frontier.credits.iteration", n));
    }
}
