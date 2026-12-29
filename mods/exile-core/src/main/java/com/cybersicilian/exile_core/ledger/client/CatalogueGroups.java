package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.recipes.BrowseGroups;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Catalogue.Entry;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Project only the rows that have already passed discovery and filters. Typed searches stay exact. */
final class CatalogueGroups {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("exile_core", "catalogue_groups.json");
    private List<Entry> source;
    private int generation = -1, cursor;
    private BrowseGroups<Entry> rows;
    private final Map<String, String> byId = new HashMap<>();
    private final List<String> woodShapes = new ArrayList<>();

    private void load() {
        byId.clear();
        woodShapes.clear();
        var resource = Minecraft.getInstance().getResourceManager().getResource(FILE);
        if (resource.isEmpty()) return;
        try (var in = resource.get().openAsReader()) {
            var root = JsonParser.parseReader(in).getAsJsonObject();
            root.getAsJsonObject("groups").entrySet().forEach(group -> {
                for (var member : group.getValue().getAsJsonArray()) byId.put(member.getAsString(), group.getKey());
            });
            for (var shape : root.getAsJsonArray("wood_shapes")) woodShapes.add(shape.getAsString());
        } catch (Exception e) {
            ExileCore.LOGGER.warn("Could not read {}", FILE, e);
            byId.clear();
            woodShapes.clear();
        }
    }

    private String group(String id) {
        String key = byId.get(id);
        if (key != null) return key;
        if (id.startsWith("everycomp:hc/") || id.startsWith("handcrafted:")) {
            for (String shape : woodShapes) if (id.endsWith("_" + shape)) return shape;
        }
        return null;
    }

    BrowseGroups<Entry> step(List<Entry> entries) {
        boolean refresh = generation != Catalogue.generation();
        if (refresh) load();
        if (refresh || source != entries || entries.size() < cursor) {
            source = entries;
            generation = Catalogue.generation();
            cursor = 0;
            rows = new BrowseGroups<>();
        }
        long until = Util.getNanos() + 1_000_000;
        while (cursor < entries.size()) {
            Entry e = entries.get(cursor++);
            String id = e.thing instanceof ItemThing ? e.thing.id().toString() : "";
            String key = group(id);
            boolean original = id.equals("ae2wtlib:wireless_universal_terminal")
                    || id.startsWith("handcrafted:oak_") || id.startsWith("minecraft:")
                    || (id.startsWith("create:") && key != null && key.startsWith("kinetics/"));
            rows.add(e, key, original);
            if ((cursor & 63) == 0 && Util.getNanos() >= until) break;
        }
        return rows;
    }
}
