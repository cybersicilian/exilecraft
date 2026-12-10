package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a building is, told by its rooms (docs/houses.md § What a building is): a tavern with bedrooms upstairs is a
 * tavern, a house with a storeroom is a house. Room types are {@link RoomTyper} ids; a kind is one of those or
 * {@link #HOUSE} or {@link #BUILDING}.
 */
public final class BuildingRules {
    public static final String HOUSE = "house";
    /** Rooms that tell nothing. */
    public static final String BUILDING = "building";

    /** One of these rooms makes the building what it is, the most telling first. */
    private static final List<String> TELLING = List.of("town_hall", "market_hall", "command_post", "guardhouse", "museum",
            "tavern", "clinic", "shrine", "shop", "workshop", "farmhouse", "tomb");
    private static final Set<String> LIVED_IN = Set.of("bedroom", "kitchen");
    /** What a building nobody lives in is, when it has only such rooms. */
    private static final List<String> PLAIN = List.of("storehouse", "study", "grave");
    /** Kinds that belong to the town, never to one of its people. */
    private static final Set<String> CIVIC = Set.of("town_hall", "market_hall", "command_post", "guardhouse", "museum",
            "shrine", "tomb", "grave");

    private BuildingRules() {}

    /** The kind of a building with these rooms. */
    public static String kind(Collection<String> rooms) {
        for (String t : TELLING) if (rooms.contains(t)) return t;
        for (String t : LIVED_IN) if (rooms.contains(t)) return HOUSE;
        for (String t : PLAIN) if (rooms.contains(t)) return t;
        return BUILDING;
    }

    public static boolean civic(String kind) { return CIVIC.contains(kind); }

    /** Whether somebody built it, rather than a hollow in the ground: it has a door, and most of its walls were worked. */
    public static boolean built(HouseScan.House house) {
        int walls = 0, unworked = 0;
        boolean door = false;
        for (RoomScan.Room r : house.rooms()) {
            walls += r.walls();
            unworked += r.unworked();
            door |= !r.doors().isEmpty();
        }
        return door && unworked * 2 <= walls;
    }

    /**
     * Whether something stands in the way within {@code reach} cells above and on all four sides: cheap to ask before
     * a flood fill, since a place open on any side is in no room.
     */
    public static boolean closedIn(BlockGrid grid, Pos from, int reach) { return closedIn(grid, from, reach, p -> true); }

    /**
     * As {@link #closedIn(BlockGrid, Pos, int)}, and leaving the bound stops a look too: a look out through a doorway
     * with no door ends where the sky shows ({@link RoomScan#scan(BlockGrid, Pos, int, Predicate)}).
     */
    public static boolean closedIn(BlockGrid grid, Pos from, int reach, Predicate<Pos> within) {
        return stops(grid, from, 0, 1, 0, reach, within) && stops(grid, from, 1, 0, 0, reach, within)
                && stops(grid, from, -1, 0, 0, reach, within) && stops(grid, from, 0, 0, 1, reach, within)
                && stops(grid, from, 0, 0, -1, reach, within);
    }

    private static boolean stops(BlockGrid grid, Pos from, int dx, int dy, int dz, int reach, Predicate<Pos> within) {
        for (int i = 1; i <= reach; i++) {
            Pos at = from.offset(dx * i, dy * i, dz * i);
            if (!within.test(at)) return true;
            switch (grid.kind(at.x(), at.y(), at.z())) {
                case WALL, WINDOW, DOOR -> { return true; }
                case OPEN, LIGHT -> { }
            }
        }
        return false;
    }
}
