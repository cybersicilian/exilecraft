package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Rebuilds the room ledger from doors in loaded town ground, and the tier features standing on it ({@link TownFeatures}); public for the growth lane's GameTests (#2450). */
public final class TownRooms {
    private TownRooms() {}

    public static void refresh(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        int minX = town.center.getX() - r, maxX = town.center.getX() + r;
        int minZ = town.center.getZ() - r, maxZ = town.center.getZ() + r;
        int minY = Math.max(level.getMinBuildHeight(), town.center.getY() - r);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, town.center.getY() + r);
        // Never replace a complete ledger with an incomplete view of an unloaded town.
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++)
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++)
                if (!level.hasChunk(cx, cz)) return;

        List<BlockPos> doors = new ArrayList<>();
        Set<String> features = new HashSet<>();   // tier features standing on town ground (#29)
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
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
                                if (feature != null && town.contains(level, at) && TownFeatures.sited(level, at, feature)) features.add(feature);
                            }
                }
            }
        }
        TownFeatures.report(town.settlement.features, features);
        doors.sort(Comparator.comparingLong(BlockPos::asLong));
        var counts = new java.util.EnumMap<RoomType, Integer>(RoomType.class);
        List<Double> homes = new ArrayList<>();
        BlockPos tavern = null;
        Set<Pos> visited = new HashSet<>();
        LevelBlockGrid grid = new LevelBlockGrid(level);
        List<SettlementData.Town.PlacedRoom> placed = new ArrayList<>();
        List<Integer> bedroomAt = new ArrayList<>();   // indexes into placed, in the order homes are handed out
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (BlockPos door : doors) for (int[] side : sides) {
            Pos seed = new Pos(door.getX() + side[0], door.getY(), door.getZ() + side[1]);
            if (visited.contains(seed) || grid.kind(seed.x(), seed.y(), seed.z()) != com.cybersicilian.exile.rules.BlockGrid.Kind.OPEN) continue;
            RoomScan.Room first = RoomScan.scan(grid, seed, RoomScan.DEFAULT_MAX_VOLUME);
            visited.addAll(first.interior());
            if (!first.enclosed()) continue;
            HouseScan.House house = HouseScan.scan(grid, seed, RoomScan.DEFAULT_MAX_VOLUME);
            List<HomeScore.HouseRoom> scores = new ArrayList<>();
            int bedrooms = 0;
            for (RoomScan.Room room : house.rooms()) {
                visited.addAll(room.interior());
                if (room.interior().stream().noneMatch(p -> town.contains(level, new BlockPos(p.x(), p.y(), p.z())))) continue;
                if (!HomeScore.problems(room).isEmpty()) continue;
                var typed = ExileServices.roomTyper().type(RoomSummaries.of(level, room), 0,
                        town.dimension, HouseScan.bounds(room));
                RoomType type = typed == null ? RoomType.UNKNOWN : RoomType.byId(typed.type());
                if (type == null) type = RoomType.UNKNOWN;
                // A specialised room counts as its parent too: a smithy is a workshop to the town's smith (2026-12-09).
                for (RoomType t = type; t != null; t = t.parent()) counts.merge(t, 1, Integer::sum);
                placed.add(box(type.id(), room));
                if (type == RoomType.TAVERN && tavern == null) tavern = floor(room);
                boolean bed = HomeScore.bedroomProblems(room).isEmpty();
                if (bed) {
                    bedrooms++;
                    bedroomAt.add(placed.size() - 1);
                }
                scores.add(new HomeScore.HouseRoom(type.id(), HomeScore.houseRoomScore(room, 0), bed));
            }
            double score = HomeScore.houseScore(scores);
            for (int i = 0; i < bedrooms; i++) homes.add(score);
        }
        town.tavern = tavern;
        town.settlement.rooms.clear();
        town.settlement.rooms.putAll(counts);
        List<Townsperson> people = new ArrayList<>(town.settlement.people);
        people.sort(Comparator.comparing(p -> p.id));
        for (int i = 0; i < people.size(); i++) {
            Townsperson person = people.get(i);
            person.housed = i < homes.size();
            person.homeValue = person.housed ? homes.get(i) : 0;
        }
        town.settlement.freeBedrooms = Math.max(0, homes.size() - people.size());
        for (int i = people.size(); i < bedroomAt.size(); i++) {   // homes go to people in order: the rest are free
            SettlementData.Town.PlacedRoom free = placed.get(bedroomAt.get(i));
            placed.set(bedroomAt.get(i), new SettlementData.Town.PlacedRoom(free.type(), free.min(), free.max(), true));
        }
        town.placedRooms = List.copyOf(placed);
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
