package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.places.Discoveries;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Draconic Evolution's chaos islands as landmarks (#3293, design-calls-endgame-1211.md § 5): a shattered isle round a
 * chaos crystal, its Guardian asleep over it. DE grows them with a world feature, not a structure, so
 * {@link AdoptedLandmarks} (keyed by structure) never sees them; this finds the nearest one by DE's own grid
 * ({@code ChaosIslandFeature.getClosestSpawn}, read by name, so Wilderness needs no DE to compile) and, the first time a
 * player comes within {@link #REACH} blocks of its heart, names it in the Starwatch's voice, records it for the Ledger's
 * Places and the map, and announces it as every landmark is. Called from {@link LandmarkDiscovery#onPlayerTick}.
 */
final class ChaosIslands {
    /** How near the crystal counts as standing on the isle (DE clears about 150 blocks round it). */
    static final int REACH = 150;
    static final String KIND = "draconicevolution:chaos_island";
    static final List<String> TITLES = List.of("Shattered Isle of %s", "%s, the Keeper's Ring", "Broken Star of %s");

    private static Method closest;
    private static boolean looked;

    private ChaosIslands() {
    }

    static void tick(ServerPlayer player) {
        if (player.level().dimension() != Level.END) {
            return;
        }
        ChunkPos centre = closest(player.chunkPosition());
        if (centre == null) {
            return;
        }
        BlockPos heart = centre.getMiddleBlockPosition(player.getBlockY());
        double dx = heart.getX() - player.getX(), dz = heart.getZ() - player.getZ();
        if (dx * dx + dz * dz > REACH * REACH) {
            return;
        }
        String key = KIND + "@" + centre.toLong();
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        if (LandmarkDiscovery.found(all, key)) {
            return;
        }
        long seed = player.serverLevel().getSeed() ^ centre.toLong() * 0x9E3779B97F4A7C15L ^ KIND.hashCode();
        RandomSource rnd = RandomSource.create(seed);
        LandmarkNames.Culture culture = LandmarkNames.Culture.STARWATCH;
        String name = LandmarkNames.claim("landmark:" + key, String.format(TITLES.get(rnd.nextInt(TITLES.size())),
                LandmarkNames.name(culture, rnd)), culture, TITLES, seed);
        LandmarkDiscovery.record(player, all, key, name, KIND, heart);
        LandmarkDiscovery.announce(player, name, Discoveries.credit(player, key, "landmark", heart, Component.literal("Landmark")));
    }

    /** DE's nearest island centre to {@code here}, or null without DE (or if DE renamed it). */
    private static synchronized ChunkPos closest(ChunkPos here) {
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("draconicevolution")) {
                try {
                    closest = Class.forName("com.brandon3055.draconicevolution.world.ChaosIslandFeature")
                            .getMethod("getClosestSpawn", ChunkPos.class);
                } catch (ReflectiveOperationException | LinkageError absent) {
                    closest = null;
                }
            }
        }
        if (closest == null) {
            return null;
        }
        try {
            return (ChunkPos) closest.invoke(null, here);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return null;
        }
    }
}
