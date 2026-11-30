package com.cybersicilian.terramity.block;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The plain-block table, {@code /terramity/port/blocks.json}: presets (strength, sound, tool, light) and one row per
 * block with its shape. Read once at mod construction, before registration, so it lives on the classpath rather than
 * in a data pack. Plain records, no Minecraft types, so the table can be checked without a game.
 */
public final class BlockTable {
    public static final String RESOURCE = "/terramity/port/blocks.json";

    /** The vanilla block class a row becomes. */
    public enum Shape { cube, slab, stairs, wall, pillar, button, pressure_plate, directional, horizontal }

    public record Preset(float strength, float resistance, String sound, boolean tool, int light,
                         boolean see_through, boolean no_collision) {}

    /** One block. {@code base} names the full block a stair copies; {@code boxes} are north-facing pixel boxes. */
    public record Row(String id, String preset, Shape shape, String base, boolean waterlog, List<double[]> boxes) {
        public Shape shapeOrCube() {
            return shape == null ? Shape.cube : shape;
        }
    }

    public record Table(Map<String, Preset> presets, List<Row> blocks) {
        public Preset presetOf(Row row) {
            return Objects.requireNonNull(presets.get(row.preset()), () -> row.id() + ": unknown preset " + row.preset());
        }
    }

    private BlockTable() {}

    public static Table load() {
        try (InputStream in = BlockTable.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("missing " + RESOURCE);
            Table table = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Table.class);
            validate(table);
            return table;
        } catch (IOException | JsonParseException e) {
            throw new IllegalStateException("can't read " + RESOURCE, e);
        }
    }

    /** Fails fast on a row that would only break at registration: unknown preset, stairs without an earlier base. */
    static void validate(Table table) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Row row : table.blocks()) {
            table.presetOf(row);
            if (row.shapeOrCube() == Shape.stairs && (row.base() == null || !seen.contains(row.base())))
                throw new IllegalStateException(row.id() + ": stairs need a base listed above them");
            if (!seen.add(row.id())) throw new IllegalStateException(row.id() + ": listed twice");
        }
    }
}
