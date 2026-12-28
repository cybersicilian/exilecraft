package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Regions;
import com.cybersicilian.exile_wilderness.world.places.Discoveries;
import com.cybersicilian.exile_wilderness.world.places.Places;
import it.unimi.dsi.fastutil.longs.LongArrays;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The public atlas's derived Overworld edges. Rebuild from witnessed chunks on each start, so an old
 * survey cannot override current geography. Never request chunks or run geographic probes on the tick thread.
 */
final class AtlasBorders extends SavedData {
    private static final String FILE = "exile_legends_atlas_borders";
    private static final Factory<AtlasBorders> FACTORY = new Factory<>(AtlasBorders::new,
            (tag, registries) -> new AtlasBorders(), null);
    private static final int LIMIT = 4096; // same sorted prefix as server/world_atlas.py, before sharing with other layers
    private static final int BATCH = 32;
    private final Map<Long, List<TerritoryEdges.Edge>> traced = new HashMap<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private Set<Long> wanted = Set.of();
    private CompletableFuture<Set<Long>> choosing;
    private CompletableFuture<Map<Long, List<TerritoryEdges.Edge>>> tracing;
    private int count;
    private int retry;
    private Index lastIndex;
    private Map<String, Integer> rulers = Map.of();

    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (now % 5 != 0) return;
        AtlasBorders data = server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
        if (data.retry > now) return;
        try {
            data.update(server, now);
        } catch (CompletionException failure) {
            data.choosing = null;
            data.tracing = null;
            data.count = -1;
            data.retry = now + 1200;
            ExileLegends.LOG.warn("Atlas border survey failed, retrying in a minute", failure.getCause());
        }
    }

    private void update(MinecraftServer server, int now) {
        if (now % 100 == 0 && choosing == null) {
            long[] visits = Discoveries.surfaceVisitsSince(server, count);
            if (visits != null) {
                count = visits.length;
                choosing = CompletableFuture.supplyAsync(() -> prefix(visits), Places.work());
            }
        }
        if (choosing != null && choosing.isDone()) {
            wanted = choosing.join();
            choosing = null;
            if (traced.keySet().retainAll(wanted)) setDirty();
            queue.clear();
            for (long key : wanted) if (!traced.containsKey(key)) queue.add(key);
        }
        if (tracing != null && tracing.isDone()) {
            tracing.join().forEach((key, edges) -> {
                if (wanted.contains(key)) traced.put(key, edges);
            });
            tracing = null;
            setDirty();
        }
        if (tracing == null && !queue.isEmpty()) {
            var geography = Places.of(server.overworld());
            if (geography == null) return;
            Regions regions = geography.regions();
            long[] batch = new long[Math.min(BATCH, queue.size())];
            for (int i = 0; i < batch.length; i++) batch[i] = queue.remove();
            tracing = CompletableFuture.supplyAsync(() -> trace(batch, regions), Places.work());
        }
        if (now % 100 == 0 && count > 0) {
            Index index = RealmTrade.index(server).orElse(null);
            if (lastIndex != index) {
                rulers = owners(index);
                lastIndex = index;
                setDirty();
            }
        }
    }

    private static Set<Long> prefix(long[] visits) {
        LongArrays.quickSort(visits, (a, b) -> {
            int x = Integer.compare(ChunkPos.getX(a), ChunkPos.getX(b));
            return x != 0 ? x : Integer.compare(ChunkPos.getZ(a), ChunkPos.getZ(b));
        });
        Set<Long> result = new HashSet<>();
        for (int i = 0; i < Math.min(visits.length, LIMIT); i++) result.add(visits[i]);
        return result;
    }

    private static Map<Long, List<TerritoryEdges.Edge>> trace(long[] batch, Regions regions) {
        Map<Long, List<TerritoryEdges.Edge>> result = new HashMap<>();
        for (long key : batch) {
            int x = ChunkPos.getX(key) * 16, z = ChunkPos.getZ(key) * 16;
            result.put(key, TerritoryEdges.trace(x, z, regions::keyAt, Region.Key::id));
        }
        return result;
    }

    /** Match RealmMap.survey: the ruling house of the independent holding, not the local vassal. */
    private static Map<String, Integer> owners(Index index) {
        if (index == null) return Map.of();
        Map<String, Integer> result = new HashMap<>();
        for (Land land : index.w.lands()) {
            index.realmHouse(land.id()).ifPresent(house -> result.put(land.regionKey(), house.v()));
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag tiles = new ListTag();
        traced.forEach((key, edges) -> {
            if (edges.isEmpty()) return;
            CompoundTag tile = new CompoundTag();
            tile.putInt("x", ChunkPos.getX(key) * 16);
            tile.putInt("z", ChunkPos.getZ(key) * 16);
            tile.putIntArray("edges", TerritoryEdges.encode(edges, rulers));
            tiles.add(tile);
        });
        tag.put("tiles", tiles);
        return tag;
    }
}
