package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.HouseScan;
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
    /** Twice the rooms a house may have, so a room that comes and goes while you build keeps its assessment. */
    static final int MAX_ASSESSMENTS = 24;

    /**
     * One room as last scanned.
     *
     * @param start    a position inside it, where a rescan of this room starts
     * @param type     what it is for (RoomTyper id, e.g. "kitchen"; "unknown")
     * @param source   "rules", "judge" or "pending"
     * @param problems HomeScore.problems codes (too_small, no_light...)
     * @param bounds   inclusive {minX, minY, minZ, maxX, maxY, maxZ}
     * @param plan     floor columns relative to the house's min x/z, packed x << 16 | z
     * @param reading  its quality and looks, piece by piece, and what stands where
     * @param levels   its floors at every height
     * @param cutaway  its blocks, for the sketch
     */
    public record Room(BlockPos start, String type, String source, double score, List<String> problems, boolean bed,
                       int[] bounds, int[] plan, RoomReading reading, RoomLevels levels, RoomCutaway cutaway) {
        /** The same room while the judge weighs what it is. */
        Room pending() { return new Room(start, type, "pending", score, problems, bed, bounds, plan, reading, levels, cutaway); }

        /** The same room with its score and reading as assessed. */
        Room read(double score, RoomReading reading) { return new Room(start, type, source, score, problems, bed, bounds, plan, reading, levels, cutaway); }

        /** Whether a Realtor has yet to see it as it is now; only a room that counts is worth seeing. */
        public boolean unseen() { return problems.isEmpty() && (!reading.assessed() || reading.changed()); }

        boolean holds(BlockPos p) {
            return bounds.length >= 6 && p.getX() >= bounds[0] && p.getX() <= bounds[3] && p.getY() >= bounds[1]
                    && p.getY() <= bounds[4] && p.getZ() >= bounds[2] && p.getZ() <= bounds[5];
        }

        public CompoundTag save() {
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
            t.put("reading", reading.save());
            t.put("levels", levels.save());
            t.put("cutaway", cutaway.save());
            return t;
        }

        public static Room load(CompoundTag t) {
            List<String> problems = new ArrayList<>();
            ListTag p = t.getList("problems", Tag.TAG_STRING);
            for (int i = 0; i < p.size(); i++) problems.add(p.getString(i));
            return new Room(BlockPos.of(t.getLong("start")), t.getString("type"), t.getString("source"),
                    t.getDouble("score"), List.copyOf(problems), t.getBoolean("bed"), t.getIntArray("bounds"),
                    t.getIntArray("plan"), RoomReading.load(t.getCompound("reading")),
                    RoomLevels.load(t.getCompound("levels")), RoomCutaway.load(t.getCompound("cutaway")));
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
        /** A room they rent ({@link Leases}), the first of {@link #rooms}: the building isn't theirs, only that room. */
        public boolean lodging;
        final Map<String, BlockPos> seats = new HashMap<>();
        /** Front doors, packed as in {@link Room#plan}. */
        public final HomeWatch watch = new HomeWatch();
        public int[] frontDoors = new int[0];
        /** What a Realtor made of its rooms, newest last. */
        private final List<Assessment> assessments = new ArrayList<>();

        // Not saved: the rescan schedule, and the last walk of the house with the chunk stamp it stands while (#3419).
        long lastChangeMs;
        long rescanAtMs;
        long settleAtMs;
        int pendingChecks;
        BlockPos changedAt;
        HouseScan.House walked;
        long walkedStamp;
        long[] walkedChunks;

        House(UUID owner) { this.owner = owner; }

        public boolean found() { return !rooms.isEmpty(); }

        public boolean contains(String dim, BlockPos at) {
            if (!dim.equals(dimension) || rooms.isEmpty()) return false;
            return lodging ? rooms.getFirst().holds(at) : rooms.stream().anyMatch(room -> room.holds(at));
        }

        /** What a Realtor last made of the room with these bounds, or null. */
        Assessment assessment(int[] bounds) {
            for (int i = assessments.size() - 1; i >= 0; i--) if (assessments.get(i).fits(bounds)) return assessments.get(i);
            return null;
        }

        void assess(Assessment a) {
            assessments.removeIf(old -> old.fits(a.bounds()));
            assessments.add(a);
            if (assessments.size() > MAX_ASSESSMENTS) assessments.remove(0);
        }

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
            if (watch.enabled()) t.put("watch", watch.save());
            if (lodging) t.putBoolean("lodging", true);
            if (!seats.isEmpty()) {
                CompoundTag saved = new CompoundTag();
                seats.forEach((key, pos) -> saved.putLong(key, pos.asLong()));
                t.put("seats", saved);
            }
            ListTag r = new ListTag();
            rooms.forEach(room -> r.add(room.save()));
            t.put("rooms", r);
            ListTag seen = new ListTag();
            assessments.forEach(a -> seen.add(a.save()));
            t.put("assessed", seen);
            return t;
        }

        static House load(CompoundTag t) {
            House h = new House(t.getUUID("owner"));
            h.dimension = t.getString("dim");
            h.bed = BlockPos.of(t.getLong("bed"));
            h.score = t.getDouble("score");
            h.bounds = t.getIntArray("bounds");
            h.frontDoors = t.getIntArray("front");
            h.watch.load(t.getCompound("watch"));
            h.lodging = t.getBoolean("lodging");
            CompoundTag saved = t.getCompound("seats");
            for (String key : saved.getAllKeys())
                if (saved.contains(key, Tag.TAG_LONG)) h.seats.put(key, BlockPos.of(saved.getLong(key)));
            List<Room> rooms = new ArrayList<>();
            ListTag r = t.getList("rooms", Tag.TAG_COMPOUND);
            for (int i = 0; i < r.size(); i++) rooms.add(Room.load(r.getCompound(i)));
            h.rooms = List.copyOf(rooms);
            ListTag seen = t.getList("assessed", Tag.TAG_COMPOUND);
            for (int i = 0; i < seen.size(); i++) h.assessments.add(Assessment.load(seen.getCompound(i)));
            return h;
        }
    }

    private final Map<UUID, House> houses = new HashMap<>();
    private final Map<UUID, Lease> leases = new HashMap<>();

    /** A room rented: by the bed it was let with, through the end of day {@code until}. One to a character. */
    public record Lease(String dimension, BlockPos bed, long until) {
        public boolean runs(long today) { return until >= today; }

        CompoundTag save(UUID tenant) {
            CompoundTag t = new CompoundTag();
            t.putUUID("tenant", tenant);
            t.putString("dim", dimension);
            t.putLong("bed", bed.asLong());
            t.putLong("until", until);
            return t;
        }

        static Lease load(CompoundTag t) { return new Lease(t.getString("dim"), BlockPos.of(t.getLong("bed")), t.getLong("until")); }
    }

    /** What the character rents, run out or not; null for nothing. */
    Lease lease(UUID tenant) { return leases.get(tenant); }

    void lease(UUID tenant, Lease lease) {
        leases.put(tenant, lease);
        setDirty();
    }

    Map<UUID, Lease> leases() { return leases; }

    public static HouseData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HouseData::new, HouseData::load, null), NAME);
    }

    public House of(UUID owner) { return houses.get(owner); }

    private HomeChunks<House> chunks;

    House claim(UUID owner) {
        chunks = null; // a claim can move an existing bed, including to another dimension
        return houses.computeIfAbsent(owner, House::new);
    }

    void bounds(House house, int[] next) {
        if (!java.util.Arrays.equals(house.bounds, next)) chunks = null;
        house.bounds = next;
    }

    /** Cover the two-block edit margin, or the eight-block bed fallback of House.near.
     * Built lazily after load. Never maps rooms to an owner without a live narrow check. */
    List<House> candidates(String dim, BlockPos p) {
        if (chunks == null) {
            var index = new HomeChunks<House>();
            for (House h : houses.values()) {
                int[] b = h.bounds;
                if (b.length >= 6) index.add(h.dimension, b[0], b[2], b[3], b[5], 2, h);
                else if (h.bed != null) index.add(h.dimension, h.bed.getX(), h.bed.getZ(),
                        h.bed.getX(), h.bed.getZ(), 8, h);
            }
            chunks = index;
        }
        return chunks.candidates(dim, p.getX(), p.getZ());
    }

    void forget(UUID owner) {
        if (houses.remove(owner) != null) {
            chunks = null;
            setDirty();
        }
    }

    Collection<House> all() { return houses.values(); }

    public List<UUID> ownersInRooms(String dim, BlockPos at) {
        return candidates(dim, at).stream().filter(h -> h.contains(dim, at)).map(h -> h.owner).distinct().toList();
    }

    /** The owner of the found home whose bounds hold {@code p} in dimension {@code dim}, if any (niche skills, #999). */
    public java.util.Optional<UUID> ownerAt(String dim, BlockPos p) {
        for (House h : houses.values()) {
            if (h.found() && h.bounds.length >= 6 && h.near(dim, p, 0) && (!h.lodging || h.rooms.get(0).holds(p))) return java.util.Optional.of(h.owner);
        }
        return java.util.Optional.empty();
    }

    /** Whether anyone's found home lies within {@code margin} blocks of {@code p} in dimension {@code dim} (Bushcraft, #3015). */
    public boolean homeNear(String dim, BlockPos p, int margin) {
        for (House h : houses.values()) if (h.found() && h.near(dim, p, margin)) return true;
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        houses.values().forEach(h -> list.add(h.save()));
        tag.put("houses", list);
        ListTag let = new ListTag();
        leases.forEach((tenant, l) -> let.add(l.save(tenant)));
        tag.put("leases", let);
        return tag;
    }

    private static HouseData load(CompoundTag tag, HolderLookup.Provider registries) {
        HouseData d = new HouseData();
        ListTag list = tag.getList("houses", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            House h = House.load(list.getCompound(i));
            d.houses.put(h.owner, h);
        }
        ListTag let = tag.getList("leases", Tag.TAG_COMPOUND);
        for (int i = 0; i < let.size(); i++) d.leases.put(let.getCompound(i).getUUID("tenant"), Lease.load(let.getCompound(i)));
        return d;
    }
}
