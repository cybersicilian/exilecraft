package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.BuildingRules;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.world.Workplaces;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.storage.StockpilePileBlock;
import com.cybersicilian.exile_core.storage.StockpileStakeBlock;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Who owns what in a town (#1427, docs/crime/law.md § Ownership), from what Commons already knows. A resident's
 * bedroom (the room their bed stands in) is theirs; the rest of their house is its first sleeper's; a building with a
 * trade's work site and nobody sleeping in it is that worker's shop; a town building (hall, storehouse, tavern,
 * guardhouse, shrine...) and a stockpile are the settlement's. A player's home or rented room is nobody's here, and
 * nothing outside a town is owned. A wall, roof, floor, door or container belongs to the room it bounds.
 *
 * <p>Each town's map is built from its loaded doors, one house scan per door as the room ledger is, never loading a
 * chunk; it is kept a few minutes, rebuilt sooner when more of the town has loaded, and a lookup is a few hash reads.
 * Building it also fits the town's locks on its people's bedroom and front doors ({@link Locks#fitTownLock}), so
 * breaking into a house is a break-in, not only vandalism. The doors of an inn, the market hall, a shrine and a
 * clinic stay nobody's, so they never lock at night.
 */
final class Ownership {
    /** How strongly a cell is held: a player's room beats a bedroom beats a house or shop beats the town; OPEN only marks an open door. */
    static final int OPEN = 0, TOWN = 1, HOUSE = 2, BEDROOM = 3, PLAYER = 4;
    /** Ticks a town's map stands; the least between rebuilds as the town loads; how often the town's chunks are counted. */
    static final long STALE_TICKS = 6000, REBUILD_GAP = 600, RECOUNT_TICKS = 100;

    /** Who holds a cell, and how strongly; a null owner is nobody's (a player's room, an open door). */
    record Deed(UUID owner, int rank) {}

    /** One town's cells, as built at game time {@code builtAt} from {@code loaded} chunks. */
    private static final class TownMap {
        final Map<Long, Deed> cells = new HashMap<>();
        final long builtAt;
        final int loaded;
        long countedAt;

        TownMap(long builtAt, int loaded) {
            this.builtAt = builtAt;
            this.loaded = loaded;
            this.countedAt = builtAt;
        }
    }

    private static final Map<UUID, TownMap> MAPS = new HashMap<>();
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Ownership() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> MAPS.clear());
    }

    /** Drops a town's map, so the next lookup rebuilds it (a room changed hands). */
    static void forget(UUID town) {
        MAPS.remove(town);
    }

    /** Who owns the block at {@code pos}: a townsperson, or the settlement; empty for a player's place or outside towns. */
    static Optional<UUID> ownerOf(ServerLevel level, BlockPos pos) {
        return deed(level, pos).map(Deed::owner);
    }

    /** The deed on {@code pos} when someone owns it: its room's, else the town's for a stockpile in town. */
    static Optional<Deed> deed(ServerLevel level, BlockPos pos) {
        SettlementData.Town town = SettlementData.get(level.getServer()).townAt(level, pos).orElse(null);
        if (town == null || players(level, pos)) return Optional.empty();
        Deed best = roomDeed(map(level, town), pos);
        var holder = com.cybersicilian.exile_core.api.ExileServices.stockpiles().stockpileOwner(level, pos);
        if (best == null && holder.isPresent()) return Optional.of(new Deed(holder.get(), HOUSE));
        if (best == null && (stockpile(level.getBlockState(pos).getBlock())
                || com.cybersicilian.exile_core.api.ExileServices.stockpiles().isUnownedStockpile(level, pos))) {
            return Optional.of(new Deed(town.settlement.id, TOWN));
        }
        return best == null || best.owner() == null ? Optional.empty() : Optional.of(best);
    }

    /** True when {@code pos} is in, or bounds, a room someone owns (a burglary's ground, not a stockpile in the open). */
    static boolean inRoom(ServerLevel level, BlockPos pos) {
        SettlementData.Town town = SettlementData.get(level.getServer()).townAt(level, pos).orElse(null);
        if (town == null || players(level, pos)) return false;
        Deed d = roomDeed(map(level, town), pos);
        return d != null && d.owner() != null;
    }

    /** A player's home, or the room they rent (Core's HouseData): never the law's. */
    private static boolean players(ServerLevel level, BlockPos pos) {
        return HouseData.get(level.getServer()).ownerAt(level.dimension().location().toString(), pos).isPresent();
    }

    /** The cell's own deed, else the strongest of its six neighbours' (a wall, door or chest bounds its room); null for none. */
    private static Deed roomDeed(TownMap map, BlockPos pos) {
        Deed here = map.cells.get(pos.asLong());
        if (here != null) return here;
        Deed best = null;
        for (Direction d : Direction.values()) {
            Deed n = map.cells.get(pos.relative(d).asLong());
            if (n != null && n.rank() > OPEN && (best == null || n.rank() > best.rank())) best = n;
        }
        return best;
    }

    /**
     * The owner's name as players see it: the town's for a settlement; a townsperson's own name, else their trade
     * and town ("the farmer of Ashby"), as the location tag names them.
     */
    static Optional<Component> name(ServerLevel level, UUID owner) {
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> own = data.town(owner);
        if (own.isPresent()) return Optional.of(Component.literal(own.get().settlement.name));
        for (SettlementData.Town t : data.towns()) {
            Optional<Townsperson> p = t.settlement.person(owner);
            if (p.isEmpty()) continue;
            Component its = Component.literal(t.settlement.name);
            String trade = p.get().profession;
            if (level.getEntity(owner) instanceof TownspersonEntity e) {
                if (e.hasCustomName() || e.outfit().isEmpty()) return Optional.of(e.getName());
                trade = e.outfit();
            }
            if (trade == null || trade.isEmpty()) return Optional.of(its);
            return Optional.of(Component.translatable("exile_commons.building.trade_of",
                    Component.translatable("exile_commons.trade." + trade), its));
        }
        return Optional.empty();
    }

    private static boolean stockpile(Block b) {
        return b instanceof StockpilePileBlock || b instanceof StockpileStakeBlock;
    }

    // ---- the town's map ---------------------------------------------------------------------------------------------

    private static TownMap map(ServerLevel level, SettlementData.Town town) {
        long now = level.getGameTime();
        TownMap m = MAPS.get(town.settlement.id);
        if (m != null && now - m.builtAt < STALE_TICKS && now >= m.builtAt) {
            if (now - m.countedAt < RECOUNT_TICKS || now - m.builtAt < REBUILD_GAP) return m;
            m.countedAt = now;
            if (loadedChunks(level, town) <= m.loaded) return m;
        }
        m = build(level, town);
        MAPS.put(town.settlement.id, m);
        return m;
    }

    private static int loadedChunks(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS, n = 0;
        for (int cx = (town.center.getX() - r) >> 4; cx <= (town.center.getX() + r) >> 4; cx++)
            for (int cz = (town.center.getZ() - r) >> 4; cz <= (town.center.getZ() + r) >> 4; cz++)
                if (level.getChunkSource().getChunkNow(cx, cz) != null) n++;
        return n;
    }

    /** Scans the town's loaded houses, door by door, and deeds their rooms. */
    private static TownMap build(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        int minX = town.center.getX() - r, maxX = town.center.getX() + r;
        int minZ = town.center.getZ() - r, maxZ = town.center.getZ() + r;
        int minY = Math.max(level.getMinBuildHeight(), town.center.getY() - r);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, town.center.getY() + r);
        List<BlockPos> doors = new ArrayList<>();
        int loaded = 0;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                loaded++;
                doorsIn(level, town, chunk, new int[] {minX, minY, minZ, maxX, maxY, maxZ}, doors);
            }
        }
        doors.sort(Comparator.comparingLong(BlockPos::asLong));
        TownMap map = new TownMap(level.getGameTime(), loaded);
        BlockGrid grid = new LoadedGrid(level, new LevelBlockGrid(level));
        Map<Long, Townsperson> beds = beds(level, town);
        Set<Pos> visited = new HashSet<>();
        for (BlockPos door : doors) {
            for (int[] side : SIDES) {
                Pos seed = new Pos(door.getX() + side[0], door.getY(), door.getZ() + side[1]);
                if (visited.contains(seed) || grid.kind(seed.x(), seed.y(), seed.z()) != BlockGrid.Kind.OPEN) continue;
                RoomScan.Room first = RoomScan.scan(grid, seed, RoomScan.DEFAULT_MAX_VOLUME);
                visited.addAll(first.interior());
                if (!first.enclosed()) continue;
                HouseScan.House house = HouseScan.fromFirst(grid, first, RoomScan.DEFAULT_MAX_VOLUME);
                for (RoomScan.Room room : house.rooms()) visited.addAll(room.interior());
                if (house.valid()) deed(level, town, house, beds, map);
            }
        }
        return map;
    }

    /** The lower halves of the doors in a chunk, within the town's box and ground. */
    private static void doorsIn(ServerLevel level, SettlementData.Town town, LevelChunk chunk, int[] box, List<BlockPos> out) {
        int minX = box[0], minY = box[1], minZ = box[2], maxX = box[3], maxY = box[4], maxZ = box[5];
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int sy = level.getSectionIndex(minY); sy <= level.getSectionIndex(maxY); sy++) {
            var section = chunk.getSection(sy);
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof DoorBlock)) continue;
            int y0 = level.getSectionYFromSectionIndex(sy) << 4;
            for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++)
                for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++)
                    for (int y = Math.max(minY, y0); y <= Math.min(maxY, y0 + 15); y++) {
                        var state = chunk.getBlockState(at.set(x, y, z));
                        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                                && town.contains(level, at)) out.add(at.immutable());
                    }
        }
    }

    /** Where each of the town's people sleeps: their bed as their body knows it, else as last seen. Grown first. */
    private static Map<Long, Townsperson> beds(ServerLevel level, SettlementData.Town town) {
        LawData law = LawData.get(level.getServer());
        List<Townsperson> people = new ArrayList<>(town.settlement.people);
        long day = town.settlement.day;
        people.sort(Comparator.comparing((Townsperson p) -> p.isChild(day)).thenComparing(p -> p.id));
        Map<Long, Townsperson> out = new HashMap<>();
        for (Townsperson p : people) {
            BlockPos bed = level.getEntity(p.id) instanceof TownspersonEntity e ? e.bed() : null;
            if (bed != null) law.bed(p.id, bed);
            Optional<BlockPos> known = bed != null ? Optional.of(bed)
                    : p.bed != null ? Optional.of(BlockPos.of(p.bed)) : law.bed(p.id);   // their town's record, else the law's
            known.ifPresent(b -> out.putIfAbsent(b.asLong(), p));
        }
        return out;
    }

    /** Deeds one house's rooms (BuildingRules: a civic building is the town's, a lived-in one its sleepers'). */
    private static void deed(ServerLevel level, SettlementData.Town town, HouseScan.House house,
                             Map<Long, Townsperson> beds, TownMap map) {
        List<String> types = new ArrayList<>();
        List<RoomScan.Room> rooms = new ArrayList<>();
        Map<RoomScan.Room, Townsperson> sleeper = new IdentityHashMap<>();
        for (RoomScan.Room room : house.rooms()) {
            if (playersRoom(level, room)) {
                claim(map, room, null, PLAYER);
                for (Pos d : room.doors()) unlock(level, d);   // the town's lock never keeps a player out of their room
                continue;
            }
            rooms.add(room);
            types.add(RoomTypeRules.classify(RoomSummaries.of(level, room)).best().id());
            for (Pos b : bedsIn(room)) {
                Townsperson t = beds.get(new BlockPos(b.x(), b.y(), b.z()).asLong());
                if (t != null) sleeper.putIfAbsent(room, t);
            }
        }
        String kind = BuildingRules.kind(types);
        boolean open = LawRules.openDoors(kind);
        if (!BuildingRules.civic(kind) && !sleeper.isEmpty()) {
            Townsperson head = sleeper.values().stream().min(Comparator.comparing(p -> p.id)).orElseThrow();
            LockTier tier = LawRules.lockTier(town.settlement.population());
            Set<Pos> locked = new HashSet<>();
            for (RoomScan.Room room : rooms) {
                Townsperson own = sleeper.get(room);
                claim(map, room, own != null ? own.id : head.id, own != null ? BEDROOM : HOUSE);
                if (own != null) for (Pos d : room.doors()) if (locked.add(d)) lock(level, d, own.id, tier);
            }
            if (open) {   // an inn its keeper sleeps in: bedrooms lock, the way in and the common rooms never do
                for (RoomScan.Room room : rooms) if (!sleeper.containsKey(room)) openAll(level, map, room.doors(), locked);
                openAll(level, map, house.frontDoors(), locked);
            } else {
                for (Pos d : house.frontDoors()) if (locked.add(d)) lock(level, d, head.id, tier);
            }
            return;
        }
        Optional<Townsperson> keeper = BuildingRules.civic(kind) ? Optional.empty() : keeper(level, town, house);
        UUID owner = keeper.map(k -> k.id).orElse(null);
        int rank = HOUSE;
        if (owner == null && !BuildingRules.HOUSE.equals(kind) && !BuildingRules.BUILDING.equals(kind)) {
            owner = town.settlement.id;
            rank = TOWN;
        }
        if (owner == null) {   // an empty house or a shed that tells nothing: nobody's, and a moved-out tenant's lock comes off
            for (RoomScan.Room room : rooms) for (Pos d : room.doors()) unlock(level, d);
            return;
        }
        for (RoomScan.Room room : rooms) claim(map, room, owner, rank);
        if (open) for (RoomScan.Room room : rooms) openAll(level, map, room.doors(), Set.of());
    }

    /** Opens each door not in {@code locked} and takes any town lock off it. */
    private static void openAll(ServerLevel level, TownMap map, List<Pos> doors, Set<Pos> locked) {
        for (Pos d : doors) {
            if (locked.contains(d)) continue;
            open(map, d);
            unlock(level, d);
        }
    }

    /** Deeds a room's cells and doors to {@code owner}, unless a stronger deed holds them. */
    private static void claim(TownMap map, RoomScan.Room room, UUID owner, int rank) {
        Deed deed = new Deed(owner, rank);
        for (Pos p : room.interior()) put(map, p, deed);
        for (Pos p : room.doors()) {
            put(map, p, deed);
            put(map, p.offset(0, 1, 0), deed);
        }
    }

    private static void put(TownMap map, Pos p, Deed deed) {
        long key = BlockPos.asLong(p.x(), p.y(), p.z());
        Deed was = map.cells.get(key);
        if (was == null || deed.rank() > was.rank()) map.cells.put(key, deed);
    }

    /** An inn's or a hall's door: nobody's, so it never locks (a player's own room still wins). */
    private static void open(TownMap map, Pos door) {
        for (Pos p : List.of(door, door.offset(0, 1, 0))) {
            long key = BlockPos.asLong(p.x(), p.y(), p.z());
            Deed was = map.cells.get(key);
            if (was == null || was.rank() != PLAYER) map.cells.put(key, new Deed(null, OPEN));
        }
    }

    /** A room with a bed a player calls home or rents ({@link Houses#isHomeBed}). */
    private static boolean playersRoom(ServerLevel level, RoomScan.Room room) {
        for (Pos b : bedsIn(room)) if (Houses.isHomeBed(level, new BlockPos(b.x(), b.y(), b.z()))) return true;
        return false;
    }

    private static List<Pos> bedsIn(RoomScan.Room room) {
        List<Pos> out = new ArrayList<>();
        for (RoomScan.Placed f : room.furniture()) {
            FurnitureSpec spec = f.spec();
            if (spec != null && "bed".equals(spec.category())) out.add(f.pos());
        }
        return out;
    }

    /** The first of the town's people whose trade has its work site in or beside the house. */
    private static Optional<Townsperson> keeper(ServerLevel level, SettlementData.Town town, HouseScan.House house) {
        int[] b = house.bounds();
        if (b == null) return Optional.empty();
        BlockPos middle = new BlockPos((b[0] + b[3]) / 2, b[1], (b[2] + b[5]) / 2);
        int radius = Math.max(b[3] - b[0], b[5] - b[2]) / 2 + 2;
        Set<Pos> interior = house.interior();
        List<PoiRecord> sites = level.getPoiManager().getInSquare(h -> true, middle, radius, PoiManager.Occupancy.ANY)
                .filter(r -> inOrBeside(interior, r.getPos())).toList();
        if (sites.isEmpty()) return Optional.empty();
        return town.settlement.people.stream().sorted(Comparator.comparing(p -> p.id))
                .filter(p -> p.profession != null && sites.stream()
                        .anyMatch(r -> Workplaces.INSTANCE.worksAt(p.profession, r.getPoiType())))
                .findFirst();
    }

    /** A work site may be a full block, which the room scan takes for part of the wall. */
    private static boolean inOrBeside(Set<Pos> interior, BlockPos p) {
        if (interior.contains(new Pos(p.getX(), p.getY(), p.getZ()))) return true;
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (interior.contains(new Pos(n.getX(), n.getY(), n.getZ()))) return true;
        }
        return false;
    }

    /**
     * Fits the town's lock on a door of {@code owner}'s, keyed by its lower half: none there yet, or the town's lock
     * of someone who has moved out. A player's lock is never touched.
     */
    private static void lock(ServerLevel level, Pos door, UUID owner, LockTier tier) {
        BlockPos key = doorKey(level, door);
        if (key == null) return;
        LockRecord fitted = fitted(level, key);
        if (fitted != null && (fitted.player() || !fitted.nightly() || fitted.owner().equals(owner))) return;
        Locks.fitTownLock(level, key, owner, tier);
    }

    /** Takes the town's lock off a door that is nobody's now; a player's lock, or any other, stays. */
    private static void unlock(ServerLevel level, Pos door) {
        BlockPos key = doorKey(level, door);
        if (key == null) return;
        LockRecord fitted = fitted(level, key);
        if (fitted != null && !fitted.player() && fitted.nightly()) Locks.remove(level, key);
    }

    /** The lock key of a door at {@code door} in a loaded chunk; null for none. */
    private static BlockPos doorKey(ServerLevel level, Pos door) {
        BlockPos at = new BlockPos(door.x(), door.y(), door.z());
        if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) return null;
        if (!(level.getBlockState(at).getBlock() instanceof DoorBlock)) return null;
        return Locks.key(level, at);
    }

    /** The lock fitted at {@code key}, read without fitting or clearing anything. */
    private static LockRecord fitted(ServerLevel level, BlockPos key) {
        LevelChunk chunk = level.getChunkAt(key);
        return chunk.hasData(Locks.LOCKS) ? chunk.getData(Locks.LOCKS).get(key.asLong()) : null;
    }

    /** A level's grid that never loads a chunk: what isn't loaded is open, so a room reaching into it isn't enclosed. */
    private record LoadedGrid(ServerLevel level, LevelBlockGrid grid) implements BlockGrid {
        private boolean loaded(int x, int z) { return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null; }

        @Override
        public Kind kind(int x, int y, int z) { return loaded(x, z) ? grid.kind(x, y, z) : Kind.OPEN; }

        @Override
        public FurnitureSpec furniture(int x, int y, int z) { return loaded(x, z) ? grid.furniture(x, y, z) : null; }

        @Override
        public boolean unworked(int x, int y, int z) { return loaded(x, z) && grid.unworked(x, y, z); }

        @Override
        public Step step(int x, int y, int z) { return loaded(x, z) ? grid.step(x, y, z) : Step.NONE; }
    }
}
