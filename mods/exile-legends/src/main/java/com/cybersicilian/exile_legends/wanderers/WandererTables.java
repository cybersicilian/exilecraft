package com.cybersicilian.exile_legends.wanderers;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * data/&lt;ns&gt;/legends/wanderers/*.json: {"bodies": [...], "materials": [...], "abilities": [...], "name_start": [...],
 * "name_end": [...]}, lists appended across files (sorted by file id, so generation stays seeded).
 */
public final class WandererTables extends SimpleJsonResourceReloadListener {
    public static final WandererTables INSTANCE = new WandererTables();
    private volatile WandererGen.Tables tables = WandererGen.DEFAULTS;

    private WandererTables() { super(new Gson(), "legends/wanderers"); }

    public WandererGen.Tables tables() { return tables; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<WandererGen.Body> bodies = new ArrayList<>();
        List<WandererGen.Material> materials = new ArrayList<>();
        List<WandererGen.Ability> abilities = new ArrayList<>();
        List<String> start = new ArrayList<>(), end = new ArrayList<>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(en -> {
            if (!en.getValue().isJsonObject()) return;
            JsonObject o = en.getValue().getAsJsonObject();
            if (o.has("bodies")) for (JsonElement e : o.getAsJsonArray("bodies")) {
                JsonObject b = e.getAsJsonObject();
                bodies.add(new WandererGen.Body(b.get("id").getAsString(), num(b, "health", 80), num(b, "speed", 0.25),
                        num(b, "scale", 1.5), b.has("climbs") && b.get("climbs").getAsBoolean()));
            }
            if (o.has("materials")) for (JsonElement e : o.getAsJsonArray("materials")) {
                JsonObject m = e.getAsJsonObject();
                materials.add(new WandererGen.Material(m.get("id").getAsString(), num(m, "armor", 4),
                        m.has("fireproof") && m.get("fireproof").getAsBoolean(),
                        m.has("texture") ? m.get("texture").getAsString() : "spider"));
            }
            if (o.has("abilities")) for (JsonElement e : o.getAsJsonArray("abilities")) {
                JsonObject a = e.getAsJsonObject();
                abilities.add(new WandererGen.Ability(a.get("id").getAsString(),
                        a.has("delivery") ? a.get("delivery").getAsString() : "touch"));
            }
            if (o.has("name_start")) for (JsonElement e : o.getAsJsonArray("name_start")) start.add(e.getAsString());
            if (o.has("name_end")) for (JsonElement e : o.getAsJsonArray("name_end")) end.add(e.getAsString());
        });
        tables = new WandererGen.Tables(bodies, materials, abilities, start, end).orDefaults();
    }

    private static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }
}
