package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.RoomFloors;
import com.cybersicilian.exile.rules.RoomScan;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * A room's floors at every height, for the Ledger's plan ({@link RoomFloors}).
 *
 * @param cells  where each lies, packed as {@link HouseData.Room#plan}
 * @param floors its height in half blocks, the cells clear over it and its kind, packed
 */
public record RoomLevels(int[] cells, int[] floors) {
    public static final RoomLevels NONE = new RoomLevels(new int[0], new int[0]);
    private static final RoomFloors.Kind[] KINDS = RoomFloors.Kind.values();

    static RoomLevels of(BlockGrid grid, RoomScan.Room room, int originX, int originZ) {
        List<RoomFloors.Floor> all = RoomFloors.of(grid, room);
        return new RoomLevels(all.stream().mapToInt(f -> RoomReading.pack(f.pos(), originX, originZ)).toArray(),
                all.stream().mapToInt(f -> f.height() << 14 | Math.min(f.clear(), 0x3FF) << 4 | f.kind().ordinal()).toArray());
    }

    public int size() { return Math.min(cells.length, floors.length); }

    /** How high the floor is, in half blocks from the bottom of the world's count. */
    public int height(int i) { return floors[i] >> 14; }

    public int clear(int i) { return floors[i] >> 4 & 0x3FF; }

    public RoomFloors.Kind kind(int i) { return KINDS[Math.min(floors[i] & 0xF, KINDS.length - 1)]; }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("cells", cells);
        t.putIntArray("floors", floors);
        return t;
    }

    static RoomLevels load(CompoundTag t) { return new RoomLevels(t.getIntArray("cells"), t.getIntArray("floors")); }
}
