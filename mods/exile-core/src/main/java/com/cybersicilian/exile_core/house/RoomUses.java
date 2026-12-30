package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.BuildingRules;
import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What the home rooms do (2026-12-09, Ian's card "home rooms, new verbs"), each through a system that already exists:
 * a meal's table effect lasts longer eaten in a dining room ({@code food/FoodEvents}); a book first read in a library
 * pays Reading twice ({@code event/NicheMakes}); a sink in a bathroom washes off grime and Soiled ({@code body/Grime});
 * an animal fed in a stable stays fed an extra day ({@code food/husbandry/Livestock}). Room types are Exile Commons'
 * ids, compared as strings, since Core does not see its enum. A room is found as the room card finds it: walls and the
 * sky bound it, and a room open on the sky counts only when built ({@link Buildings#built}).
 */
public final class RoomUses {
    public static final String DINING_ROOM = "dining_room", LIBRARY = "library", BATHROOM = "bathroom",
            STABLE = "stable", HUNTING_LODGE = "hunting_lodge";
    /** How much longer a table effect lasts eaten in a dining room. */
    public static final double DINING_EFFECT = 1.5;
    /** Reading XP for a book first read in a library, times the usual. */
    public static final double LIBRARY_READ = 2.0;
    /** Days a meal keeps an animal fed when it ate in a stable (one elsewhere, {@code Husbandry.FED_DAYS}). */
    public static final long STABLE_FED_DAYS = 2;

    private RoomUses() {}

    /** The room type round a player: the room card's while it stands, else one scan. "" outside any room. */
    public static String typeAt(ServerPlayer p) {
        String card = RoomCards.typeOf(p);
        return card != null ? card : typeAt(p.serverLevel(), p.blockPosition());
    }

    /** The room type round {@code pos} (an open cell: feet, an animal's place), by cached or fresh scan; "" outside any room. */
    public static String typeAt(ServerLevel level, BlockPos pos) {
        String cached = RoomCards.cachedType(level, pos);
        if (cached != null) return cached;
        RoomScan.Room room = roomAt(level, pos);
        if (room == null) return "";
        return ExileServices.roomTyper().type(RoomSummaries.of(level, room), System.currentTimeMillis(),
                level.dimension().location().toString(), null).type();
    }

    /** Test the actual enclosure, including changes to its walls since the visit. */
    public static boolean sharesRoom(ServerLevel level, BlockPos pos, BlockPos other) {
        if (other == null || !level.hasChunkAt(other)) return false;
        RoomScan.Room room = roomAt(level, pos);
        if (room == null) return false;
        Pos at = new Pos(other.getX(), other.getY(), other.getZ());
        return room.interior().contains(at) || room.interior().contains(at.offset(0,1,0));
    }

    /** Prefer a free bed in the house entered through the door. Otherwise find space for a guest pallet. */
    public static BlockPos guestBed(ServerLevel level, BlockPos door) {
        var state = level.getBlockState(door);
        var facing = state.getOptionalValue(net.minecraft.world.level.block.DoorBlock.FACING);
        if (facing.isEmpty()) return null;
        BlockPos floor = null;
        for (var direction : new net.minecraft.core.Direction[]{facing.get(), facing.get().getOpposite()}) {
            BlockPos entry = door.relative(direction);
            if (!level.hasChunkAt(entry)) continue;
            var room = roomAt(level, entry);
            if (room == null) continue;
            for (var cell : room.interior()) {
                var pos = new BlockPos(cell.x(), cell.y(), cell.z());
                if (!level.hasChunkAt(pos)) continue;
                var below = level.getBlockState(pos.below());
                var bed = below.getBlock() instanceof net.minecraft.world.level.block.BedBlock ? pos.below() : pos;
                var s = level.getBlockState(bed);
                if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                        && !s.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)
                        && s.getValue(net.minecraft.world.level.block.BedBlock.PART)
                                == net.minecraft.world.level.block.state.properties.BedPart.HEAD) return bed;
                if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                        && below.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                        && (floor == null || pos.distSqr(door) < floor.distSqr(door))) floor = pos;
            }
        }
        return floor;
    }

    /** Return empty on an incomplete survey. An empty occupant list requires a complete house. */
    public static java.util.Optional<java.util.List<net.minecraft.world.entity.LivingEntity>>
            occupants(ServerLevel level, BlockPos door) {
        if (!level.hasChunkAt(door)) return java.util.Optional.empty();
        var facing = level.getBlockState(door).getOptionalValue(net.minecraft.world.level.block.DoorBlock.FACING);
        if (facing.isEmpty()) return java.util.Optional.empty();
        var grid = new LoadedBlockGrid(level);
        for (var side : new net.minecraft.core.Direction[]{facing.get(), facing.get().getOpposite()}) {
            var entry = door.relative(side);
            if (!level.hasChunkAt(entry)) continue;
            var room = roomAt(level, entry);
            if (room == null) continue;
            var house = com.cybersicilian.exile.rules.HouseScan.fromFirst(grid, room, Buildings.ROOM_VOLUME,
                    Buildings.roofed(level));
            if (!house.valid() || !BuildingRules.built(house)) continue;
            var cells = house.interior();
            if (cells.stream().anyMatch(cell -> !level.hasChunkAt(new BlockPos(cell.x(), cell.y(), cell.z()))))
                return java.util.Optional.empty();
            var bounds = house.bounds();
            var box = new net.minecraft.world.phys.AABB(bounds[0], bounds[1], bounds[2],
                    bounds[3]+1, bounds[4]+1, bounds[5]+1);
            return java.util.Optional.of(level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    box, who -> {
                        var at = who.blockPosition();
                        var feet = new Pos(at.getX(), at.getY(), at.getZ());
                        return who.isAlive() && !who.isSpectator()
                                && (cells.contains(feet) || cells.contains(feet.offset(0, 1, 0)));
                    }));
        }
        return java.util.Optional.empty();
    }

    public record Storeys(int above, int below) {}

    /** Count walkable levels in the connected building, including rooms away from the player's column. */
    public static Storeys storeys(ServerPlayer p, BlockPos face) {
        var level = p.serverLevel();
        var grid = new LoadedBlockGrid(level);
        for (var origin : new BlockPos[]{face, face.above(), p.blockPosition()}) {
            if (!level.hasChunkAt(origin)) continue;
            Pos seed = new Pos(origin.getX(), origin.getY(), origin.getZ());
            if (!Buildings.open(grid, seed)) continue;
            var house = com.cybersicilian.exile.rules.HouseScan.scan(grid, seed, Buildings.ROOM_VOLUME, Buildings.roofed(level));
            if (!house.valid() || !BuildingRules.built(house)) continue;
            var levels = new java.util.TreeSet<Integer>();
            for (var room : house.rooms()) {
                for (var floor : com.cybersicilian.exile.rules.RoomFloors.of(grid, room)) {
                    if (floor.kind() == com.cybersicilian.exile.rules.RoomFloors.Kind.FLOOR && floor.clear() >= 2)
                        levels.add(floor.height());
                }
            }
            int above = 0, below = 0;
            int last = Integer.MIN_VALUE;
            for (int height : levels) {
                // Slabs and carpet can differ by half a block on a single landing.
                if (height <= last + 1) continue;
                last = height;
                double difference = height * .5 - p.getY();
                if (difference > .75) above++;
                else if (difference < -.75) below++;
            }
            if (!levels.isEmpty()) return new Storeys(above, below);
        }
        return null;
    }

    /** Loaded, enclosed building cells, or null outdoors. */
    public static RoomScan.Room roomAt(ServerLevel level, BlockPos pos) {
        if (pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ())) return null;
        LoadedBlockGrid grid = new LoadedBlockGrid(level);
        Pos seed = new Pos(pos.getX(), pos.getY(), pos.getZ());
        if (!Buildings.open(grid, seed)) seed = seed.offset(0, 1, 0);
        if (!Buildings.open(grid, seed) || !BuildingRules.closedIn(grid, seed, Buildings.REACH, Buildings.roofed(level))) return null;
        RoomScan.Room room = RoomScan.scan(grid, seed, Buildings.ROOM_VOLUME, Buildings.roofed(level));
        return room.enclosed() && !room.interior().isEmpty() && Buildings.built(grid, room) ? room : null;
    }

    /** The table effect as eaten here: half as long again in a dining room. */
    public static Cuisine.TableEffect dine(ServerPlayer p, Cuisine.TableEffect t, long now) {
        if (!DINING_ROOM.equals(typeAt(p))) return t;
        return new Cuisine.TableEffect(t.effect(), now + Math.round((t.untilTick() - now) * DINING_EFFECT));
    }

    /** Reading XP's scale for a book read here. */
    public static double reading(ServerPlayer p) { return LIBRARY.equals(typeAt(p)) ? LIBRARY_READ : 1.0; }

    /** Whether using the block at {@code pos} washes the player: a sink, in a bathroom. */
    public static boolean washes(ServerPlayer p, BlockPos pos) {
        var fixture = p.level().getBlockState(pos);
        if (fixture.getBlock() instanceof com.cybersicilian.exile_core.homecraft.WashBlock) return false;
        FurnitureSpec spec = FurnitureTable.INSTANCE.forBlock(fixture);
        if (spec == null || !"sink".equals(spec.category())) return false;
        return switch (typeAt(p)) {
            case BATHROOM, "bathhouse", "sauna" -> true;
            default -> false;
        };
    }

    /** Whether an animal eating now eats in a stable. */
    public static boolean stabled(Animal animal) {
        return animal.level() instanceof ServerLevel level && STABLE.equals(typeAt(level, animal.blockPosition()));
    }
}
