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
        layout = layout == null ? new Layout("grid", 5, 3, 22, List.of(), 0, 9, 0) : layout;
    }

    /**
     * grid: a cross of avenues with lanes; rings: square ring roads round the seat; radial: round rings and spokes;
     * terraces: concentric terraces climbing to the seat, each {@code step} blocks (4 to 8) above the one outside it,
     * a retaining wall at each terrace's edge, a ring street on each terrace, and stairs where the avenues (the
     * processional way) and the spokes climb from one terrace to the next. For terraces, {@code rings} are where each
     * terrace begins, as shares of the inner radius.
     */
    public record Layout(String kind, int avenue, int lane, int laneSpacing, List<Double> rings, int spokes, int plaza, int step) {
        public Layout {
            kind = kind == null ? "grid" : kind;
            rings = rings == null ? List.of() : List.copyOf(rings);
            avenue = Math.max(3, avenue);
            lane = Math.max(2, lane);
            laneSpacing = laneSpacing <= 0 ? 22 : laneSpacing;
            plaza = Math.max(0, plaza);
            step = step <= 0 ? 6 : Math.clamp(step, 4, 8);
        }

        public boolean terraced() {
            return "terraces".equals(kind);
        }

        /** How far the highest terrace stands above the lowest; 0 for a city on one level. */
        public int rise() {
            return terraced() ? step * rings.size() : 0;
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
     *
     * <p>template (#3415): a structure template's id ("exile_wilderness:grand_aester/basilica") for a designed
     * building. The planner reserves its footprint (width and depth are the template's x and z size, each given as
     * one fixed number twice; height its y size) and plans no shell or rooms; the game places the template there,
     * its front (the template's south side) turned to the building's front.
     */
    public record BuildingKind(String id, String name, String zone, int min, int max, double weight, int[] width,
                               int[] depth, int[] floors, int height, String roof, String shell,
                               List<List<String>> floorsRooms, List<Resident> residents, String loot, String template) {
        public BuildingKind {
            template = template == null ? "" : template;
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

        /** Whether a structure template stands here in place of a planned shell. */
        public boolean templated() {
            return !template.isEmpty();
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
            if (b.templated() && (b.width()[0] != b.width()[1] || b.depth()[0] != b.depth()[1])) {
                out.add(b.id() + ": a template's width and depth are its own size, one fixed number each");
            }
            if (b.templated() && !b.template().contains(":")) {
                out.add(b.id() + ": template " + b.template() + " is not a namespaced id");
            }
            for (List<String> floor : b.floorsRooms()) {
                for (String r : floor) {
                    if (!rooms.containsKey(r)) {
                        out.add(b.id() + ": unknown room " + r);
                    }
                }
            }
        }
        out.addAll(terraceProblems());
        rooms.forEach((rid, t) -> t.items().forEach(i -> {
            if (i.role() == null || i.at() == null) {
                out.add(rid + ": item without role or spot");
            }
        }));
        return out;
    }

    /**
     * Where each terrace begins, outermost first: the radius inside which the ground stands a step higher. Empty for
     * a city on one level.
     */
    public List<Integer> terraceRadii() {
        if (!layout.terraced()) {
            return List.of();
        }
        return layout.rings().stream().map(f -> (int) Math.round(innerRadius() * f)).sorted(java.util.Comparator.reverseOrder()).toList();
    }

    /**
     * The ring street of each terrace below the top, outermost first: on the lowest terrace midway between its edge
     * and the lane inside the wall, on the others just inside the stairs that climb onto it, so no ring street lies
     * on a stair.
     */
    public List<Integer> terraceStreets() {
        List<Integer> b = terraceRadii();
        List<Integer> out = new ArrayList<>();
        for (int lv = 0; lv < b.size(); lv++) {
            int half = layout.lane() / 2;
            out.add(lv == 0 ? (b.get(0) + edgeLane()) / 2 : b.get(lv - 1) - layout.step() - half - 1);
        }
        return out;
    }

    /** The centre line of the lane just inside the wall. */
    public int edgeLane() {
        return innerRadius() - 1 - layout.lane() / 2;
    }

    /** What keeps a terraced layout from planning: terraces too close for their stairs and streets, or over the seat. */
    private List<String> terraceProblems() {
        List<String> out = new ArrayList<>();
        if (!layout.terraced()) {
            return out;
        }
        List<Integer> b = terraceRadii();
        if (b.isEmpty()) {
            out.add("terraces: no rings");
            return out;
        }
        int step = layout.step();
        int lane = layout.lane();
        if (edgeLane() - b.get(0) < lane + 4) {
            out.add("terraces: the lowest terrace (" + b.get(0) + ") leaves no room for its street inside the wall");
        }
        for (int i = 1; i < b.size(); i++) {
            if (b.get(i - 1) - b.get(i) < step + lane + 3) {
                out.add("terraces: " + b.get(i - 1) + " and " + b.get(i) + " too close for a stair and a street between");
            }
        }
        BuildingKind k = kind(seat);
        if (k != null) {
            double reach = Math.max(Math.max(k.width()[0], k.width()[1]), Math.max(k.depth()[0], k.depth()[1])) / 2.0 + layout.plaza();
            if (b.get(b.size() - 1) - step < reach + 1) {
                out.add("terraces: the top terrace (" + b.get(b.size() - 1) + ") is too small for the seat and its plaza");
            }
        }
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
