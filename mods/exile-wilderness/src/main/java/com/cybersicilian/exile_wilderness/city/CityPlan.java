package com.cybersicilian.exile_wilderness.city;

import java.util.List;

/**
 * A planned city in its local frame, ready to lay: the ground grid (streets, plazas, wall, yards), the buildings with
 * their rooms and fittings, the towers and gates of the wall, and the street lamps. A pure function of the style, the
 * seed and the terrain, so every chunk that lays a share of it plans the same city.
 */
public record CityPlan(CityStyle style, long seed, CityGrid grid, List<Building> buildings, List<Tower> towers,
                       List<Gate> gates, List<int[]> lamps) {

    /**
     * A building. floorY: its ground floor's first air block, in the terrain's units. door: the front door's cell on
     * the rect's front edge. rooms: every room on every floor.
     */
    public record Building(int index, CityStyle.BuildingKind kind, Rect rect, Side front, int floors, int height,
                           int floorY, int doorX, int doorZ, List<Room> rooms) {
        public boolean seat(CityStyle style) {
            return kind.id().equals(style.seat());
        }

        /** Air-floor of a storey relative to floorY. */
        public int storeyY(int floor) {
            return floor * height;
        }

        public int topY() {
            return floors * height;
        }
    }

    /**
     * A room: its floor cells (inside the walls), which storey it is on, its doorways (cells in its walls, open two
     * high) and its fittings. y of a fitting is relative to the room's floor (0 stands on the floor).
     */
    public record Room(int index, String template, int floor, Rect area, int airHeight, List<int[]> doorways,
                       List<Fit> fits, int ladderX, int ladderZ) {
        public boolean hasLadder() {
            return ladderX != Integer.MIN_VALUE;
        }
    }

    /** One fitting: a decor role at a cell, its front facing a side, and (for two-block pieces) which part. */
    public record Fit(String role, int x, int y, int z, Side facing, String part, String loot) {
    }

    public record Tower(int x, int z, int size, int height) {
        public Rect rect() {
            return Rect.centred(x, z, size, size);
        }
    }

    /** A gate where a street leaves through the wall: the opening's cells and the side it faces. */
    public record Gate(Rect opening, Side out) {
    }

    public int radius() {
        return style.radius();
    }

    public int roomCount() {
        return buildings.stream().mapToInt(b -> b.rooms().size()).sum();
    }
}
