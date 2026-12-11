package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Foundry suite ({@code docs/music.md}): each level of the Sunken Foundry has its own piece, pushed as a Place
 * layer while you stand on it, and the Keeper's fight pushes B06 over it as a Boss layer, cut hard when it falls.
 * Once the Keeper has fallen its hall holds {@link ExileMusic#SILENCE} instead of S05: the hard cut lands in quiet, and
 * the hall's cooling ({@link KeepersHallCools}) is heard over nothing (#2832).
 * The levels come from what {@link FoundryData} recorded of the build ({@link FoundryBuilder#build}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class FoundryMusic {
    /** The Foundry's levels, each with its track; the Keeper's Hall after the Keeper's fall is silent. */
    enum Floor {
        WAKE_HALL("F02"), STAIR("S03"), KEEPER("S05"), COLD_HALL(null), PRISON("S06"), FORGE("S07"), DEEP("S08"),
        DESCENT("S09");

        final ResourceLocation track;

        Floor(String track) {
            this.track = track == null ? ExileMusic.SILENCE : ExileMusic.track(track);
        }
    }

    private static final String PLACE = "exile_frontier:foundry";
    private static final String FIGHT = "exile_frontier:foundry_keeper";
    private static final String KEEPER_TRACK = "B06";
    private static final int CHECK_TICKS = 20;
    /** How near a waking Keeper must be for its fight to be yours. */
    private static final double FIGHT_RANGE = 32;

    private static final Map<UUID, Floor> ON = new HashMap<>();
    private static final Set<UUID> FIGHTING = new HashSet<>();

    private FoundryMusic() {}

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || sp.tickCount % CHECK_TICKS != 0) {
            return;
        }
        FoundryData town = FoundryData.get(sp.server);
        boolean here = town.foundryBuilt() && sp.level().dimension() == Level.OVERWORLD;
        Floor floor = here ? floorAt(town, sp.serverLevel().getSharedSpawnPos().getY(), sp.blockPosition()) : null;
        if (floor == Floor.KEEPER && town.hasFlag(FoundryKeeperEntity.FLAG)) {
            floor = Floor.COLD_HALL; // the Keeper has fallen: its hall goes quiet as it cools
        }
        Floor was = floor == null ? ON.remove(sp.getUUID()) : ON.put(sp.getUUID(), floor);
        if (floor != was) {
            if (floor == null) {
                ExileMusic.pop(sp, MusicLayer.PLACE, PLACE);
            } else {
                ExileMusic.push(sp, MusicLayer.PLACE, PLACE, floor.track);
                // below the Wake Hall: the foundry_keeper/foundry node (#3228); subject the level reached
                if (floor != Floor.WAKE_HALL) com.cybersicilian.exile_core.hints.ExileHints.fire(sp,
                        "exile_frontier:foundry", floor.name().toLowerCase(java.util.Locale.ROOT));
            }
        }
        fight(sp, floor, floor == Floor.KEEPER ? keeper(sp) : null);
    }

    /**
     * Pushes the Keeper's fight while it is awake and after you. A hard stop when it falls (dying, or gone from its
     * hall while you are still in it); a fade when it cools or you leave.
     */
    private static void fight(ServerPlayer sp, Floor floor, FoundryKeeperEntity keeper) {
        boolean on = keeper != null && keeper.isAlive() && keeper.getTarget() != null;
        if (on && FIGHTING.add(sp.getUUID())) {
            ExileMusic.push(sp, MusicLayer.BOSS, FIGHT, ExileMusic.track(KEEPER_TRACK));
        } else if (!on && FIGHTING.remove(sp.getUUID())) {
            boolean fell = keeper != null ? keeper.isDeadOrDying() : floor == Floor.KEEPER;
            ExileMusic.pop(sp, MusicLayer.BOSS, FIGHT, fell ? 0 : -1);
        }
    }

    private static FoundryKeeperEntity keeper(ServerPlayer sp) {
        List<FoundryKeeperEntity> near = sp.serverLevel().getEntitiesOfClass(FoundryKeeperEntity.class,
                sp.getBoundingBox().inflate(FIGHT_RANGE));
        return near.isEmpty() ? null : near.get(0);
    }

    @SubscribeEvent
    static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
        ON.remove(e.getEntity().getUUID());
        FIGHTING.remove(e.getEntity().getUUID());
    }

    /**
     * The level at {@code p}, or null outside the Foundry. The heights follow {@link FoundryBuilder#build}: the Keeper's
     * Hall floor is one under the Keeper's post, the Archive 28 over it, the labyrinth's layers {@link
     * FoundryLabyrinth#LAYER} apart from 16 under it, and the Wake Hall stands on the surface the spawn is set on.
     */
    static Floor floorAt(FoundryData town, int spawnY, BlockPos p) {
        int x = Math.abs(p.getX()), z = Math.abs(p.getZ()), y = p.getY();
        BlockPos descent = town.descentPos();
        if (Math.max(Math.abs(p.getX() - descent.getX()), Math.abs(p.getZ() - descent.getZ())) <= 9
                && Math.abs(y - descent.getY()) <= 6) {
            return Floor.DESCENT;
        }
        int keeperFloor = town.keeperPos().getY() - 1;
        int keeperTop = keeperFloor + 13;
        if (y >= spawnY - 1) {
            return x <= WakeHall.R + 1 && z <= WakeHall.R + 1 && y <= spawnY + 12 ? Floor.WAKE_HALL : null;
        }
        if (y > keeperTop) {
            return x <= FoundryArchive.R + 2 && z <= FoundryArchive.R + 2 ? Floor.STAIR : null;
        }
        if (y >= keeperFloor - 1) {
            return x <= 15 && z <= 15 ? Floor.KEEPER : null;
        }
        if (y < town.foundryBottom() || x > FoundryLabyrinth.SPAN || z > FoundryLabyrinth.SPAN) {
            return null;
        }
        int entry = keeperFloor - 16; // FoundryLabyrinth.floorOf(0) for a maze topped 6 under the Keeper's floor
        int layers = Math.max(1, (entry - (town.foundryBottom() + 3)) / FoundryLabyrinth.LAYER + 1);
        int k = Math.max(0, Math.min(layers - 1, (entry + 7 - y) / FoundryLabyrinth.LAYER));
        // The themes FoundryBuilder#build gives its layers: the prison on top, the deep from the fourth down.
        return k == 0 ? Floor.PRISON : k >= 3 ? Floor.DEEP : Floor.FORGE;
    }
}
