package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Shares field notes across colour, sex and seasonal forms while keeping their physical identities. */
final class StudyGroups {
    private StudyGroups() {}

    static Map<ResourceLocation, List<ResourceLocation>> index(Map<ResourceLocation, BestiaryEntry> pages,
                                                               Map<String, String> species) {
        Map<String, List<ResourceLocation>> adults = new HashMap<>();
        pages.forEach((id, page) -> {
            if (!id.getNamespace().equals("butterflies") || page.kind() != BestiaryEntry.Kind.CRITTER) return;
            String name = species.get(id.toString());
            if (name != null) adults.computeIfAbsent(name, k -> new ArrayList<>()).add(id);
        });
        // Prefer the unqualified name. A stable tie break keeps the same page across reloads.
        var order = Comparator.comparingInt((ResourceLocation id) -> id.getPath().length())
                .thenComparing(ResourceLocation::getPath);
        adults.replaceAll((name, ids) -> ids.stream().sorted(order).toList());
        Map<ResourceLocation, List<ResourceLocation>> result = new HashMap<>();
        species.forEach((key, name) -> {
            if (!key.startsWith("butterflies:") || !adults.containsKey(name)) return;
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && (!pages.containsKey(id) || adults.get(name).contains(id))) result.put(id, adults.get(name));
        });
        return Map.copyOf(result);
    }
}
