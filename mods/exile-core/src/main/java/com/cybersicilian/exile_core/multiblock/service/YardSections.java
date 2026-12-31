package com.cybersicilian.exile_core.multiblock.service;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import com.cybersicilian.exile_core.multiblock.service.ServiceYards.Cell;

/** Optional passive courses beyond the service core. No new inventory or chunk tickets.
 * A gap ends the run. A mixed material run uses its lowest installed grade. */
record YardSections(List<List<Cell>> courses, double scale, int units, String role,
                    Set<ResourceLocation> high, double gradeScale) {
    static final YardSections NONE = new YardSections(List.of(), 0, 0, "", Set.of(), 0);

    private static double factor(JsonObject obj) {
        double f = GsonHelper.getAsDouble(obj, "scale");
        if (!(f > 0 && f <= .5)) throw new IllegalArgumentException("Invalid yard scale");
        return f;
    }

    static YardSections parse(JsonObject obj, List<Cell> base, int depth, String assembly) {
        if (!obj.has("extension") && !obj.has("grade")) return NONE;
        boolean chamber = assembly.equals("auxiliary_chamber");
        if (!Set.of("air_handler","condenser","recovery_assembly","heat_exchanger","pressure_vessel","auxiliary_chamber").contains(assembly))
            throw new IllegalArgumentException("Unsupported yard effect " + assembly);
        var courses = new ArrayList<List<Cell>>();
        double scale = 0;
        int units = 0;
        if (obj.has("extension")) {
            var section = GsonHelper.getAsJsonObject(obj, "extension");
            int max = section.get("max_sections").getAsBigDecimal().intValueExact();
            if (max < 1 || max > 3) throw new IllegalArgumentException("Invalid yard length");
            if (chamber) {
                units = section.get("units").getAsBigDecimal().intValueExact();
                if (units != 1 || section.has("scale")) throw new IllegalArgumentException("Invalid chamber bonus");
            } else {
                if (section.has("units")) throw new IllegalArgumentException("Unexpected chamber bonus");
                scale = factor(section);
            }
            var keys = GsonHelper.getAsJsonObject(obj, "keys");
            var layers = GsonHelper.getAsJsonArray(section, "layers");
            if (layers.size() == 0 || layers.size() > 12) throw new IllegalArgumentException("Invalid course height");
            int length = layers.get(0).getAsJsonArray().size();
            if (length == 0 || depth + length * max > 49) throw new IllegalArgumentException("Invalid course depth");
            int width = layers.get(0).getAsJsonArray().get(0).getAsString().length();
            if (width % 2 == 0 || width > 49) throw new IllegalArgumentException("Invalid course width");
            for (int i = 0; i < max; i++) {
                var cells = new ArrayList<Cell>();
                int y = 0;
                for (var layer : layers) {
                    int z = 0;
                    for (var line : layer.getAsJsonArray()) {
                        String row = line.getAsString();
                        if (row.length() != width) throw new IllegalArgumentException("Inconsistent course width");
                        for (int x = 0; x < width; x++) {
                            String key = row.substring(x,x+1);
                            if (key.isBlank()) continue;
                            if (base.stream().noneMatch(c -> key.equals(c.key())))
                                throw new IllegalArgumentException("Unknown course role " + key);
                            var choices = com.cybersicilian.exile_core.multiblock.form.BlockChoices.parse(keys.get(key));
                            cells.add(new Cell(x-width/2, y, depth+i*length+z+1, choices, key));
                        }
                        z++;
                    }
                    if (z != length) throw new IllegalArgumentException("Inconsistent course depth");
                    y++;
                }
                if (cells.isEmpty() || base.size()+max*cells.size() > 2048)
                    throw new IllegalArgumentException("Invalid course size");
                var prior = i == 0 ? base : courses.getLast();
                if (cells.stream().noneMatch(c -> prior.stream().anyMatch(p -> p.out()+1 == c.out()
                        && p.up() == c.up() && p.right() == c.right())))
                    throw new IllegalArgumentException("Course does not touch previous section");
                courses.add(List.copyOf(cells));
            }
        }
        String role = "";
        var high = new HashSet<ResourceLocation>();
        double gradeScale = 0;
        if (obj.has("grade")) {
            if (chamber) throw new IllegalArgumentException("Chamber count must be integral");
            var grade = GsonHelper.getAsJsonObject(obj, "grade");
            String key = GsonHelper.getAsString(grade, "key");
            var options = base.stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow().choices();
            for (var block : GsonHelper.getAsJsonArray(grade, "blocks")) {
                var id = ResourceLocation.parse(block.getAsString());
                if (!options.accepts(id) || !high.add(id)) throw new IllegalArgumentException("Invalid grade " + id);
            }
            if (high.isEmpty() || high.containsAll(options.options())) throw new IllegalArgumentException("No grade choice");
            gradeScale = factor(grade);
            role = key;
        }
        return new YardSections(List.copyOf(courses), scale, units, role, Set.copyOf(high), gradeScale);
    }

    ServiceYards.Installed inspect(List<Cell> base, Function<Cell, ResourceLocation> read) {
        boolean upgraded = !high.isEmpty();
        int complete = -1;
        for (int i = -1; i < courses.size(); i++) {
            boolean quality = upgraded;
            for (var cell : i < 0 ? base : courses.get(i)) {
                var id = read.apply(cell);
                if (!cell.choices().accepts(id)) return result(complete, upgraded, cell);
                if (role.equals(cell.key()) && !high.contains(id)) quality = false;
            }
            complete++;
            upgraded = quality;
        }
        return result(complete, upgraded, null);
    }

    ServiceYards.Installed result(int n, boolean upgraded, Cell gap) {
        return new ServiceYards.Installed(n >= 0, Math.max(0,n), courses.size(), n >= 0 && upgraded,
                n < 0 ? 0 : .5 + scale*n + (upgraded ? gradeScale : 0), n < 0 ? 0 : 1 + n*units, gap);
    }
}
