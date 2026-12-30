package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.BuildingRules;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The building a player stands in and who owns it (Ian, 2 Dec 2026: "When you're in a building, it should show what
 * the building is and who owns it as part of the location"), for Exile Wilderness's location tag. A building is the
 * house {@link HouseScan} finds round the player, named by its rooms ({@link BuildingRules#kind}), or one a mod already
 * knows ({@link Known}: a planned city's). Its owner, first that answers: the character whose home it is, the holder
 * of a lock on one of its doors, a {@link Landlord} (Exile Commons: the townsfolk and their towns), else nobody.
 *
 * <p>Asked every second for every player, so a scan is made only under a roof with something on every side, is kept a
 * while for everyone in the building, and never loads a chunk. It asks the rules what a room is, never the judge.
 */
public final class Buildings {
    /**
     * How long a building's scan is kept, how long an answer is, and how long a place in no building is, in ticks. A
     * kept scan goes at once when a chunk of it changes ({@link ChunkStamps}, #3419); its lifetime bounds what the
     * rooms' types take from no block (animals, the season).
     */
    private static final int HOUSE_TICKS = 1200, ANSWER_TICKS = 100, NOWHERE_TICKS = 100;
    /** Maximum cached buildings per dimension to bound memory in huge hubs. */
    private static final int MAX_CACHED_HOUSES = 256;
    /** How far a player moves before a place in no building is asked about again. */
    private static final int NOWHERE_REACH = 3;
    /** How far walls and a ceiling may stand from the player. */
    static final int REACH = 48;
    /** The most cells one room holds here: a hall bigger than the judge's sealed-room limit is still a room to be in. */
    static final int ROOM_VOLUME = 2 * RoomScan.DEFAULT_MAX_VOLUME;

    /** @param key which building, never 0; what and owner are the lines shown */
    public record Building(long key, Component what, Component owner) {}

    /** Answers for buildings it knows without a scan. */
    @FunctionalInterface
    public interface Known {
        Optional<Building> at(ServerLevel level, BlockPos pos);
    }

    /** Names who owns a building, by its open cells and its {@link BuildingRules} kind; empty when it can't say. */
    @FunctionalInterface
    public interface Landlord {
        Optional<Component> of(ServerLevel level, Set<Pos> interior, String kind);
    }

    private record House(long key, Set<Pos> interior, List<Pos> doors, String kind, long[] chunks, long stamp, long until) {
        boolean holds(BlockPos p) { return interior.contains(pos(p)) || interior.contains(pos(p.above())); }
        boolean valid(ServerLevel level, long now) { return now < until && ChunkStamps.unchanged(level, chunks, stamp); }
    }

    /** What a player was last told, and until when it stands. */
    private record Answer(ResourceKey<Level> dimension, BlockPos at, House house, Optional<Building> building, long stamp, long until) {
        boolean stands(ServerLevel level, BlockPos p, long now) {
            if (dimension != level.dimension() || now >= until) return false;
            return house != null ? house.holds(p) && house.valid(level, now)
                    : at.distSqr(p) <= NOWHERE_REACH * NOWHERE_REACH && ChunkStamps.unchangedChunk(level, at, stamp);
        }
    }

    private static final List<Known> KNOWN = new CopyOnWriteArrayList<>();
    private static final List<Landlord> LANDLORDS = new CopyOnWriteArrayList<>();
    private static final Map<ResourceKey<Level>, List<House>> HOUSES = new HashMap<>();
    private static final Map<UUID, Answer> LAST = new HashMap<>();
    private static long cacheHits, cacheMisses;

    private Buildings() {}

    public static void init() {
        ChunkStamps.init();
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            HOUSES.clear();
            LAST.clear();
            cacheHits = 0;
            cacheMisses = 0;
        });
    }

    public static long cacheHits() { return cacheHits; }
    public static long cacheMisses() { return cacheMisses; }

    /** Call during setup. */
    public static void known(Known k) { KNOWN.add(k); }

    /** Call during setup. */
    public static void landlord(Landlord l) { LANDLORDS.add(l); }

    /** The owner line for an owner of this name. */
    public static Component ownedBy(Component name) { return Component.translatable("exile_core.building.owner", name); }

    /** The building the player stands in, or empty. Call on the server thread. */
    public static Optional<Building> at(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos feet = p.blockPosition();
        long now = level.getGameTime();
        Answer last = LAST.get(p.getUUID());
        if (last != null && last.stands(level, feet, now)) return last.building;
        if (feet.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ())) {
            LAST.remove(p.getUUID());
            return Optional.empty();   // nothing overhead
        }
        for (Known k : KNOWN) {
            Optional<Building> b = k.at(level, feet);
            if (b.isPresent()) {
                LAST.remove(p.getUUID());
                return b;
            }
        }
        LoadedBlockGrid grid = new LoadedBlockGrid(level);
        if (last != null && last.house != null && last.dimension == level.dimension() && last.house.valid(level, now)
                && grid.kind(feet.getX(), feet.getY(), feet.getZ()) == BlockGrid.Kind.DOOR) return last.building;   // in its doorway
        long stamp = ChunkStamps.version(level);
        House house = house(p, level, grid, feet, now);
        Optional<Building> b = house == null ? Optional.empty() : Optional.of(describe(p, level, house));
        LAST.put(p.getUUID(), new Answer(level.dimension(), feet, house, b, house == null ? stamp : house.stamp,
                now + (house == null ? NOWHERE_TICKS : ANSWER_TICKS)));
        return b;
    }

    /** The scanned building containing a player, for room-wide actions with an actual audience. */
    public static Optional<Predicate<BlockPos>> interior(ServerPlayer player, String kind) {
        return venue(player, kind).map(Venue::inside);
    }

    /** A stable footprint key within this dimension, paired with the same occupancy test used by room actions. */
    public record Venue(long key, Predicate<BlockPos> inside) {}

    public static Optional<Venue> venue(ServerPlayer player, String kind) {
        var level = player.serverLevel();
        var here = player.blockPosition();
        if (level.canSeeSky(here)) return Optional.empty();
        var house = house(player, level, new LoadedBlockGrid(level), here, level.getGameTime());
        return house != null && house.kind.equals(kind) ? Optional.of(new Venue(house.key(), house::holds)) : Optional.empty();
    }

    private static House house(ServerPlayer p, ServerLevel level, LoadedBlockGrid grid, BlockPos feet, long now) {
        List<House> kept = HOUSES.computeIfAbsent(level.dimension(), d -> new ArrayList<>());
        kept.removeIf(h -> !h.valid(level, now));
        for (House h : kept) {
            if (h.holds(feet)) {
                cacheHits++;
                return h;
            }
        }
        cacheMisses++;
        long stamp = ChunkStamps.version(level);
        Pos seed = pos(feet);
        if (!open(grid, seed)) seed = seed.offset(0, 1, 0);   // standing on a slab or a carpet
        if (!open(grid, seed) || !BuildingRules.closedIn(grid, seed, REACH, roofed(level))) return null;
        HouseScan.House scan = HouseScan.scan(grid, seed, ROOM_VOLUME, roofed(level));
        if (!scan.valid()) return null;
        Set<Pos> interior = scan.interior();
        if (home(p, level, interior) == null && !BuildingRules.built(scan)) return null;
        List<String> types = new ArrayList<>();
        Set<Pos> doors = new HashSet<>();
        for (RoomScan.Room room : scan.rooms()) {
            DampRooms.observe(level, room);
            // As though it had just changed: the rules answer and the judge is left out of it.
            types.add(ExileServices.roomTyper().type(RoomSummaries.of(level, room), System.currentTimeMillis(),
                    level.dimension().location().toString(), null).type());
            doors.addAll(room.doors());
        }
        long key = interior.stream().mapToLong(c -> new BlockPos(c.x(), c.y(), c.z()).asLong()).min().orElse(0);
        House h = new House(key == 0 ? 1 : key, interior, List.copyOf(doors), BuildingRules.kind(types),
                ChunkStamps.chunksOf(walked(interior, doors)), stamp, now + HOUSE_TICKS);
        if (kept.size() >= MAX_CACHED_HOUSES) kept.remove(0);
        kept.add(h);
        return h;
    }

    /** What a building's walk looked at: its cells, and its doors, whose far sides it tried. */
    private static List<Pos> walked(Set<Pos> interior, Set<Pos> doors) {
        List<Pos> all = new ArrayList<>(interior);
        all.addAll(doors);
        return all;
    }

    static boolean open(BlockGrid grid, Pos p) { return grid.kind(p.x(), p.y(), p.z()) == BlockGrid.Kind.OPEN; }

    /**
     * Where a room you stand in ends besides its walls: the sky. A doorway with no door, an arch or an empty window opens
     * on it, so the fill stops there and the building is still one (Ian, 2026-12-07: the room card showed only in
     * sealed rooms, "not every building that's placed"). An unloaded column has no roof, as the grid has no walls there.
     */
    static Predicate<Pos> roofed(ServerLevel level) {
        return c -> c.y() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.x(), c.z());
    }

    /**
     * Whether a room is a building's: one with a real door (a cellar cut in rock too), else one most of whose walls were
     * worked, sealed or open on the sky. A cave pocket sealed off, a cave mouth or the shade under a tree is no room
     * (Ian, 2026-12-09: rooms were marked "despite not being rooms there"; a sealed cave pocket used to count).
     */
    static boolean built(BlockGrid grid, RoomScan.Room room) {
        boolean door = room.doors().stream().anyMatch(d -> grid.kind(d.x(), d.y(), d.z()) == BlockGrid.Kind.DOOR);
        return door || room.unworked() * 2 <= room.walls();
    }

    private static Building describe(ServerPlayer p, ServerLevel level, House h) {
        HouseData.House home = home(p, level, h.interior);
        String kind = home != null && h.kind.equals(BuildingRules.BUILDING) ? BuildingRules.HOUSE : h.kind;
        boolean plain = kind.equals(BuildingRules.HOUSE) || kind.equals(BuildingRules.BUILDING);
        Component what = Component.translatable(home != null && kind.equals(BuildingRules.HOUSE) ? "exile_core.building.home"
                : (plain ? "exile_core.building." : "exile_core.room.") + kind);
        return new Building(h.key, what, owner(p, level, h, home));
    }

    private static Component owner(ServerPlayer p, ServerLevel level, House h, HouseData.House home) {
        UUID owner = home != null ? home.owner : lockOwner(level, h);
        if (owner != null && Characters.is(p, owner)) return Component.translatable("exile_core.building.owner_you");
        Optional<Component> name = owner == null ? Optional.empty() : name(level, owner);
        if (name.isPresent()) return ownedBy(name.get());
        for (Landlord l : LANDLORDS) {
            Optional<Component> of = l.of(level, h.interior, h.kind);
            if (of.isPresent()) return ownedBy(of.get());
        }
        return Component.translatable("exile_core.building.owner_none");
    }

    /** The home these cells hold the bed of, the player's own when it is one of them; a lodging is no home of theirs here. */
    private static HouseData.House home(ServerPlayer p, ServerLevel level, Set<Pos> interior) {
        String dim = level.dimension().location().toString();
        HouseData.House found = null;
        for (HouseData.House h : HouseData.get(level.getServer()).all()) {
            if (h.lodging || !dim.equals(h.dimension) || h.bed == null || !interior.contains(pos(h.bed))) continue; // a rented room isn't the inn
            if (Characters.is(p, h.owner)) return h;
            found = h;
        }
        return found;
    }

    private static UUID lockOwner(ServerLevel level, House h) {
        for (Pos d : h.doors) {
            if (level.getChunkSource().getChunkNow(d.x() >> 4, d.z() >> 4) == null) continue;
            Optional<LockRecord> lock = Locks.at(level, new BlockPos(d.x(), d.y(), d.z()));
            if (lock.isPresent()) return lock.get().owner();
        }
        return null;
    }

    /** A character's name, awake or asleep, an account's, or that of someone standing in the level. */
    static Optional<Component> name(ServerLevel level, UUID id) {
        MinecraftServer server = level.getServer();
        ServerPlayer awake = Characters.awake(server, id);
        if (awake != null) return Optional.of(Component.literal(Characters.name(awake)));
        Optional<Component> asleep = SleeperRegister.get(server).sleeper(id).filter(s -> !s.name().isEmpty())
                .map(s -> Component.literal(s.name()));
        if (asleep.isPresent()) return asleep;
        Entity e = level.getEntity(id);
        if (e != null) return Optional.of(e.getName());
        if (server.getProfileCache() == null) return Optional.empty();
        return server.getProfileCache().get(Characters.account(server, id)).map(GameProfile::getName).map(Component::literal);
    }

    private static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
}
