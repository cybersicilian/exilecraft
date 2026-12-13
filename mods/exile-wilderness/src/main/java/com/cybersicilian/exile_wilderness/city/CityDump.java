package com.cybersicilian.exile_wilderness.city;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Fit;
import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Plans every style in a folder on flat ground and prints each plan as JSON: its buildings, and every room with its
 * size, doorways and fittings. The Jev pass (tools/capitals/jev_rooms.py) reads this to judge each room, and the docs
 * count from it. Run by tools/capitals/plan.sh; no Minecraft needed.
 *
 * <p>Usage: {@code CityDump <styles dir> <seed> [style id] [layout json]}: a layout given replaces the style's, to see
 * a people's city laid out another way ({@code '{"kind": "terraces", "rings": [0.62, 0.34], "step": 6}'}).
 */
public final class CityDump {
    private CityDump() {
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        long seed = Long.parseLong(args[1]);
        String only = args.length > 2 && !args[2].isEmpty() ? args[2] : null;
        JsonObject layout = args.length > 3 ? JsonParser.parseString(args[3]).getAsJsonObject() : null;
        JsonArray cities = new JsonArray();
        try (var files = Files.list(dir)) {
            for (Path p : files.sorted().toList()) {
                String id = p.getFileName().toString().replace(".json", "");
                if (!p.toString().endsWith(".json") || (only != null && !only.equals(id))) {
                    continue;
                }
                cities.add(json(CityPlanner.plan(style(p, layout), seed ^ id.hashCode(), Terrain.FLAT)));
            }
        }
        System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(cities));
    }

    public static JsonObject json(CityPlan plan) {
        CityStyle s = plan.style();
        JsonObject o = new JsonObject();
        o.addProperty("style", s.id());
        o.addProperty("culture", s.culture());
        o.addProperty("brief", s.brief());
        o.addProperty("radius", s.radius());
        o.addProperty("seed", plan.seed());
        o.addProperty("towers", plan.towers().size());
        o.addProperty("gates", plan.gates().size());
        o.addProperty("lamps", plan.lamps().size());
        o.addProperty("street_cells", plan.grid().count(CityGrid.LANE) + plan.grid().count(CityGrid.AVENUE));
        JsonArray bs = new JsonArray();
        for (Building b : plan.buildings()) {
            JsonObject bo = new JsonObject();
            bo.addProperty("index", b.index());
            bo.addProperty("kind", b.kind().id());
            bo.addProperty("name", b.kind().name());
            bo.addProperty("shell", b.kind().shell());
            bo.addProperty("roof", b.kind().roof());
            if (b.kind().templated()) {
                bo.addProperty("template", b.kind().template());
            }
            bo.add("rect", ints(b.rect().x0(), b.rect().z0(), b.rect().x1(), b.rect().z1()));
            bo.addProperty("front", b.front().name().toLowerCase());
            bo.addProperty("floors", b.floors());
            bo.addProperty("height", b.height());
            JsonArray rs = new JsonArray();
            for (Room r : b.rooms()) {
                rs.add(room(s, r));
            }
            bo.add("rooms", rs);
            bs.add(bo);
        }
        o.add("buildings", bs);
        o.add("map", map(plan));
        if (s.layout().rise() > 0) {
            o.add("heights", heights(plan));
        }
        return o;
    }

    /** A terraced city's ground heights as text, a row per z: each cell's height in base 36, blank outside the wall. */
    static JsonArray heights(CityPlan plan) {
        CityGrid g = plan.grid();
        JsonArray rows = new JsonArray();
        for (int z = -g.r; z <= g.r; z++) {
            StringBuilder sb = new StringBuilder();
            for (int x = -g.r; x <= g.r; x++) {
                sb.append(g.get(x, z) == CityGrid.OUTSIDE ? ' ' : Character.forDigit(Math.clamp(g.height(x, z), 0, 35), 36));
            }
            rows.add(sb.toString());
        }
        return rows;
    }

    /** The grid as text, a row per z: street ':', avenue '=', plaza '+', wall '#', tower 'T', gate 'G', yard ',', open
     * '.', terrace edge '|', stair '^', building a letter by its index, lamp '*'. */
    static JsonArray map(CityPlan plan) {
        CityGrid g = plan.grid();
        java.util.Set<Long> lamps = new java.util.HashSet<>();
        plan.lamps().forEach(l -> lamps.add(((long) l[0] << 32) ^ (l[1] & 0xffffffffL)));
        JsonArray rows = new JsonArray();
        for (int z = -g.r; z <= g.r; z++) {
            StringBuilder sb = new StringBuilder();
            for (int x = -g.r; x <= g.r; x++) {
                byte v = g.get(x, z);
                char c = switch (v) {
                    case CityGrid.LANE -> ':';
                    case CityGrid.AVENUE -> '=';
                    case CityGrid.PLAZA -> '+';
                    case CityGrid.WALL -> '#';
                    case CityGrid.TOWER -> 'T';
                    case CityGrid.GATE -> 'G';
                    case CityGrid.YARD -> ',';
                    case CityGrid.LEDGE -> '|';
                    case CityGrid.OPEN -> '.';
                    case CityGrid.BUILDING -> (char) ('a' + g.owner(x, z) % 26);
                    default -> ' ';
                };
                boolean stair = CityGrid.street(v) && (Terraces.upward(g, x, z) != null || Terraces.overLower(g, x, z));
                sb.append(lamps.contains(((long) x << 32) ^ (z & 0xffffffffL)) ? '*' : stair ? '^' : c);
            }
            rows.add(sb.toString());
        }
        return rows;
    }

    static JsonObject room(CityStyle s, Room r) {
        JsonObject ro = new JsonObject();
        ro.addProperty("index", r.index());
        ro.addProperty("template", r.template());
        ro.addProperty("purpose", s.rooms().get(r.template()).purpose());
        ro.addProperty("floor", r.floor());
        ro.add("area", ints(r.area().x0(), r.area().z0(), r.area().x1(), r.area().z1()));
        ro.addProperty("air", r.airHeight());
        JsonArray doors = new JsonArray();
        r.doorways().forEach(d -> doors.add(ints(d[0], d[1])));
        ro.add("doorways", doors);
        if (r.hasLadder()) {
            ro.add("ladder", ints(r.ladderX(), r.ladderZ()));
        }
        JsonArray fits = new JsonArray();
        for (Fit f : r.fits()) {
            JsonObject fo = new JsonObject();
            fo.addProperty("role", f.role());
            fo.add("at", ints(f.x(), f.y(), f.z()));
            fo.addProperty("facing", f.facing().name().toLowerCase());
            if (f.part() != null) {
                fo.addProperty("part", f.part());
            }
            fits.add(fo);
        }
        ro.add("fits", fits);
        return ro;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) {
            a.add(i);
        }
        return a;
    }

    /** A style file, its layout replaced by {@code layout} when one is given. */
    static CityStyle style(Path file, JsonObject layout) throws IOException {
        String id = file.getFileName().toString().replace(".json", "");
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        if (layout != null) {
            json.add("layout", layout.deepCopy());
        }
        return CityStyle.parse(id, json);
    }

    /** For tests: plans every style file in a folder. */
    static List<CityPlan> planAll(Path dir, long seed) throws IOException {
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(".json")).sorted().map(p -> plan(p, seed, null)).toList();
        }
    }

    /** For tests: plans one style file, laid out by {@code layout} when one is given. */
    static CityPlan plan(Path file, long seed, JsonObject layout) {
        try {
            CityStyle style = style(file, layout);
            return CityPlanner.plan(style, seed ^ style.id().hashCode(), Terrain.FLAT);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
