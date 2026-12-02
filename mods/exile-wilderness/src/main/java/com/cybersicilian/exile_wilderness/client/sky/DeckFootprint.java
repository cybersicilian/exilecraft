package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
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
 * Where the overworld's cloud banks stand (docs/welkin.md, "The cloud deck"): over every loaded chunk whose ground
 * reaches the deck, and {@link #MARGIN} chunks round it. Elsewhere the sky stays open. The set is the client's own,
 * kept from chunk loads. Only ground counts: an island, a skyland or a tower that reaches the deck gathers no cloud.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DeckFootprint {
    /** Chunks of cloud round each chunk that reaches the deck. */
    static final int MARGIN = 2;
    private static final LongSet TALL = new LongOpenHashSet();
    private static LevelAccessor level;
    private static LongSet banks = new LongOpenHashSet();
    private static boolean dirty;

    private DeckFootprint() {
    }

    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide() || !isOverworld(event.getLevel())) {
            return;
        }
        follow(event.getLevel());
        if (reachesDeck(event.getChunk())) {
            TALL.add(event.getChunk().getPos().toLong());
            dirty = true;
        }
    }

    @SubscribeEvent
    static void onUnload(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide() && event.getLevel() == level && TALL.remove(event.getChunk().getPos().toLong())) {
            dirty = true;
        }
    }

    /** Chunks under cloud: the tall ones and their margin. */
    static LongSet banks() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            follow(mc.level);
        }
        if (dirty) {
            LongSet out = new LongOpenHashSet();
            TALL.forEach((long key) -> {
                int cx = ChunkPos.getX(key);
                int cz = ChunkPos.getZ(key);
                for (int dx = -MARGIN; dx <= MARGIN; dx++) {
                    for (int dz = -MARGIN; dz <= MARGIN; dz++) {
                        out.add(ChunkPos.asLong(cx + dx, cz + dz));
                    }
                }
            });
            banks = out;
            dirty = false;
        }
        return banks;
    }

    private static void follow(LevelAccessor now) {
        if (now != level) {
            level = now;
            TALL.clear();
            banks = new LongOpenHashSet();
            dirty = false;
        }
    }

    private static boolean isOverworld(LevelAccessor accessor) {
        return accessor instanceof Level l && l.dimension() == Level.OVERWORLD;
    }

    /** Whether the chunk's ground stands at the deck's underside or higher: a column in 16 followed down. */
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
