package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.DeckRules;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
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
 * Each bank chunk counts the tall chunks it lies round, so a load or unload changes 25 counts, not the whole set.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class DeckFootprint {
    /** Chunks of cloud round each chunk that reaches the deck. */
    static final int MARGIN = 2;
    private static final LongSet TALL = new LongOpenHashSet();
    /** Bank chunk to the number of tall chunks it lies round; the banks are its keys. */
    private static final Long2IntOpenHashMap COVER = new Long2IntOpenHashMap();
    private static LevelAccessor level;
    /** Bumped whenever the banks change, so the deck knows to rebuild its mesh. */
    private static int version;

    private DeckFootprint() {
    }

    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide() || !isOverworld(event.getLevel())) {
            return;
        }
        follow(event.getLevel());
        long key = event.getChunk().getPos().toLong();
        if (reachesDeck(event.getChunk()) && TALL.add(key)) {
            cover(key, 1);
        }
    }

    @SubscribeEvent
    static void onUnload(ChunkEvent.Unload event) {
        long key = event.getChunk().getPos().toLong();
        if (event.getLevel().isClientSide() && event.getLevel() == level && TALL.remove(key)) {
            cover(key, -1);
        }
    }

    /** Chunks under cloud: the tall ones and their margin. */
    static LongSet banks() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            follow(mc.level);
        }
        return COVER.keySet();
    }

    /** Changes whenever {@link #banks} does. */
    static int version() {
        return version;
    }

    /** Counts a tall chunk in ({@code by} 1) or out (-1) of every bank chunk round it. */
    private static void cover(long tall, int by) {
        int cx = ChunkPos.getX(tall);
        int cz = ChunkPos.getZ(tall);
        for (int dx = -MARGIN; dx <= MARGIN; dx++) {
            for (int dz = -MARGIN; dz <= MARGIN; dz++) {
                long bank = ChunkPos.asLong(cx + dx, cz + dz);
                if (COVER.addTo(bank, by) + by <= 0) {
                    COVER.remove(bank);
                }
            }
        }
        version++;
    }

    private static void follow(LevelAccessor now) {
        if (now != level) {
            level = now;
            TALL.clear();
            COVER.clear();
            version++;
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
