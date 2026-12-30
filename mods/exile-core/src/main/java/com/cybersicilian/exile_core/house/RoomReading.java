package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomScore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * What the Ledger draws of one room besides its floor: its {@link RoomScore} with each kind of piece in it, and where
 * its pieces, doors and windows stand on the plan. Positions are packed as in {@link HouseData.Room#plan}; the walls
 * stand outside the house's bounds, so a packed position may be -1. How high each stands is in the array beside it.
 *
 * @param looks     what its decoration counts for, whatever anyone thinks of it
 * @param grade     the grade a Realtor gave it ({@link com.cybersicilian.exile.rules.Aesthetics.Grade} id), "" when none has
 * @param changed   whether the room has changed since
 * @param lamps     lights and windows together, what the light factor counts
 * @param kinds     the category of the piece at the same index of {@code pieces}
 */
public record RoomReading(double quality, double aesthetics, double size, double light, double finish, double litter,
                          double looks, String grade, String praise, String fault, boolean changed, int floor, int lamps,
                          List<Part> parts, int[] pieces, int[] pieceY, List<String> kinds, int[] doors, int[] doorY, int[] windows, int[] windowY) {
    public static final RoomReading NONE = new RoomReading(0, 0, 1, 1, 1, 0, 0, "", "", "", false, 0, 0, List.of(), new int[0], new int[0], List.of(),
            new int[0], new int[0], new int[0], new int[0]);

    /** The most pieces drawn on one room's plan. */
    static final int MAX_PIECES = 256;

    /** One category of piece: how many, what they add to the room, what one more as good would, and the best's item. */
    public record Part(String category, int count, double adds, double next, String item) {
        public boolean aesthetic() { return RoomScore.AESTHETIC.contains(category); }
    }

    public boolean assessed() { return !grade.isEmpty(); }

    /** The same room as {@code s} scores it under the Realtor's assessment {@code a}, or with none. */
    RoomReading judged(RoomScore s, Assessment a, boolean changed) {
        List<Part> counted = parts;
        if (s.parts().size() > parts.size()) {
            for (var p : s.parts()) if (p.category().equals("tapestry")) {
                counted = new ArrayList<>(parts);
                counted.add(new Part(p.category(), 1, s.share(p,p.value()), 0, p.best().spec().id()));
                break;
            }
        }
        return new RoomReading(s.quality(), s.aesthetics(), size, s.light(), finish, litter, s.looks(), a == null ? "" : a.verdict().grade().id(),
                a == null ? "" : a.verdict().praise().id(), a == null ? "" : a.verdict().fault().id(), changed, floor, lamps,
                List.copyOf(counted), pieces, pieceY, kinds, doors, doorY, windows, windowY);
    }

    static RoomReading of(Level level, RoomScan.Room room, RoomScore s, int originX, int originZ) {
        List<Part> parts = new ArrayList<>();
        for (RoomScore.Part p : s.parts()) {
            parts.add(new Part(p.category(), p.count(), s.share(p, p.value()), s.share(p, p.next()), item(level, p.best())));
        }
        List<RoomScan.Placed> standing = room.furniture().stream()
                .filter(p -> !p.spec().category().equals(HomeScore.DECORATION) && !p.spec().category().equals(HomeScore.WINDOW)).limit(MAX_PIECES).toList();
        int[] pieces = standing.stream().mapToInt(p -> pack(p.pos(), originX, originZ)).toArray();
        List<String> kinds = standing.stream().map(p -> p.spec().category()).toList();
        return new RoomReading(s.quality(), s.aesthetics(), s.size(), s.light(), s.finish(), s.litter(), s.looks(), "", "", "", false, room.floorArea(),
                room.lights() + room.windows(), List.copyOf(parts), pieces,
                standing.stream().mapToInt(p -> p.pos().y()).toArray(), kinds, packed(room.doors(), originX, originZ), heights(room.doors()),
                packed(room.windowCells(), originX, originZ), heights(room.windowCells()));
    }

    /** The item that stands for a piece: its block's, or for a hung thing the item its row is named for. */
    private static String item(Level level, RoomScan.Placed piece) {
        Pos p = piece.pos();
        Item item = level.getBlockState(new BlockPos(p.x(), p.y(), p.z())).getBlock().asItem();
        return item == Items.AIR ? piece.spec().id() : BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static int pack(Pos p, int originX, int originZ) { return (p.x() - originX) << 16 | (p.z() - originZ) & 0xffff; }

    private static int[] packed(Collection<Pos> cells, int originX, int originZ) {
        return cells.stream().mapToInt(p -> pack(p, originX, originZ)).toArray();
    }

    private static int[] heights(Collection<Pos> cells) { return cells.stream().mapToInt(Pos::y).toArray(); }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("quality", quality);
        t.putDouble("aesthetics", aesthetics);
        t.putDouble("size", size);
        t.putDouble("light", light);
        t.putDouble("finish", finish);
        t.putDouble("litter", litter);
        t.putDouble("looks", looks);
        t.putString("grade", grade);
        t.putString("praise", praise);
        t.putString("fault", fault);
        t.putBoolean("changed", changed);
        t.putInt("floor", floor);
        t.putInt("lamps", lamps);
        ListTag list = new ListTag();
        for (Part p : parts) {
            CompoundTag pt = new CompoundTag();
            pt.putString("kind", p.category);
            pt.putInt("n", p.count);
            pt.putDouble("adds", p.adds);
            pt.putDouble("next", p.next);
            pt.putString("item", p.item);
            list.add(pt);
        }
        t.put("parts", list);
        t.putIntArray("pieces", pieces);
        t.putIntArray("piece_y", pieceY);
        t.putIntArray("door_y", doorY);
        t.putIntArray("window_y", windowY);
        t.putString("kinds", String.join(",", kinds));
        t.putIntArray("doors", doors);
        t.putIntArray("windows", windows);
        return t;
    }

    static RoomReading load(CompoundTag t) {
        if (!t.contains("size")) return NONE;   // saved before rooms were read this way; the next scan fills it
        List<Part> parts = new ArrayList<>();
        ListTag list = t.getList("parts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag p = list.getCompound(i);
            parts.add(new Part(p.getString("kind"), p.getInt("n"), p.getDouble("adds"), p.getDouble("next"), p.getString("item")));
        }
        String kinds = t.getString("kinds");
        return new RoomReading(t.getDouble("quality"), t.getDouble("aesthetics"), t.getDouble("size"), t.getDouble("light"),
                t.getDouble("finish"), t.getDouble("litter"), t.getDouble("looks"), t.getString("grade"), t.getString("praise"), t.getString("fault"),
                t.getBoolean("changed"), t.getInt("floor"), t.getInt("lamps"), List.copyOf(parts),
                t.getIntArray("pieces"), t.getIntArray("piece_y"), kinds.isEmpty() ? List.of() : List.of(kinds.split(",")),
                t.getIntArray("doors"), t.getIntArray("door_y"), t.getIntArray("windows"), t.getIntArray("window_y"));
    }
}
