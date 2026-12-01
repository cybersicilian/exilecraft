package com.cybersicilian.exile_core.world.update;

import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;

/**
 * A level's chunk scanner (the partial reads that ask what a stored chunk holds without loading it) that reports a
 * chunk {@link WorldUpdates} will regenerate as missing. Chunky asks it whether a chunk exists, so a pregen pass after
 * an update regenerates unused land ahead of players; structure checks ask it for stored structure starts, so they
 * plan from the new generation. While no update touches the level, scans go straight through.
 */
public final class RegenScanner implements ChunkScanAccess {
    private final ChunkScanAccess storage;
    private final WorldUpdates.MapLevel map;

    public RegenScanner(ChunkScanAccess storage, WorldUpdates.MapLevel map) {
        this.storage = storage;
        this.map = map;
    }

    @Override
    public CompletableFuture<Void> scanChunk(ChunkPos pos, StreamTagVisitor visitor) {
        ServerLevel level = map.exile$level();
        if (level == null || !WorldUpdates.active(level)) return storage.scanChunk(pos, visitor);
        CollectFields probe = WorldUpdates.probe();
        return storage.scanChunk(pos, probe).thenCompose(done ->
                probe.getResult() instanceof CompoundTag stored && !WorldUpdates.regenerates(level, stored)
                        ? storage.scanChunk(pos, visitor)
                        : CompletableFuture.completedFuture(null));
    }
}
