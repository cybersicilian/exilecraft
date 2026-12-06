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
import java.util.List;
import java.util.Map;

/**
 * A stretch of an arena's blocks that a fight may take away and must give back ({@code docs/bosses/README.md} § Shared
 * boss primitives, FightBlocks): a bay of Kaplan's Span that falls into the lava, a wall a boss smashes, a floor that
 * gives way. {@link #take} notes what stands in the box; {@link #clear} takes it all away (to air, no drops); {@link
 * #restore} puts back what was noted, block for block, after a reset, a re-lay or a win. Saved with the boss as a
 * palette and an index per block. Block entities are not kept: a box holds plain blocks (timber, stone, rails).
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
}
