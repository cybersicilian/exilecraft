package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A world-free index of registered stories. Bindings use stable book and chapter ids in every language. */
public final class GuideLessons {
    record Target(String id, boolean station) {}

    private final Set<String> installed = new HashSet<>();
    private final Map<String, Set<String>> processes = new HashMap<>();
    private final Set<String> demonstrations = new HashSet<>();

    public void register(String item, String key, String family) {
        installed.add(key);
        // A construction material or skill icon is rarely the subject of its board.
        if (!Set.of("rooms", "frames", "skills").contains(family) && !item.startsWith("minecraft:"))
            processes.computeIfAbsent(item, k -> new HashSet<>()).add(key);
    }

    public void demonstration(String item) {
        if (!item.startsWith("minecraft:")) demonstrations.add(item);
    }

    List<Target> resolve(JsonObject bindings, String book, GuideBook.Section section) {
        var result = new LinkedHashSet<Target>();
        var chapters = bindings.get(book);
        if (chapters != null && chapters.isJsonObject()) {
            var lessons = chapters.getAsJsonObject().get(section.id());
            if (lessons != null && lessons.isJsonArray()) {
                for (var lesson : lessons.getAsJsonArray()) {
                    if (!lesson.isJsonPrimitive()) continue;
                    String key = "exile_core.ponder." + lesson.getAsString();
                    if (installed.contains(key)) result.add(new Target(key, false));
                }
            }
        }
        for (String item : section.items()) {
            if (demonstrations.contains(item)) result.add(new Target(item, true));
            var candidates = processes.get(item);
            if (candidates != null && candidates.size() == 1)
                result.add(new Target(candidates.iterator().next(), false));
        }
        return List.copyOf(result);
    }
}
