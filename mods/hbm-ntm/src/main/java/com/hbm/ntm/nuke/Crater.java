package com.hbm.ntm.nuke;

import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.api.StrikeGuard;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * One crater in progress (docs/plans/hbm-port.md § 2.2; upstream {@code ExplosionNukeRayBatched}). Rays go out from the
 * centre, evenly spread over a sphere, each spending a budget on block resistance and stopping at the device's radius,
 * at an unbreakable block or at shielded ground ({@link StrikeGuard}); the blocks they cross are gathered by chunk.
 * Then the blocks go chunk by chunk with no drops and no neighbour cascades, a scorch ring is laid to 1.5 radii, and
 * fallout settles on every chunk to three radii ({@link ContaminationSink.Kind#FALLOUT}). Every phase works in slices
 * so {@link Craters} keeps it inside its tick budget. Rays are deterministic, so a crater restarted after a server
 * restart retraces the same shape (removed blocks are air and cost nothing).
 */
final class Crater {
    /** A ray may cross this much block resistance per block of radius (stone is 6, so stone gives way to the radius). */
    static final double RESISTANCE_PER_BLOCK = 6.5;
    /** Contamination units at ground zero before falloff. */
    static final double FALLOUT_AT_ZERO = 400;

    enum Phase { RAYS, CARVE, SCORCH, FALLOUT, DONE }

    final BlockPos centre;
    final NukeKind kind;
    final @Nullable UUID owner;
    /** Crater radius in blocks: the device's, or a test's smaller one. */
    final int radius;
    private final int rays;
    private Phase phase = Phase.RAYS;
    private int nextRay;
    private final Long2ObjectLinkedOpenHashMap<LongArrayList> byChunk = new Long2ObjectLinkedOpenHashMap<>();
    private final LongOpenHashSet queued = new LongOpenHashSet();
    private int scorchX, scorchZ;
    private int falloutX, falloutZ;

    Crater(BlockPos centre, NukeKind kind, @Nullable UUID owner, int radius) {
        this.centre = centre.immutable();
        this.kind = kind;
        this.owner = owner;
        this.radius = radius;
        this.rays = Math.max(64, (int) (4 * Math.PI * radius * radius * 2));
        int reach = (int) Math.ceil(radius * 1.5);
        this.scorchX = this.scorchZ = -reach;
        int fall = chunks(radius * 3);
        this.falloutX = this.falloutZ = -fall;
    }

    Phase phase() { return phase; }

    private static int chunks(double blocks) { return (int) Math.ceil(blocks / 16.0); }

    /** Works until {@code deadline} ({@link System#nanoTime}); true when the crater is finished. */
    boolean work(ServerLevel level, long deadline) {
        while (phase != Phase.DONE && System.nanoTime() < deadline) {
            switch (phase) {
                case RAYS -> { if (!castSome(level, deadline)) phase = Phase.CARVE; }
                case CARVE -> { if (!carveChunk(level)) phase = Phase.SCORCH; }
                case SCORCH -> { if (!scorchRow(level)) phase = Phase.FALLOUT; }
                case FALLOUT -> { if (!falloutRow(level)) phase = Phase.DONE; }
                default -> { }
            }
        }
        return phase == Phase.DONE;
    }

    /** The {@code i}th of {@code n} directions on a Fibonacci sphere. */
    static double[] direction(int i, int n) {
        double y = 1 - 2 * (i + 0.5) / n;
        double r = Math.sqrt(Math.max(0, 1 - y * y));
        double phi = i * Math.PI * (3 - Math.sqrt(5));
        return new double[] {Math.cos(phi) * r, y, Math.sin(phi) * r};
    }

    private boolean castSome(ServerLevel level, long deadline) {
        StrikeGuard guard = StrikeGuard.get();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (nextRay < rays) {
            double[] d = direction(nextRay++, rays);
            double budget = radius * RESISTANCE_PER_BLOCK;
            for (double t = 0; t <= radius; t += 0.5) {
                p.set(centre.getX() + 0.5 + d[0] * t, centre.getY() + 0.5 + d[1] * t, centre.getZ() + 0.5 + d[2] * t);
                if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) break;
                long key = p.asLong();
                if (queued.contains(key)) continue;
                BlockState state = level.getBlockState(p);
                if (state.isAir()) continue;
                if (state.getDestroySpeed(level, p) < 0 || guard.shields(level, p, owner)) break;
                budget -= state.getExplosionResistance(level, p, null);
                if (budget < 0) break;
                queued.add(key);
                byChunk.computeIfAbsent(ChunkPos.asLong(p), c -> new LongArrayList()).add(key);
            }
            if ((nextRay & 63) == 0 && System.nanoTime() >= deadline) return true;
        }
        return false;
    }

    /** Removes one chunk's gathered blocks: no drops, clients told, no neighbour updates. */
    private boolean carveChunk(ServerLevel level) {
        if (byChunk.isEmpty()) return false;
        LongArrayList blocks = byChunk.removeFirst();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < blocks.size(); i++) {
            p.set(blocks.getLong(i));
            if (level.isLoaded(p)) {
                level.removeBlockEntity(p);
                level.setBlock(p, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE, 0);
            }
        }
        return true;
    }

    /** One row (fixed x) of the ring from the radius to 1.5 radii: the surface chars, glasses and burns. */
    private boolean scorchRow(ServerLevel level) {
        int reach = (int) Math.ceil(radius * 1.5);
        if (scorchX > reach) return false;
        double r2 = (double) radius * radius, out2 = (double) reach * reach;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (scorchZ = -reach; scorchZ <= reach; scorchZ++) {
            double d2 = (double) scorchX * scorchX + (double) scorchZ * scorchZ;
            if (d2 < r2 * 0.81 || d2 > out2) continue;
            int x = centre.getX() + scorchX, z = centre.getZ() + scorchZ;
            p.set(x, 0, z);
            if (!level.isLoaded(p)) continue;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            p.setY(top);
            if (StrikeGuard.get().shields(level, p, owner)) continue;
            BlockState burnt = scorched(level.getBlockState(p));
            if (burnt != null) level.setBlock(p, burnt, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE, 0);
        }
        scorchX++;
        return true;
    }

    /** What the flash leaves of a surface block, or null to leave it. */
    static @Nullable BlockState scorched(BlockState s) {
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS)) return Blocks.AIR.defaultBlockState();
        if (s.is(BlockTags.LOGS)) return Blocks.BASALT.defaultBlockState();
        if (s.is(BlockTags.SAND)) return Blocks.GLASS.defaultBlockState();
        if (s.is(BlockTags.DIRT)) return Blocks.COARSE_DIRT.defaultBlockState();
        return null;
    }

    /** One row of chunks out to three radii: each gets fallout falling off with distance, cut where the guard shields. */
    private boolean falloutRow(ServerLevel level) {
        int reach = chunks(radius * 3);
        if (falloutX > reach) return false;
        ContaminationSink sink = ContaminationSink.get();
        StrikeGuard guard = StrikeGuard.get();
        double span = radius * 3.0;
        for (falloutZ = -reach; falloutZ <= reach; falloutZ++) {
            BlockPos at = centre.offset(falloutX * 16, 0, falloutZ * 16);
            double d = Math.sqrt(centre.distSqr(new BlockPos(at.getX(), centre.getY(), at.getZ())));
            if (d > span) continue;
            double fall = 1 - d / span;
            double amount = FALLOUT_AT_ZERO * kind.fallout * fall * fall * guard.falloutShare(level, at, owner);
            if (amount > 0) sink.contaminate(level, at, ContaminationSink.Kind.FALLOUT, amount);
        }
        falloutX++;
        return true;
    }
}
