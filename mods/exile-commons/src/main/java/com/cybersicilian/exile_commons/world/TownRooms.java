package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.house.ChunkStamps;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Rebuilds the room ledger from doors in loaded town ground, and the tier features standing on it ({@link TownFeatures});
 * public for the growth lane's GameTests (#2450). Each bedroom goes to whoever sleeps in it (docs/houses.md § Whose room).
 *
 * <p>The structural block/door/room survey is cached per town against {@link ChunkStamps} (#3419): while no chunk in
 * the town box has changed and the town's radius is unchanged, {@link #refresh} skips the block/flood-fill scan and
 * runs only the cheap housing and workroom assignment. A clean survey is still redone every {@link #SURVEY_MAX_TICKS},
 * for what its room types take from no block (animals in a stable, the season's cold in a cellar).
 */
public final class TownRooms {
    private TownRooms() {}

    /** How often the ledger is rebuilt, in ticks ({@code DailyTick}). */
    public static final int EVERY_TICKS = 1200;
    /** The longest a clean survey stands, in ticks: one in five rebuilds looks again (#3419). */
    static final int SURVEY_MAX_TICKS = 5 * EVERY_TICKS;

    static boolean builder(net.minecraft.server.MinecraftServer server, SettlementData.Town town, String perk) {
        for (var player : server.getPlayerList().getPlayers())
            if (!player.isSpectator() && town.member(player)
                    && com.cybersicilian.exile_core.skills.ExileSkills.has(player,perk))return true;
        return false;
    }

    private record SurveyCache(ResourceKey<Level> dimension, int radius, int minCx, int minCz, int maxCx, int maxCz,
                               long stamp, long at, Set<String> features, @javax.annotation.Nullable BlockPos petBed,
                               Map<RoomType, Integer> counts, List<SettlementData.Town.PlacedRoom> placed,
                               @javax.annotation.Nullable BlockPos tavern, List<Bedroom> bedrooms) {
        boolean valid(ServerLevel level, int townRadius, int minCx, int minCz, int maxCx, int maxCz) {
            return dimension == level.dimension() && radius == townRadius && level.getGameTime() - at < SURVEY_MAX_TICKS
                    && this.minCx == minCx && this.minCz == minCz && this.maxCx == maxCx && this.maxCz == maxCz
                    && ChunkStamps.unchangedBox(level, minCx, minCz, maxCx, maxCz, stamp);
        }
    }

    private static final Map<String, SurveyCache> SURVEY_CACHE = new HashMap<>();
    private static long cacheHits, cacheMisses, lastScanNanos;

    /**
     * A building the town raised for a purpose (Exile Command's commissions, docs/commissions.md): every room with a
     * cell inside {@code box} counts as each of {@code types}, whatever else it reads as.
     */
    public record Deed(net.minecraft.world.level.levelgen.structure.BoundingBox box, Set<RoomType> types) {
    }

    /** Who names a town's deeds. Deeds are read when the town's ground is surveyed, so one must stand before its walls do. */
    public static volatile java.util.function.BiFunction<ServerLevel, SettlementData.Town, List<Deed>> deeds = (level, town) -> List.of();

    public static void clearCache() {
        SURVEY_CACHE.clear();
        cacheHits = 0;
        cacheMisses = 0;
        lastScanNanos = 0;
    }

    public static long cacheHits() { return cacheHits; }
    public static long cacheMisses() { return cacheMisses; }
    public static long lastScanNanos() { return lastScanNanos; }

    /** Whether every chunk of the town's ground is loaded, so a rebuild sees all of it; until then it keeps the old count. */
    public static boolean loaded(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        int minX = town.center.getX() - r, maxX = town.center.getX() + r;
        int minZ = town.center.getZ() - r, maxZ = town.center.getZ() + r;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++)
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++)
                if (!level.hasChunk(cx, cz)) return false;
        return true;
    }

    public static void refresh(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        int minX = town.center.getX() - r, maxX = town.center.getX() + r;
        int minZ = town.center.getZ() - r, maxZ = town.center.getZ() + r;
        int minY = Math.max(level.getMinBuildHeight(), town.center.getY() - r);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, town.center.getY() + r);
        // Never replace a complete ledger with an incomplete view of an unloaded town.
        if (!loaded(level, town)) return;

        int minCx = minX >> 4, maxCx = maxX >> 4;
        int minCz = minZ >> 4, maxCz = maxZ >> 4;
        int townRadius = town.radius();
        String cacheKey = town.dimension + "@" + town.center.asLong();
        SurveyCache cached = SURVEY_CACHE.get(cacheKey);
        Set<String> features;
        BlockPos petBed;
        Map<RoomType, Integer> counts;
        List<SettlementData.Town.PlacedRoom> placed;
        BlockPos tavern;
        List<Bedroom> bedrooms;

        if (cached != null && cached.valid(level, townRadius, minCx, minCz, maxCx, maxCz)) {
            cacheHits++;
            features = cached.features;
            petBed = cached.petBed;
            counts = cached.counts;
            placed = new ArrayList<>(cached.placed);
            tavern = cached.tavern;
            bedrooms = cached.bedrooms;
        } else {
            cacheMisses++;
            long t0 = System.nanoTime();
            long stamp = ChunkStamps.version(level);
            List<BlockPos> doors = new ArrayList<>();
            features = new HashSet<>();   // tier features standing on town ground (#29)
            petBed = null;   // the first pet bed found, where a stray comes to (#1181)
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    var chunk = level.getChunk(cx, cz);
                    for (int sy = level.getSectionIndex(minY); sy <= level.getSectionIndex(maxY); sy++) {
                        var section = chunk.getSection(sy);
                        if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof DoorBlock || TownFeatures.of(s) != null)) continue;
                        int y0 = level.getSectionYFromSectionIndex(sy) << 4;
                        for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++)
                            for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++)
                                for (int y = Math.max(minY, y0); y <= Math.min(maxY, y0 + 15); y++) {
                                    var state = chunk.getBlockState(at.set(x, y, z));
                                    if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                                            && town.contains(level, at)) doors.add(at.immutable());
                                    String feature = TownFeatures.of(state);
                                    if (feature != null && town.contains(level, at) && TownFeatures.sited(level, at, feature)) {
                                        features.add(feature);
                                        if (feature.equals(com.cybersicilian.exile_commons.town.Strays.BED) && petBed == null) petBed = at.immutable();
                                    }
                                }
                    }
                }
            }
            doors.sort(Comparator.comparingLong(BlockPos::asLong));
            counts = new EnumMap<>(RoomType.class);
            bedrooms = new ArrayList<>();   // in the order spare homes are handed out
            tavern = null;
            Set<Pos> visited = new HashSet<>();
            HomeScore.HouseRoom hall=null;
            var homes=new ArrayList<List<HomeScore.HouseRoom>>();
            var bedroomIndex=new ArrayList<Integer>();
            LevelBlockGrid grid = new LevelBlockGrid(level);
            placed = new ArrayList<>();
            int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            List<Deed> deeded = deeds.apply(level, town);
            for (BlockPos door : doors) for (int[] side : sides) {
                Pos seed = new Pos(door.getX() + side[0], door.getY(), door.getZ() + side[1]);
                if (visited.contains(seed) || grid.kind(seed.x(), seed.y(), seed.z()) != com.cybersicilian.exile.rules.BlockGrid.Kind.OPEN) continue;
                RoomScan.Room first = RoomScan.scan(grid, seed, RoomScan.DEFAULT_MAX_VOLUME);
                visited.addAll(first.interior());
                if (!first.enclosed()) continue;
                HouseScan.House house = HouseScan.fromFirst(grid, first, RoomScan.DEFAULT_MAX_VOLUME);
                List<HomeScore.HouseRoom> scores = new ArrayList<>();
                List<RoomScan.Room> kept = new ArrayList<>();
                List<Integer> placedAt = new ArrayList<>();
                for (RoomScan.Room room : house.rooms()) {
                    visited.addAll(room.interior());
                    if (room.interior().stream().noneMatch(p -> town.contains(level, new BlockPos(p.x(), p.y(), p.z())))) continue;
                    if (!HomeScore.problems(room).isEmpty()) continue;
                    var typed = ExileServices.roomTyper().type(RoomSummaries.of(level, room), 0,
                            town.dimension, HouseScan.bounds(room));
                    RoomType type = typed == null ? RoomType.UNKNOWN : RoomType.byId(typed.type());
                    if (type == null) type = RoomType.UNKNOWN;
                    // A specialised room counts as its parent too: a smithy is a workshop to the town's smith (2026-12-09).
                    // A room of a building the town raised for a purpose counts as that purpose's room too, and is
                    // found as one, however its furniture reads.
                    Set<RoomType> counted = java.util.EnumSet.noneOf(RoomType.class);
                    for (RoomType t = type; t != null; t = t.parent()) counted.add(t);
                    for (Deed deed : deeded) {
                        if (room.interior().stream().noneMatch(c -> deed.box().isInside(c.x(), c.y(), c.z()))) continue;
                        RoomType read = type;
                        if (deed.types().stream().noneMatch(read::is)) type = deed.types().iterator().next();
                        for (RoomType d : deed.types()) for (RoomType t = d; t != null; t = t.parent()) counted.add(t);
                    }
                    for (RoomType t : counted) counts.merge(t, 1, Integer::sum);
                    placed.add(box(type.id(), room));
                    if (type == RoomType.TAVERN && tavern == null) tavern = floor(room);
                    scores.add(new HomeScore.HouseRoom(type.id(), HomeScore.houseRoomScore(room, 0),
                            HomeScore.bedroomProblems(room).isEmpty()));
                    var scored=scores.getLast();
                    if(type.id().endsWith("_hall") && !scored.bed()
                            && com.cybersicilian.exile_core.skills.ConstructionCraftPerks.isGrandHall(room.interior().size())
                            && (hall==null || scored.score()>hall.score()))hall=scored;
                    kept.add(room);
                    placedAt.add(placed.size() - 1);
                }
                for (int j = 0; j < scores.size(); j++) {
                    if (!scores.get(j).bed())continue;
                    homes.add(scores);
                    bedroomIndex.add(j);
                    double own=ownValue(scores,j);
                    bedrooms.add(new Bedroom(placedAt.get(j), kept.get(j).interior(), own,own,bedsIn(level, kept.get(j))));
                }
            }
            // Cache both values. A charter member joining or leaving never invalidates the building survey.
            if(hall!=null)for(int i=0;i<bedrooms.size();i++) {
                var b=bedrooms.get(i);
                var total=HomeScore.withHall(homes.get(i),bedroomIndex.get(i),hall);
                bedrooms.set(i,new Bedroom(b.placed(),b.interior(),b.value(),total,b.beds()));
            }
            lastScanNanos = System.nanoTime() - t0;
            SURVEY_CACHE.put(cacheKey, new SurveyCache(level.dimension(), townRadius, minCx, minCz, maxCx, maxCz,
                    stamp, level.getGameTime(), Set.copyOf(features), petBed, Map.copyOf(counts), List.copyOf(placed), tavern, List.copyOf(bedrooms)));
        }
        TownFeatures.report(town.settlement.features, features);
        town.petBed = petBed;
        town.tavern = tavern;
        town.settlement.rooms.clear();
        town.settlement.rooms.putAll(counts);
        // Each bedroom is its sleeper's (docs/houses.md § Whose room): a person's home is the room their bed stands in,
        // valued as that room and the house's shared rooms. The grown are placed first, so a child in their parents'
        // room never holds it. Every settler needs a bed of their own (Ian, 2026-12-11): one whose body is about and has
        // no bed is unhoused. Only one whose body is away and whose bed was never recorded takes a spare room in order.
        boolean shared=builder(level.getServer(),town,com.cybersicilian.exile_core.skills.ConstructionCraftPerks.GRAND_HALL);
        List<Townsperson> people = new ArrayList<>(town.settlement.people);
        long day = town.settlement.day;
        people.sort(Comparator.comparing((Townsperson p) -> p.isChild(day) || p.livesAtHome(day)).thenComparing(p -> p.id));
        java.util.UUID[] owner = new java.util.UUID[bedrooms.size()];
        // A bunkroom's verb (Take In Hands, #3198) lodges one hand in each of its beds: it is nobody's own room, and
        // it stays open to newcomers until every bed is slept in. Any other bedroom houses its first sleeper's household.
        boolean[] lodge = new boolean[bedrooms.size()];
        int[] sleepers = new int[bedrooms.size()];
        for (int i = 0; i < bedrooms.size(); i++)
            lodge[i] = com.cybersicilian.exile_commons.town.RoomVerbs.lodges(RoomType.byId(placed.get(bedrooms.get(i).placed()).type()));
        List<Townsperson> unplaced = new ArrayList<>();
        for (Townsperson person : people) {
            BlockPos bed = bedOf(level, person);
            int b = bed == null ? -1 : find(bedrooms, bed);
            if (b < 0) {
                if ((bed == null && person.post == null && level.getEntity(person.id) instanceof TownspersonEntity)
                        || (bed != null && town.settlement.crew.arrivals().contains(person.id))) {
                    person.housed = false;   // here, and no bed of their own
                    person.homeValue = 0;
                } else unplaced.add(person);
                continue;
            }
            person.housed = true;
            person.homeValue = bedrooms.get(b).worth(shared);
            sleepers[b]++;
            if (owner[b] == null && !lodge[b]) owner[b] = person.id;
        }
        int next = 0;
        for (Townsperson person : unplaced) {
            while (next < bedrooms.size() && !open(bedrooms.get(next), lodge[next], sleepers[next], owner[next])) next++;
            person.housed = next < bedrooms.size();
            person.homeValue = person.housed ? bedrooms.get(next).worth(shared) : 0;
            if (!person.housed) continue;
            sleepers[next]++;
            if (!lodge[next]) owner[next] = person.id;
        }
        int free = 0;
        for (int i = 0; i < bedrooms.size(); i++) {
            SettlementData.Town.PlacedRoom room = placed.get(bedrooms.get(i).placed());
            int places = lodge[i] ? Math.max(0, Math.max(1, bedrooms.get(i).beds()) - sleepers[i]) : owner[i] == null ? 1 : 0;
            free += places;
            placed.set(bedrooms.get(i).placed(), new SettlementData.Town.PlacedRoom(room.type(), room.min(), room.max(),
                    places > 0, owner[i]));
        }
        // A town that takes nobody in (Settlement.SHUT: one that fell, #2328) offers no bedroom, whatever stands.
        town.settlement.freeBedrooms = com.cybersicilian.exile_commons.town.Settlement.SHUT.test(town.settlement)
                ? 0 : town.settlement.crew.vacancies(town.settlement, free);
        // A standing order can precede the room. Staff it only after a complete, successful survey.
        if (town.settlement.crew.active() && !town.settlement.jobs.isEmpty()) {
            town.settlement.restaff(DailyTick.professions);
            DailyTick.dress(level, town);
        }
        ownWorkrooms(town, placed, bedrooms);
        int beds = bedrooms.stream().mapToInt(Bedroom::beds).sum();
        int idle = (int) town.settlement.people.stream().filter(p -> p.post == null).count();
        town.surveyedBeds = beds;
        town.settlement.freeBeds = Math.max(0, beds - idle);
        town.placedRooms = List.copyOf(placed);
        if (!placed.isEmpty() && !town.lastDay.containsKey("cried:first_room")) {
            placed.stream().map(room -> com.cybersicilian.exile_commons.room.RoomType.byId(room.type()))
                    .filter(type -> type != null && type != com.cybersicilian.exile_commons.room.RoomType.UNKNOWN)
                    .findFirst()
                    .ifPresent(type -> TownCrier.firstRoom(level, town, type));
        }
    }

    /**
     * A shop, forge or kitchen is its worker's (docs/houses.md § Whose room, 2026-12-11): each workroom no bed makes a
     * bedroom goes to one grown townsperson whose trade works in that kind of room (a smithy is a workshop to a smith),
     * one room each, the longest-standing claim first by id so a room keeps its keeper from survey to survey. Their
     * shop keeps its goods on that room's shelves first ({@link TownStock#sellFrom}), and they talk about it as theirs.
     */
    private static void ownWorkrooms(SettlementData.Town town, List<SettlementData.Town.PlacedRoom> placed, List<Bedroom> bedrooms) {
        Set<Integer> beds = new HashSet<>();
        for (Bedroom b : bedrooms) beds.add(b.placed());
        long day = town.settlement.day;
        List<Townsperson> workers = town.settlement.people.stream()
                .filter(p -> p.profession != null && !p.isChild(day) && p.post == null)
                .sorted(Comparator.comparing((Townsperson p) -> p.id)).toList();
        java.util.Map<java.util.UUID, SettlementData.Town.PlacedRoom> own = new java.util.HashMap<>();
        for (int i = 0; i < placed.size(); i++) {
            SettlementData.Town.PlacedRoom room = placed.get(i);
            if (beds.contains(i) || room.owner() != null) continue;
            RoomType type = RoomType.byId(room.type());
            if (type == null) continue;
            for (Townsperson p : workers) {
                if (own.containsKey(p.id) || !worksIn(p.profession, type)) continue;
                SettlementData.Town.PlacedRoom theirs = new SettlementData.Town.PlacedRoom(room.type(), room.min(), room.max(), false, p.id);
                placed.set(i, theirs);
                own.put(p.id, theirs);
                break;
            }
        }
        town.workrooms = java.util.Map.copyOf(own);
    }

    /** Whether a trade's work is done in a room of this type, or of a type it specialises. */
    static boolean worksIn(String profession, RoomType type) {
        com.cybersicilian.exile_commons.town.Profession job = DailyTick.professions.get(profession);
        if (job == null || job.workRoom() == null) return false;
        for (RoomType t = type; t != null; t = t.parent()) if (t == job.workRoom()) return true;
        return false;
    }

    /** Whether a newcomer may still be given this bedroom: a lodging room with a bed to spare, or anyone else's unowned. */
    private static boolean open(Bedroom room, boolean lodge, int sleepers, java.util.UUID owner) {
        return lodge ? sleepers < Math.max(1, room.beds()) : owner == null;
    }

    /** A bedroom found by the survey: its place in the ledger, its cells, its worth to whoever sleeps there, its beds. */
    private record Bedroom(int placed, Set<Pos> interior, double value, double communal, int beds) {
        double worth(boolean shared) { return shared?communal:value; }
    }

    /** Beds in a room, one per sleeping place (the head of a bed, where its point of interest stands). */
    private static int bedsIn(ServerLevel level, RoomScan.Room room) {
        int[] b = HouseScan.bounds(room);
        if (b == null) return 0;
        BlockPos middle = new BlockPos((b[0] + b[3]) / 2, b[1], (b[2] + b[5]) / 2);
        int radius = Math.max(b[3] - b[0], b[5] - b[2]) / 2 + 1;
        return (int) level.getPoiManager().getInSquare(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME),
                        middle, radius, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                .filter(r -> room.interior().contains(new Pos(r.getPos().getX(), r.getPos().getY(), r.getPos().getZ())))
                .count();
    }

    /**
     * What bedroom {@code j} of a house is worth to its sleeper: the house's score counting that bedroom and the rooms
     * the house shares (kitchen, hall, workshop...), not the other bedrooms. A well-kept room of one's own lifts its
     * owner's home need; a neighbour's fine bedroom does nothing for them.
     */
    static double ownValue(List<HomeScore.HouseRoom> rooms, int j) {
        return HomeScore.ownValue(rooms, j);   // pure, in the rules library, so plain JUnit can test it
    }

    private static int find(List<Bedroom> bedrooms, BlockPos bed) {
        Pos p = new Pos(bed.getX(), bed.getY(), bed.getZ());
        for (int i = 0; i < bedrooms.size(); i++) if (bedrooms.get(i).interior().contains(p)) return i;
        return -1;
    }

    /** Where a townsperson sleeps: their body's bed when it is loaded, else the bed their town remembers. */
    @javax.annotation.Nullable
    static BlockPos bedOf(ServerLevel level, Townsperson person) {
        if (level.getEntity(person.id) instanceof TownspersonEntity e && e.bed() != null) return e.bed();
        return person.bed == null ? null : BlockPos.of(person.bed);
    }

    /**
     * True when {@code bed} stands in a bedroom the last survey gave to someone other than {@code who}: a room a
     * newcomer passes over while a free one is to be had, and one a player can't give away.
     */
    static boolean othersRoom(SettlementData.Town town, BlockPos bed, java.util.UUID who) {
        for (SettlementData.Town.PlacedRoom r : town.placedRooms) {
            if (r.owner() != null && !r.owner().equals(who) && r.holds(bed)) return true;
        }
        return false;
    }

    /** A room's interior as a box. */
    private static SettlementData.Town.PlacedRoom box(String type, RoomScan.Room room) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (Pos p : room.interior()) {
            x0 = Math.min(x0, p.x()); y0 = Math.min(y0, p.y()); z0 = Math.min(z0, p.z());
            x1 = Math.max(x1, p.x()); y1 = Math.max(y1, p.y()); z1 = Math.max(z1, p.z());
        }
        return new SettlementData.Town.PlacedRoom(type, new BlockPos(x0, y0, z0), new BlockPos(x1, y1, z1), false);
    }

    /** The lowest open spot nearest the middle of a room: somewhere to stand in it. */
    private static BlockPos floor(RoomScan.Room room) {
        double x = room.interior().stream().mapToInt(Pos::x).average().orElse(0);
        double z = room.interior().stream().mapToInt(Pos::z).average().orElse(0);
        return room.interior().stream().min(Comparator.comparingInt(Pos::y)
                        .thenComparingDouble(p -> (p.x() - x) * (p.x() - x) + (p.z() - z) * (p.z() - z)))
                .map(p -> new BlockPos(p.x(), p.y(), p.z())).orElseThrow();
    }
}
