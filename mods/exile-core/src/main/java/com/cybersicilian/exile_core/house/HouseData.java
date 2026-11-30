package com.cybersicilian.exile_core.house;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every claimed home in the world, one per player, kept on the overworld. A home is the house around the bed a
 * player set their spawn at ({@link Houses}). What was found at the last scan is kept whole (rooms, their kinds,
 * scores, what each lacks, and the floor plan) so the Ledger can draw it without scanning again.
 */
public final class HouseData extends SavedData {
    static final String NAME = "exile_core_houses";

    /**
     * One room as last scanned.
     *
     * @param start    a position inside it, where a rescan of this room starts
     * @param type     what it is for (RoomTyper id, e.g. "kitchen"; "unknown")
     * @param source   "rules", "judge" or "pending"
     * @param problems HomeScore.problems codes (too_small, no_light...)
     * @param bounds   inclusive {minX, minY, minZ, maxX, maxY, maxZ}
     * @param plan     floor columns relative to the house's min x/z, packed x << 16 | z
     */
    public record Room(BlockPos start, String type, String source, double score, List<String> problems, boolean bed,
                       int[] bounds, int[] plan) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("start", start.asLong());
            t.putString("type", type);
            t.putString("source", source);
            t.putDouble("score", score);
            ListTag p = new ListTag();
            problems.forEach(s -> p.add(StringTag.valueOf(s)));
            t.put("problems", p);
            t.putBoolean("bed", bed);
            t.putIntArray("bounds", bounds);
            t.putIntArray("plan", plan);
            return t;
        }

        static Room load(CompoundTag t) {
            List<String> problems = new ArrayList<>();
            ListTag p = t.getList("problems", Tag.TAG_STRING);
            for (int i = 0; i < p.size(); i++) problems.add(p.getString(i));
            return new Room(BlockPos.of(t.getLong("start")), t.getString("type"), t.getString("source"),
                    t.getDouble("score"), List.copyOf(problems), t.getBoolean("bed"), t.getIntArray("bounds"),
                    t.getIntArray("plan"));
        }
    }

    /** A claimed home. Mutable; {@link Houses} owns the changes and marks the data dirty. */
    public static final class House {
        public final UUID owner;
        public String dimension;
        public BlockPos bed;
        public double score;
        /** Inclusive bounds of all rooms, or empty when the last scan found no house. */
        public int[] bounds = new int[0];
        public List<Room> rooms = List.of();
        /** Front doors, packed as in {@link Room#plan}. */
        public int[] frontDoors = new int[0];

        // Not saved: the rescan schedule.
        long lastChangeMs;
        long rescanAtMs;
        long settleAtMs;
        int pendingChecks;
        BlockPos changedAt;

        House(UUID owner) { this.owner = owner; }

        public boolean found() { return !rooms.isEmpty(); }

        /** True when the block lies in or within {@code margin} of the house (walls and roof included). */
        boolean near(String dim, BlockPos p, int margin) {
            if (!dim.equals(dimension) || bounds.length < 6) return bed != null && dim.equals(dimension) && bed.closerThan(p, 8);
            return p.getX() >= bounds[0] - margin && p.getX() <= bounds[3] + margin && p.getY() >= bounds[1] - margin
                    && p.getY() <= bounds[4] + margin && p.getZ() >= bounds[2] - margin && p.getZ() <= bounds[5] + margin;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", owner);
            t.putString("dim", dimension);
            t.putLong("bed", bed.asLong());
            t.putDouble("score", score);
            t.putIntArray("bounds", bounds);
            t.putIntArray("front", frontDoors);
            ListTag r = new ListTag();
            rooms.forEach(room -> r.add(room.save()));
            t.put("rooms", r);
            return t;
        }

        static House load(CompoundTag t) {
            House h = new House(t.getUUID("owner"));
            h.dimension = t.getString("dim");
            h.bed = BlockPos.of(t.getLong("bed"));
            h.score = t.getDouble("score");
            h.bounds = t.getIntArray("bounds");
            h.frontDoors = t.getIntArray("front");
            List<Room> rooms = new ArrayList<>();
            ListTag r = t.getList("rooms", Tag.TAG_COMPOUND);
            for (int i = 0; i < r.size(); i++) rooms.add(Room.load(r.getCompound(i)));
            h.rooms = List.copyOf(rooms);
            return h;
        }
    }

    private final Map<UUID, House> houses = new HashMap<>();

    public static HouseData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HouseData::new, HouseData::load, null), NAME);
    }

    public House of(UUID owner) { return houses.get(owner); }

    House claim(UUID owner) { return houses.computeIfAbsent(owner, House::new); }

    void forget(UUID owner) {
        if (houses.remove(owner) != null) setDirty();
    }

    Collection<House> all() { return houses.values(); }

    /** The owner of the found home whose bounds hold {@code p} in dimension {@code dim}, if any (niche skills, #999). */
    public java.util.Optional<UUID> ownerAt(String dim, BlockPos p) {
        for (House h : houses.values()) {
            if (h.found() && h.bounds.length >= 6 && h.near(dim, p, 0)) return java.util.Optional.of(h.owner);
        }
        return java.util.Optional.empty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        houses.values().forEach(h -> list.add(h.save()));
        tag.put("houses", list);
        return tag;
    }

    private static HouseData load(CompoundTag tag, HolderLookup.Provider registries) {
        HouseData d = new HouseData();
        ListTag list = tag.getList("houses", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            House h = House.load(list.getCompound(i));
            d.houses.put(h.owner, h);
        }
        return d;
    }
}
