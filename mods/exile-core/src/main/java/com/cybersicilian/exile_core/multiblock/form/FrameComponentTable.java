package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Apply component and finish choices to the pattern before the shared matcher, guide and
 * construction robots see it. Preserve every original symbol, position and interaction. */
public final class FrameComponentTable {
    private FrameComponentTable() {}

    public static void apply(ResourceManager resources, Map<ResourceLocation, JsonElement> definitions) {
        var file = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "exile/frame_components.json");
        var resource = resources.getResource(file);
        if (resource.isEmpty()) return;
        try (var reader = resource.get().openAsReader()) {
            var rows = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : definitions.entrySet()) {
                var id = entry.getKey();
                var row = profile(rows, id, entry.getValue().getAsJsonObject());
                if (row != null && !apply(entry.getValue().getAsJsonObject(), row))
                    ExileCore.LOGGER.warn("Different pattern for {}, leaving its component choices unchanged", id);
            }
        } catch (IOException | RuntimeException ex) {
            throw new IllegalArgumentException("Invalid construction data in " + file, ex);
        }
    }

    static JsonObject profile(JsonObject rows, ResourceLocation id, JsonObject definition) {
        var exact = rows.getAsJsonObject(id.toString());
        if (exact != null) return exact;
        String name = id.toString();
        int end = name.lastIndexOf('/');
        if (end < 0) return null;
        var folder = rows.getAsJsonObject(name.substring(0, end + 1));
        if (folder == null) return null;
        var row = folder.deepCopy();
        row.getAsJsonObject("slots").keySet().retainAll(definition.getAsJsonObject("keys").keySet());
        return row.getAsJsonObject("slots").size() == 0 ? null : row;
    }

    static boolean apply(JsonObject definition, JsonObject row) {
        JsonObject keys = definition.getAsJsonObject("keys");
        // A replacement pack may reuse the same definition id with a different layout.
        if (!row.get("controller").equals(definition.get("controller"))) return false;
        for (var entry : row.getAsJsonObject("slots").entrySet()) {
            JsonElement existing = keys.get(entry.getKey());
            if (existing == null || !entry.getValue().getAsJsonObject().get("base").equals(existing)) return false;
        }
        for (var entry : row.getAsJsonObject("slots").entrySet()) {
            keys.add(entry.getKey(), entry.getValue().getAsJsonObject().get("choices").deepCopy());
        }
        return true;
    }

    static UpgradeStats tune(UpgradeStats base, FrameComponent.Function kind, double bonus) {
        double time = base.workTime(), fuel = base.fuel(), capacity = base.capacity();
        switch (kind) {
            case SPEED -> time = 1 / (1 / time + bonus);
            case CAPACITY -> capacity += bonus;
            case EFFICIENCY -> {
                double efficiency = (fuel > 1 ? 1 - fuel : 1 / fuel - 1) + bonus;
                fuel = efficiency < 0 ? 1 - efficiency : 1 / (1 + efficiency);
            }
        }
        return new UpgradeStats(time, fuel, capacity, base.jobs(), base.yield(), base.count());
    }
}
