package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Blocks a player set down that would pay work XP when broken (#81): placing stone or a log and breaking it again
 * costs calories but trains nothing. Kept per chunk as position to block state, and only for blocks the skill XP
 * table pays for, so a build of planks or bricks records nothing. A block that changed since it was placed (a crop
 * that grew) is the world's again and pays as usual. Known gaps: a piston-moved block is forgotten, and a change of
 * mod list can renumber block states, which only lets an old record lapse.
 */
public final class PlacedBlocks {
    /** Position and state id pairs, flattened to one long stream so a chunk saves compactly. */
    static final Codec<Long2IntOpenHashMap> CODEC = Codec.LONG_STREAM.xmap(PlacedBlocks::decode, PlacedBlocks::encode);

    /** The chunk attachment ({@link ExileAttachments#PLACED_BLOCKS}); saved only when it holds an entry. */
    public static AttachmentType<Long2IntOpenHashMap> type() {
        return AttachmentType.builder(() -> new Long2IntOpenHashMap()).serialize(CODEC, m -> !m.isEmpty()).build();
    }

    private PlacedBlocks() {}

    /** A player set {@code state} at {@code pos}: remembered when breaking it would pay skill XP. */
    public static void placed(Level level, BlockPos pos, BlockState state) {
        if (SkillXpTable.INSTANCE.forBlock(state) == null) return;
        LevelChunk c = level.getChunkAt(pos);
        c.getData(ExileAttachments.PLACED_BLOCKS).put(pos.asLong(), Block.getId(state));
        c.setUnsaved(true);
    }

    /**
     * The block at {@code pos} is being broken as {@code state}; forgets the position and answers whether it is
     * still exactly what a player placed there (and so pays no XP).
     */
    public static boolean takeBack(Level level, BlockPos pos, BlockState state) {
        LevelChunk c = level.getChunkAt(pos);
        if (!c.hasData(ExileAttachments.PLACED_BLOCKS)) return false;
        Long2IntOpenHashMap placed = c.getData(ExileAttachments.PLACED_BLOCKS);
        if (!placed.containsKey(pos.asLong())) return false;
        int was = placed.remove(pos.asLong());
        c.setUnsaved(true);
        return was == Block.getId(state);
    }

    private static Long2IntOpenHashMap decode(LongStream flat) {
        long[] a = flat.toArray();
        Long2IntOpenHashMap m = new Long2IntOpenHashMap(a.length / 2);
        for (int i = 0; i + 1 < a.length; i += 2) m.put(a[i], (int) a[i + 1]);
        return m;
    }

    private static LongStream encode(Long2IntOpenHashMap m) {
        LongStream.Builder b = LongStream.builder();
        m.long2IntEntrySet().forEach(e -> b.add(e.getLongKey()).add(e.getIntValue()));
        return b.build();
    }
}
