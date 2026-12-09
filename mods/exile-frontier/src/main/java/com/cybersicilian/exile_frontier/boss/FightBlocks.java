package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A stretch of an arena's blocks that a fight may take away and must give back ({@code docs/bosses/README.md} § Shared
 * boss primitives, FightBlocks): a bay of Kaplan's Span that falls into the lava, a wall a boss smashes, a floor that
 * gives way. {@link #take} notes what stands in the box; {@link #clear} takes it all away (to air, no drops); {@link
 * #restore} puts back what was noted, block for block, after a reset, a re-lay or a win. Saved with the boss as a
 * palette and an index per block. Block entities are not kept: a box holds plain blocks (timber, stone, rails).
 *
 * <p>Its other half, {@link Laid}, is for the blocks a fight puts down rather than takes away (#2490 M12): the
 * Regent's slag and fire, the Selenarch's fallen plates. Every fight-placed block goes through one of the two, so each
 * decays on time, is undone at the fight's end and survives a reload with its boss.</p>
 */
public final class FightBlocks {
    private final BoundingBox box;
    private BlockState @Nullable [] states;

    public FightBlocks(BoundingBox box) {
        this.box = box;
    }

    public BoundingBox box() {
        return box;
    }

    /** Whether it has noted its blocks yet. */
    public boolean taken() {
        return states != null;
    }

    /** Notes what is in the box now, as what {@link #restore} puts back. */
    public void take(Level level) {
        BlockState[] out = new BlockState[volume()];
        int i = 0;
        for (BlockPos p : positions()) out[i++] = level.getBlockState(p);
        states = out;
    }

    /** Takes every block in the box away: to air, with no drops and no neighbour updates. */
    public void clear(ServerLevel level) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : positions()) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, air, Block.UPDATE_CLIENTS);
        }
    }

    /** Puts back what {@link #take} noted, block for block (nothing if it never took). */
    public void restore(ServerLevel level) {
        if (states == null) return;
        int i = 0;
        for (BlockPos p : positions()) {
            BlockState s = states[i++];
            if (level.getBlockState(p) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS);
        }
    }

    /** Whether the box holds what it noted, block for block (true if it never took). */
    public boolean whole(Level level) {
        if (states == null) return true;
        int i = 0;
        for (BlockPos p : positions()) {
            if (level.getBlockState(p) != states[i++]) return false;
        }
        return true;
    }

    private int volume() {
        return box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    private Iterable<BlockPos> positions() {
        return BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (states == null) return tag;
        Map<BlockState, Integer> index = new HashMap<>();
        ListTag palette = new ListTag();
        int[] cells = new int[states.length];
        for (int i = 0; i < states.length; i++) {
            BlockState s = states[i];
            cells[i] = index.computeIfAbsent(s, k -> {
                palette.add(NbtUtils.writeBlockState(k));
                return palette.size() - 1;
            });
        }
        tag.put("Palette", palette);
        tag.putIntArray("Cells", cells);
        return tag;
    }

    /** Reads what {@link #save} wrote; a box of another size (an older save) is left untaken, to take again. */
    public void load(CompoundTag tag, HolderGetter<Block> blocks) {
        states = null;
        if (!tag.contains("Cells")) return;
        int[] cells = tag.getIntArray("Cells");
        if (cells.length != volume()) return;
        List<BlockState> palette = new ArrayList<>();
        for (Tag t : tag.getList("Palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        BlockState[] out = new BlockState[cells.length];
        for (int i = 0; i < cells.length; i++) {
            int c = cells[i];
            if (c < 0 || c >= palette.size()) return;
            out[i] = palette.get(c);
        }
        states = out;
    }

    /**
     * Blocks a fight laid, each with the game time it goes: {@link #tick} undoes those whose time has come, and
     * {@link #undoAll} undoes every one at the fight's end (a win, a wipe, a discard). The {@link Undo} says what undoing
     * means for this boss's blocks (fire put out, slag crusted, a plate crumbled); it is told whether the fight ended
     * early, before the block's own time. A block in an unloaded chunk waits for its chunk on a tick and is dropped at the
     * end. Saved with the boss as two long arrays, {@code <key>Pos} and {@code <key>Until} (game times are absolute).
     */
    public static final class Laid {
        /** What undoing one laid block does; {@code early} when the fight ended before its time. */
        @FunctionalInterface
        public interface Undo {
            void undo(ServerLevel level, BlockPos pos, boolean early);
        }

        private final Map<BlockPos, Long> until = new LinkedHashMap<>();
        private final Undo undo;

        public Laid(Undo undo) {
            this.undo = undo;
        }

        /** Notes a block something else laid at {@code pos} (a projectile's slag), to go at game time {@code until}. */
        public void lay(BlockPos pos, long until) {
            BlockPos at = pos.immutable();
            this.until.remove(at); // laid again: it is the newest now, for undoOldest
            this.until.put(at, until);
        }

        /** Whether it holds a block laid at {@code pos}. */
        public boolean has(BlockPos pos) {
            return until.containsKey(pos);
        }

        /** Forgets the block at {@code pos} without undoing it (a player broke it). True if it held one. */
        public boolean forget(BlockPos pos) {
            return until.remove(pos) != null;
        }

        /** Undoes the block at {@code pos} now, before its time (a charge ran through it). True if it held one. */
        public boolean undo(ServerLevel level, BlockPos pos) {
            if (until.remove(pos) == null) return false;
            if (level.isLoaded(pos)) undo.undo(level, pos, false);
            return true;
        }

        /** Sets {@code state} at {@code pos} and notes it, to go at game time {@code until}. */
        public void place(ServerLevel level, BlockPos pos, BlockState state, long until) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            lay(pos, until);
        }

        /** Undoes every block whose time has come, in a loaded chunk. Call each server tick. */
        public void tick(ServerLevel level) {
            if (until.isEmpty()) return;
            long now = level.getGameTime();
            Iterator<Map.Entry<BlockPos, Long>> it = until.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, Long> e = it.next();
                if (e.getValue() > now || !level.isLoaded(e.getKey())) continue;
                undo.undo(level, e.getKey(), false);
                it.remove();
            }
        }

        /** Undoes every block it laid that stands in a loaded chunk, early, and forgets the rest. */
        public void undoAll(ServerLevel level) {
            for (BlockPos p : until.keySet()) if (level.isLoaded(p)) undo.undo(level, p, true);
            until.clear();
        }

        public boolean isEmpty() {
            return until.isEmpty();
        }

        /** The blocks it holds now, oldest first (read only). */
        public java.util.Set<BlockPos> positions() {
            return java.util.Collections.unmodifiableSet(until.keySet());
        }

        /** How many laid blocks it holds now. */
        public int size() {
            return until.size();
        }

        /**
         * Undoes the {@code count} blocks laid longest ago, as if their time had come (a cap on how much a fight may lay:
         * the oldest goes first). Those in an unloaded chunk are forgotten.
         */
        public void undoOldest(ServerLevel level, int count) {
            Iterator<Map.Entry<BlockPos, Long>> it = until.entrySet().iterator();
            for (int i = 0; i < count && it.hasNext(); i++) {
                BlockPos p = it.next().getKey();
                if (level.isLoaded(p)) undo.undo(level, p, false);
                it.remove();
            }
        }

        public void save(CompoundTag tag, String key) {
            long[] pos = new long[until.size()], end = new long[until.size()];
            int i = 0;
            for (Map.Entry<BlockPos, Long> e : until.entrySet()) {
                pos[i] = e.getKey().asLong();
                end[i++] = e.getValue();
            }
            tag.putLongArray(key + "Pos", pos);
            tag.putLongArray(key + "Until", end);
        }

        public void load(CompoundTag tag, String key) {
            until.clear();
            long[] pos = tag.getLongArray(key + "Pos"), end = tag.getLongArray(key + "Until");
            for (int i = 0; i < Math.min(pos.length, end.length); i++) until.put(BlockPos.of(pos[i]), end[i]);
        }
    }
}
