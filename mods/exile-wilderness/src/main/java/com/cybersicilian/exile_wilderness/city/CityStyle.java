package com.cybersicilian.exile_wilderness.city;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A city's style as data ({@code data/<ns>/exile/capitals/<id>.json}): how its streets and walls are laid out, the
 * building kinds it is made of, the shells they are built in and the rooms inside them. Everything a people's city
 * differs in is a value here, so the planner never switches on a people. Block ids are plain strings; the world
 * adapter resolves them (and furniture roles through the style's decor palette).
 */
public record CityStyle(String id, String culture, List<String> titles, String brief, int radius, int target,
                        String palette, String seat, Layout layout, Walls walls, Map<String, String> ground,
                        Map<String, Shell> shells, List<BuildingKind> buildings, Map<String, RoomTemplate> rooms) {

    public CityStyle {
        titles = titles == null || titles.isEmpty() ? List.of("%s") : List.copyOf(titles);
        brief = brief == null ? "" : brief;
        ground = ground == null ? Map.of() : Map.copyOf(ground);
        shells = shells == null ? Map.of() : Map.copyOf(shells);
        buildings = buildings == null ? List.of() : List.copyOf(buildings);
        rooms = rooms == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(rooms));
        layout = layout == null ? new Layout("grid", 5, 3, 22, List.of(), 0, 9) : layout;
    }

    /** grid: a cross of avenues with lanes; rings: square ring roads round the seat; radial: round rings and spokes. */
    public record Layout(String kind, int avenue, int lane, int laneSpacing, List<Double> rings, int spokes, int plaza) {
        public Layout {
            kind = kind == null ? "grid" : kind;
            rings = rings == null ? List.of() : List.copyOf(rings);
            avenue = Math.max(3, avenue);
            lane = Math.max(2, lane);
            laneSpacing = laneSpacing <= 0 ? 22 : laneSpacing;
            plaza = Math.max(0, plaza);
        }
    }

    /** The city wall: square or circle, with towers along it and gates where the avenues leave. */
    public record Walls(String shape, int height, int thickness, int towerSpacing, int towerSize, int towerHeight) {
        public Walls {
            shape = shape == null ? "square" : shape;
            thickness = Math.max(1, thickness);
            towerSize = Math.max(3, towerSize);
        }
    }

    /** One way of building: block ids for each part of a building. */
    public record Shell(String wall, String upper, String frame, String floor, String roof, String roofBlock,
                        String window, String door, String foundation, String parapet) {
        public String upperOr() {
            return upper == null ? wall : upper;
        }
    }

    /**
     * A building kind. zone: where in the city it stands (seat, core, mid, outer, any), measured from the centre as a
     * share of the radius. floorsRooms: the rooms on each floor; the last list repeats for floors above it.
     */
    public record BuildingKind(String id, String name, String zone, int min, int max, double weight, int[] width,
                               int[] depth, int[] floors, int height, String roof, String shell,
                               List<List<String>> floorsRooms, List<Resident> residents, String loot) {
        public BuildingKind {
            zone = zone == null ? "any" : zone;
            max = max <= 0 ? 99 : max;
            weight = weight <= 0 ? 1 : weight;
            width = width == null || width.length < 2 ? new int[] {7, 9} : width;
            depth = depth == null || depth.length < 2 ? new int[] {7, 9} : depth;
            floors = floors == null || floors.length < 2 ? new int[] {1, 2} : floors;
            height = height <= 0 ? 4 : height;
            roof = roof == null ? "gable" : roof;
            floorsRooms = floorsRooms == null ? List.of() : floorsRooms;
            residents = residents == null ? List.of() : List.copyOf(residents);
        }

        public List<String> roomsOn(int floor) {
            if (floorsRooms.isEmpty()) {
                return List.of();
            }
            return floorsRooms.get(Math.min(floor, floorsRooms.size() - 1));
        }
    }

    public record Resident(String entity, int n) {
    }

    /**
     * A room as data: what it is for (in words, for the judge and the docs), its share of a floor, its fittings, and
     * the room type it is built as (a Commons room type id: "kitchen", "town_hall"; empty for none), which the room
     * typer adopts for it (#1686).
     */
    public record RoomTemplate(String purpose, double share, List<Item> items, String type) {
        public RoomTemplate {
            purpose = purpose == null ? "" : purpose;
            type = type == null ? "" : type;
            share = share <= 0 ? 1 : share;
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    /**
     * One kind of fitting in a room: a decor role, where it goes, and how many (n, or one per {@code per} floor cells
     * up to max). near: for {@link Spot#AROUND} and {@link Spot#ON_TABLE}, the role it gathers round or stands on.
     * loot: a loot table, for containers. face: "focal" turns a piece in the middle of the room toward the focal wall
     * (pews, rows of desks) instead of the door. by: who added it (the Jev pass records itself here); not read by the
     * game.
     */
    public record Item(String role, Spot at, int n, int per, int max, String near, String loot, String face, String by) {
        public Item {
            at = at == null ? Spot.WALL : at;
            n = Math.max(0, n);
            max = max <= 0 ? 64 : max;
        }

        public int count(int floorCells) {
            int c = per > 0 ? Math.max(n, floorCells / per) : Math.max(1, n);
            return Math.min(c, max);
        }
    }

    public enum Spot {
        /** Centre of the wall facing the room's way in, facing the door: a throne, an altar, a hearth, a bar. */
        @SerializedName("focal") FOCAL,
        /** Either side of the focal piece. */
        @SerializedName("beside_focal") BESIDE_FOCAL,
        /** Against the walls, spaced out, clear of doorways. */
        @SerializedName("wall") WALL,
        @SerializedName("corner") CORNER,
        /** Down the middle of the room. */
        @SerializedName("center") CENTER,
        /** Two blocks long, head to the wall, in rows down the long walls: beds, cots. */
        @SerializedName("row") ROW,
        /** Hung from the ceiling. */
        @SerializedName("ceiling") CEILING,
        /** On the walls at head height: banners, sconces, maps. */
        @SerializedName("wall_high") WALL_HIGH,
        /** On the floor where nothing stands: rugs. */
        @SerializedName("floor") FLOOR,
        /** On top of something already placed (near): candles on tables, books on desks. */
        @SerializedName("on_table") ON_TABLE,
        /** Beside something already placed (near), facing it: chairs round tables. */
        @SerializedName("around") AROUND
    }

    /** The roof shapes the mason can build. */
    public static final java.util.Set<String> ROOFS = java.util.Set.of("gable", "crenellated", "spire", "dome", "tent", "flat", "none");

    private static final Gson GSON = new GsonBuilder().setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create();

    public static CityStyle parse(String id, JsonElement json) {
        CityStyle s = GSON.fromJson(json, CityStyle.class);
        CityStyle named = new CityStyle(id, s.culture, s.titles, s.brief, s.radius, s.target, s.palette, s.seat, s.layout,
                s.walls, s.ground, s.shells, s.buildings, s.rooms);
        List<String> problems = named.problems();
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", problems));
        }
        return named;
    }

    /** What is wrong with this style's references, or nothing. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (radius < 24 || radius > 112) {
            out.add("radius " + radius + " outside 24..112");
        }
        if (kind(seat) == null) {
            out.add("seat " + seat + " is not a building kind");
        }
        for (BuildingKind b : buildings) {
            if (!shells.containsKey(b.shell())) {
                out.add(b.id() + ": unknown shell " + b.shell());
            }
            if (!ROOFS.contains(b.roof())) {
                out.add(b.id() + ": unknown roof " + b.roof() + " (one of " + ROOFS + ")");
            }
            for (List<String> floor : b.floorsRooms()) {
                for (String r : floor) {
                    if (!rooms.containsKey(r)) {
                        out.add(b.id() + ": unknown room " + r);
                    }
                }
            }
        }
        rooms.forEach((rid, t) -> t.items().forEach(i -> {
            if (i.role() == null || i.at() == null) {
                out.add(rid + ": item without role or spot");
            }
        }));
        return out;
    }

    /** The wall's outer face: its towers stand astride it, half outside. */
    public int wallRadius() {
        return radius - walls.towerSize() / 2 - 1;
    }

    /** The wall's inner face; the city proper is inside. */
    public int innerRadius() {
        return wallRadius() - walls.thickness();
    }

    public boolean round() {
        return "circle".equals(walls.shape());
    }

    /** Distance from the centre as the wall measures it: round for a circle, square for a square. */
    public double dist(int x, int z) {
        return round() ? Math.hypot(x, z) : Math.max(Math.abs(x), Math.abs(z));
    }

    public BuildingKind kind(String kindId) {
        for (BuildingKind b : buildings) {
            if (b.id().equals(kindId)) {
                return b;
            }
        }
        return null;
    }
}
