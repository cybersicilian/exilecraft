package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A room's own blocks as they stood when it was scanned, for the Ledger's cutaway sketch: what is in it, its floors and
 * its walls, without a ceiling.
 *
 * @param cells  each block: its state's place in the palette, then x, y and z from {@code (x, y, z)}, a byte each
 * @param hidden for each block, the corners (a bit each, {@link #corner}) it would stand in the way from
 */
public record RoomCutaway(int x, int y, int z, List<BlockState> palette, int[] cells, byte[] hidden) {
    public static final RoomCutaway NONE = new RoomCutaway(0, 0, 0, List.of(), new int[0], new byte[0]);
    /** The most blocks sketched; a larger room has no sketch. */
    static final int MAX_BLOCKS = 3000;

    /** The bit for a view from the corner at {@code nx, nz}, each 1 or -1. */
    public static int corner(int nx, int nz) { return 1 << ((nx > 0 ? 1 : 0) | (nz > 0 ? 2 : 0)); }

    static RoomCutaway of(Level level, RoomScan.Room room, int[] bounds) {
        Set<Pos> in = room.interior();
        for (int a = 0; a < 3; a++) if (bounds[a + 3] - bounds[a] > 250) return NONE;
        Set<Pos> shown = new HashSet<>();
        for (Pos p : in) {
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 0; dy++) for (int dz = -1; dz <= 1; dz++) shown.add(p.offset(dx, dy, dz));
        }
        BlockGrid grid = new LevelBlockGrid(level);
        int ox = bounds[0] - 1, oy = bounds[1] - 1, oz = bounds[2] - 1;
        List<BlockState> palette = new ArrayList<>();
        List<Integer> cells = new ArrayList<>(), hidden = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Pos p : shown) {
            BlockState s = level.getBlockState(at.set(p.x(), p.y(), p.z()));
            if (s.isAir() || !in.contains(p) && grid.kind(p.x(), p.y(), p.z()) == BlockGrid.Kind.OPEN) continue;
            int i = palette.indexOf(s);
            if (i < 0) {
                if (palette.size() >= 256) continue;
                i = palette.size();
                palette.add(s);
            }
            cells.add(i << 24 | p.x() - ox << 16 | p.y() - oy << 8 | p.z() - oz);
            hidden.add(inTheWay(in, p));
        }
        if (cells.size() > MAX_BLOCKS) return NONE;
        byte[] h = new byte[hidden.size()];
        for (int i = 0; i < h.length; i++) h[i] = hidden.get(i).byteValue();
        return new RoomCutaway(ox, oy, oz, List.copyOf(palette), cells.stream().mapToInt(Integer::intValue).toArray(), h);
    }

    /** From which corners this block would hide the room: a wall with the room behind it, seen from there. */
    private static int inTheWay(Set<Pos> in, Pos p) {
        if (in.contains(p) || in.contains(p.offset(0, 1, 0))) return 0;
        int bits = 0;
        for (int nx = -1; nx <= 1; nx += 2) for (int nz = -1; nz <= 1; nz += 2) {
            if (in.contains(p.offset(-nx, 0, 0)) || in.contains(p.offset(0, 0, -nz)) || in.contains(p.offset(-nx, 0, -nz))) bits |= corner(nx, nz);
        }
        return bits;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("at", new int[] {x, y, z});
        ListTag states = new ListTag();
        for (BlockState s : palette) states.add(NbtUtils.writeBlockState(s));
        t.put("palette", states);
        t.putIntArray("cells", cells);
        t.putByteArray("hidden", hidden);
        return t;
    }

    static RoomCutaway load(CompoundTag t) {
        int[] at = t.getIntArray("at"), cells = t.getIntArray("cells");
        byte[] hidden = t.getByteArray("hidden");
        if (at.length < 3 || cells.length != hidden.length) return NONE;
        List<BlockState> palette = new ArrayList<>();
        ListTag states = t.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < states.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), states.getCompound(i)));
        return new RoomCutaway(at[0], at[1], at[2], List.copyOf(palette), cells, hidden);
    }
}
