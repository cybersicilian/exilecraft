package io.github.stainlessstasis.manifold.factory;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/** Which chunks are loaded this tick, asked once per chunk: the factory clock's live-or-measured test. */
final class LoadedChunks {
    private final Map<ResourceKey<Level>, Long2BooleanOpenHashMap> cache = new HashMap<>();
    private MinecraftServer server;

    void reset(MinecraftServer server) {
        this.server = server;
        for (Long2BooleanOpenHashMap chunks : cache.values()) chunks.clear();
    }

    boolean isLoaded(GlobalPos pos) {
        Long2BooleanOpenHashMap chunks = cache.computeIfAbsent(pos.dimension(), unused -> new Long2BooleanOpenHashMap());
        long key = ChunkPos.asLong(pos.pos());
        if (chunks.containsKey(key)) return chunks.get(key);
        ServerLevel level = server.getLevel(pos.dimension());
        boolean loaded = level != null && level.getChunkSource().hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
        chunks.put(key, loaded);
        return loaded;
    }
}
