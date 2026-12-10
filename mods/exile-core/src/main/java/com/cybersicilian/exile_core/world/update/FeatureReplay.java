package com.cybersicilian.exile_core.world.update;

import com.cybersicilian.exile.rules.world.WorldUpdateLedger;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Replay;
import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Places a world update's new features into stale chunks that are kept ({@link WorldUpdates}): each loads into a
 * queue, and a few a tick, once the eight around them are loaded too (a feature may spill one chunk over, as in
 * generation), get each feature the ledger lists for them, placed as the {@code /place feature} command does with
 * the biome check (so a feature lands only in biomes whose biome modifiers carry it). The nine chunks are then saved
 * and sent again to players who see them (ores are written straight into sections, which sends nothing). Replays in
 * one tick share their resend: each column touched is sent once, after the tick's last replay (#3085), so a 2x2 batch
 * of neighbours costs 16 chunk packets, not 36.
 */
final class FeatureReplay {
    private static final int CHUNKS_PER_TICK = 4;
    /** Queue entries looked at per tick, so chunks waiting on neighbours never cost a long scan. */
    private static final int LOOKS_PER_TICK = 64;
    private static final Map<ResourceKey<Level>, LongLinkedOpenHashSet> QUEUE = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    private FeatureReplay() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel level && e.getChunk() instanceof LevelChunk chunk) queue(level, chunk);
        });
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) tick(level);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            QUEUE.clear();
            MISSING.clear();
        });
    }

    private static void queue(ServerLevel level, LevelChunk chunk) {
        if (!WorldUpdates.ledger().stale(WorldUpdates.dimension(level), WorldUpdates.epochOf(chunk))) return;
        QUEUE.computeIfAbsent(level.dimension(), k -> new LongLinkedOpenHashSet()).add(chunk.getPos().toLong());
    }

    private static void tick(ServerLevel level) {
        LongLinkedOpenHashSet queue = QUEUE.get(level.dimension());
        if (queue == null || queue.isEmpty()) return;
        int done = 0;
        LongLinkedOpenHashSet touched = new LongLinkedOpenHashSet();
        for (int looked = 0; looked < LOOKS_PER_TICK && done < CHUNKS_PER_TICK && !queue.isEmpty(); looked++) {
            long key = queue.removeFirstLong();
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue; // unloaded: queued again when it next loads
            if (!neighboursLoaded(level, chunk.getPos())) {
                queue.add(key); // to the back
                continue;
            }
            if (catchUp(level, chunk)) touch(touched, chunk.getPos());
            done++;
        }
        if (!touched.isEmpty()) refresh(level, touched);
    }

    /** Notes the nine columns a placement at {@code centre} can touch, in the order first met. */
    private static void touch(LongLinkedOpenHashSet touched, ChunkPos centre) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) touched.add(ChunkPos.asLong(centre.x + dx, centre.z + dz));
        }
    }

    private static boolean neighboursLoaded(ServerLevel level, ChunkPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (level.getChunkSource().getChunkNow(pos.x + dx, pos.z + dz) == null) return false;
            }
        }
        return true;
    }

    /** Places what the chunk missed, then stamps it current; true when anything was placed. */
    private static boolean catchUp(ServerLevel level, LevelChunk chunk) {
        WorldUpdateLedger ledger = WorldUpdates.ledger();
        List<Replay> replays = ledger.replays(WorldUpdates.dimension(level), WorldUpdates.stampOf(chunk, chunk.getInhabitedTime()));
        boolean placed = false;
        if (!replays.isEmpty()) {
            Registry<PlacedFeature> features = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
            ChunkPos pos = chunk.getPos();
            BlockPos origin = new BlockPos(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ());
            WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(RandomSupport.generateUniqueSeed()));
            long seed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());
            for (int i = 0; i < replays.size(); i++) {
                String id = replays.get(i).feature();
                PlacedFeature feature = features.get(ResourceLocation.parse(id));
                if (feature == null) {
                    if (MISSING.add(id)) ExileCore.LOGGER.warn("World updates: no placed feature {} to replay", id);
                    continue;
                }
                random.setFeatureSeed(seed, i, 0);
                try {
                    placed |= feature.placeWithBiomeCheck(level, level.getChunkSource().getGenerator(), random, origin);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.warn("World updates: replaying {} at {} failed", id, pos, ex);
                }
            }
        }
        chunk.setData(WorldUpdates.EPOCH.get(), ledger.latest());
        return placed;
    }

    /**
     * Saves the columns this tick's placements touched and sends each, once and in its final state, to players who
     * already have it.
     */
    private static void refresh(ServerLevel level, LongLinkedOpenHashSet columns) {
        for (LongIterator it = columns.iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue;
            chunk.setUnsaved(true);
            List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
            if (watching.isEmpty()) continue;
            var packet = new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);
            for (ServerPlayer player : watching) player.connection.send(packet);
        }
    }
}
