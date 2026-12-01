package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.paint.ChunkPaint;
import com.cybersicilian.exile_core.paint.Paint;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The paint of the level the client shows, as every draw path reads it: the vanilla and Sodium meshers, block entity
 * renderers and Flywheel visuals. Fed from each chunk's synced {@code ChunkPaint} ({@link PaintClient#received}).
 * Copy-on-write by chunk, so chunk-build worker threads read a snapshot without locks while the main thread swaps in a
 * changed chunk (paint changes are rare; reads are per block while meshing). The section set is the fast path: a mesher
 * asks once per section and an unpainted section costs nothing more.
 */
public final class PaintView {
    private record Snapshot(Long2ObjectOpenHashMap<Int2IntOpenHashMap> chunks, LongOpenHashSet sections) {}

    private static final Snapshot EMPTY = new Snapshot(new Long2ObjectOpenHashMap<>(), new LongOpenHashSet());
    private static final Int2IntOpenHashMap NO_PAINT = new Int2IntOpenHashMap();
    private static volatile Snapshot snap = EMPTY;
    private static volatile boolean revealed;
    private static boolean touched;

    private PaintView() {}

    /** True while anything in the level is painted: the one check every hook makes before anything else. */
    public static boolean any() { return snap != EMPTY; }

    /** True once anything was painted this session, so hooks that undo paint keep running after the last is cleared. */
    public static boolean touched() { return touched; }

    public static boolean sectionPainted(long section) { return snap.sections.contains(section); }

    /** The paint at a position, 0 when unpainted. */
    public static int at(BlockPos pos) { return at(pos.asLong()); }

    public static int at(long pos) {
        Snapshot s = snap;
        if (s == EMPTY) return Paint.NONE;
        Int2IntOpenHashMap chunk = s.chunks.get(ChunkPos.asLong(BlockPos.getX(pos) >> 4, BlockPos.getZ(pos) >> 4));
        return chunk == null ? Paint.NONE : chunk.get(ChunkPaint.key(pos));
    }

    /** The paint a block is meshed with in {@code level}: the shown level's own sections, or a carried copy (a contraption). */
    public static int in(BlockAndTintGetter level, BlockPos pos) {
        if (level instanceof PaintedLevel carried) return carried.exile$paintAt(pos);
        return any() && level instanceof net.minecraft.client.renderer.chunk.RenderChunkRegion ? at(pos) : Paint.NONE;
    }

    /** The paint a block entity is drawn with: one in the level the client shows, or on a contraption that carries paint. */
    public static int at(BlockEntity be) {
        if (be.getLevel() instanceof PaintedLevel carried) return carried.exile$paintAt(be.getBlockPos());
        return any() && be.getLevel() == Minecraft.getInstance().level ? at(be.getBlockPos()) : Paint.NONE;
    }

    /** A Ghost-coated block is left out unless the viewer reveals it (a wrench in hand or goggles on, as for wires). */
    public static boolean hidden(int paint) { return Paint.ghost(paint) && !revealed; }

    /** Whether the block at {@code pos} is a hidden Ghost: meshers skip it, treat it as see-through, draw its neighbours' faces. */
    public static boolean hiddenAt(long pos) { return any() && !revealed && Paint.ghost(at(pos)); }

    public static boolean revealed() { return revealed; }

    static void setRevealed(boolean now) { revealed = now; }

    /** The paint of one chunk by place ({@link ChunkPaint#key}); empty when it has none. */
    static Int2IntMap chunk(long chunk) {
        Int2IntOpenHashMap c = snap.chunks.get(chunk);
        return c == null ? NO_PAINT : c;
    }

    /** Replaces one chunk's paint with a copy of {@code paints} (empty clears it); main thread only. The caller re-meshes. */
    static void setChunk(ChunkPos chunk, Int2IntMap paints) {
        Snapshot old = snap;
        long key = chunk.toLong();
        if (paints.isEmpty() && !old.chunks.containsKey(key)) return;
        Long2ObjectOpenHashMap<Int2IntOpenHashMap> chunks = new Long2ObjectOpenHashMap<>(old.chunks);
        LongOpenHashSet sections = new LongOpenHashSet(old.sections);
        Int2IntOpenHashMap was = chunks.remove(key);
        if (was != null) for (int k : was.keySet()) sections.remove(SectionPos.blockToSection(ChunkPaint.pos(chunk, k).asLong()));
        if (!paints.isEmpty()) {
            chunks.put(key, new Int2IntOpenHashMap(paints));
            for (int k : paints.keySet()) sections.add(SectionPos.blockToSection(ChunkPaint.pos(chunk, k).asLong()));
            touched = true;
        }
        snap = chunks.isEmpty() ? EMPTY : new Snapshot(chunks, sections);
    }

    static void dropChunk(ChunkPos chunk) { setChunk(chunk, NO_PAINT); }

    static void clear() { snap = EMPTY; }

    /** Every painted position with the Ghost Coat, for redrawing when the reveal turns on or off. */
    static void forEachGhost(Consumer<BlockPos> action) {
        for (Long2ObjectMap.Entry<Int2IntOpenHashMap> c : snap.chunks.long2ObjectEntrySet()) {
            ChunkPos chunk = new ChunkPos(c.getLongKey());
            for (Int2IntMap.Entry e : c.getValue().int2IntEntrySet()) {
                if (Paint.ghost(e.getIntValue())) action.accept(ChunkPaint.pos(chunk, e.getIntKey()));
            }
        }
    }
}
