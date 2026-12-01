package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.paint.Paint;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.function.LongConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The paint of the level the client shows, as every draw path reads it: the vanilla and Sodium meshers, block entity
 * renderers and Flywheel visuals. Copy-on-write, so chunk-build worker threads read a snapshot without locks while
 * the main thread replaces it on a change (paint changes are rare; reads are per block while meshing). The section set
 * is the fast path: a mesher asks once per section and an unpainted section costs nothing more.
 */
public final class PaintView {
    private record Snapshot(Long2IntOpenHashMap byPos, LongOpenHashSet sections) {}

    private static final Snapshot EMPTY = new Snapshot(new Long2IntOpenHashMap(), new LongOpenHashSet());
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
        return s == EMPTY ? Paint.NONE : s.byPos.get(pos);
    }

    /** The paint a block entity is drawn with: only one in the level the client shows (not Ponder's or a contraption's). */
    public static int at(BlockEntity be) {
        return any() && be.getLevel() == Minecraft.getInstance().level ? at(be.getBlockPos()) : Paint.NONE;
    }

    /** A Ghost-coated block is left out unless the viewer reveals it (a wrench in hand or goggles on, as for wires). */
    public static boolean hidden(int paint) { return Paint.ghost(paint) && !revealed; }

    /** Whether the block at {@code pos} is a hidden Ghost: meshers skip it, treat it as see-through, draw its neighbours' faces. */
    public static boolean hiddenAt(long pos) { return any() && !revealed && Paint.ghost(at(pos)); }

    public static boolean revealed() { return revealed; }

    static void setRevealed(boolean now) { revealed = now; }

    /** Sets (or with 0 clears) one position's paint; main thread only. The caller re-meshes. */
    static void set(BlockPos pos, int paint) {
        Snapshot old = snap;
        Long2IntOpenHashMap byPos = new Long2IntOpenHashMap(old.byPos);
        if (paint == Paint.NONE) byPos.remove(pos.asLong());
        else byPos.put(pos.asLong(), paint);
        touched |= paint != Paint.NONE;
        snap = byPos.isEmpty() ? EMPTY : new Snapshot(byPos, sectionsOf(byPos));
    }

    static void clear() { snap = EMPTY; }

    /** Every painted position with the Ghost Coat, for redrawing when the reveal turns on or off. */
    static void forEachGhost(LongConsumer action) {
        for (Long2IntMap.Entry e : snap.byPos.long2IntEntrySet()) if (Paint.ghost(e.getIntValue())) action.accept(e.getLongKey());
    }

    static void forEach(LongConsumer action) { snap.byPos.keySet().forEach(action); }

    private static LongOpenHashSet sectionsOf(Long2IntOpenHashMap byPos) {
        LongOpenHashSet sections = new LongOpenHashSet();
        for (long p : byPos.keySet()) sections.add(SectionPos.blockToSection(p));
        return sections;
    }
}
