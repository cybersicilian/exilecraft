package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.CloudCover;
import com.cybersicilian.exile_wilderness.world.sky.DeckRules;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Where the overworld's mountains reach the cloud layer (docs/welkin.md, "The cloud layer"): every loaded chunk whose
 * ground stands at the layer's underside or higher. The layer is closed over them and round them
 * ({@link CloudCover#reach}). The set is the client's own, kept from chunk loads. Only ground counts: an island, a
 * skyland or a tower that reaches the layer closes no cloud round it.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DeckFootprint {
    private static final LongSet TALL = new LongOpenHashSet();
    private static LevelAccessor level;
    /** Bumped whenever the set changes, so the distances are worked out again. */
    private static int version;
    private static Distances cached;

    private DeckFootprint() {
    }

    /** Blocks from a point to the nearest chunk reaching the layer, worked out on a grid of chunks round a centre. */
    record Distances(int version, int centreX, int centreZ, int half, float[] chunks) {
        /** Never more than the true distance from (x, z) to the nearest block of a tall chunk; +inf if none is near. */
        float blocks(double x, double z) {
            // Distances are at chunk centres. Interpolate rather than stepping at each chunk boundary;
            // subtract a chunk diagonal to retain the conservative closure around a mountain.
            double gx = x / 16 - 0.5;
            double gz = z / 16 - 0.5;
            int i = (int) Math.floor(gx) - centreX + half;
            int j = (int) Math.floor(gz) - centreZ + half;
            int size = 2 * half + 1;
            if (i < 0 || j < 0 || i + 1 >= size || j + 1 >= size) {
                return Float.POSITIVE_INFINITY;
            }
            float a = chunks[i * size + j], b = chunks[(i + 1) * size + j];
            float c = chunks[i * size + j + 1], d = chunks[(i + 1) * size + j + 1];
            if (!Float.isFinite(a) || !Float.isFinite(b) || !Float.isFinite(c) || !Float.isFinite(d)) {
                return Float.POSITIVE_INFINITY;
            }
            double fx = gx - Math.floor(gx), fz = gz - Math.floor(gz);
            double near = (a * (1 - fx) + b * fx) * (1 - fz) + (c * (1 - fx) + d * fx) * fz;
            return Math.max(0f, CloudCover.blocksApart((float) near) - 23f);
        }
    }

    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide() || !isOverworld(event.getLevel())) {
            return;
        }
        follow(event.getLevel());
        if (reachesDeck(event.getChunk()) && TALL.add(event.getChunk().getPos().toLong())) {
            version++;
        }
    }

    @SubscribeEvent
    static void onUnload(ChunkEvent.Unload event) {
        long key = event.getChunk().getPos().toLong();
        if (event.getLevel().isClientSide() && event.getLevel() == level && TALL.remove(key)) {
            version++;
        }
    }

    /** Changes whenever the tall chunks do. */
    static int version() {
        follow(Minecraft.getInstance().level);
        return version;
    }

    /** The distances on a grid of {@code half} chunks each way round chunk (cx, cz); kept until anything changes. */
    static Distances distances(int cx, int cz, int half) {
        int now = version();
        Distances d = cached;
        if (d != null && d.version == now && d.centreX == cx && d.centreZ == cz && d.half == half) {
            return d;
        }
        int size = 2 * half + 1;
        boolean[] tall = new boolean[size * size];
        TALL.forEach((long key) -> {
            int i = ChunkPos.getX(key) - cx + half;
            int j = ChunkPos.getZ(key) - cz + half;
            if (i >= 0 && j >= 0 && i < size && j < size) {
                tall[i * size + j] = true;
            }
        });
        float[] out = new float[size * size];
        CloudCover.distances(tall, size, out);
        cached = new Distances(now, cx, cz, half, out);
        return cached;
    }

    private static void follow(LevelAccessor now) {
        if (now != level) {
            level = now;
            TALL.clear();
            cached = null;
            version++;
        }
    }

    private static boolean isOverworld(LevelAccessor accessor) {
        return accessor instanceof Level l && l.dimension() == Level.OVERWORLD;
    }

    /** Whether the chunk's ground stands at the layer's underside or higher: a column in 16 followed down. */
    private static boolean reachesDeck(ChunkAccess chunk) {
        int top = chunk.getHighestFilledSectionIndex();
        if (top < 0 || chunk.getSectionYFromSectionIndex(top) * 16 + 15 < Welkin.DECK_BASE) {
            return false;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 2; x < 16; x += 4) {
            for (int z = 2; z < 16; z += 4) {
                if (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) < Welkin.DECK_BASE) {
                    continue;
                }
                at.set(chunk.getPos().getBlockX(x), 0, chunk.getPos().getBlockZ(z));
                if (DeckRules.grounded(y -> chunk.getBlockState(at.setY(y)).isAir(), Welkin.DECK_BASE)) {
                    return true;
                }
            }
        }
        return false;
    }
}
