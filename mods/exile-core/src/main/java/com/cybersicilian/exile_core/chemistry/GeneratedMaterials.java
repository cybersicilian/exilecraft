package com.cybersicilian.exile_core.chemistry;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Expand generated families only for registered items. Recipes still own eligibility and yields. */
record GeneratedMaterials(Map<String, List<String>> rows, Set<String> inferred) {
    private record Rule(Pattern pattern, List<String> stock) {}

    static GeneratedMaterials expand(Map<String, List<String>> base, Iterable<String> ids,
                                     JsonElement file, boolean fitted) {
        if (file == null) return new GeneratedMaterials(base, Set.of());
        var namespaces = new HashSet<String>();
        for (var name : file.getAsJsonObject().getAsJsonArray("namespaces")) namespaces.add(name.getAsString());
        var rules = new ArrayList<Rule>();
        for (var entry : file.getAsJsonObject().getAsJsonArray("families")) {
            var spec = entry.getAsJsonObject();
            var stock = new ArrayList<String>();
            for (var item : spec.getAsJsonArray("stock")) stock.add(item.getAsString());
            if (fitted && spec.has("fitting")) stock.add(spec.get("fitting").getAsString());
            rules.add(new Rule(Pattern.compile(spec.get("pattern").getAsString()), stock));
        }
        var rows = new HashMap<>(base);
        var inferred = new HashSet<String>();
        var intern = new HashMap<List<String>, List<String>>();
        var woods = new HashMap<String, List<String>>();
        for (String key : base.keySet()) {
            if (!key.endsWith("_planks")) continue;
            String[] halves = key.split(":", 2);
            String wood = halves[1].substring(0, halves[1].length() - "_planks".length());
            woods.computeIfAbsent(halves[0], ignored -> new ArrayList<>()).add(wood);
        }
        woods.values().forEach(names -> names.sort(java.util.Comparator.comparingInt(String::length).reversed()));
        for (String id : ids) {
            if (!namespaces.contains(id.substring(0, id.indexOf(':')))) continue;
            LinkedHashSet<String> symbols = null;
            for (var rule : rules) {
                if (!rule.pattern().matcher(id).matches()) continue;
                if (symbols == null) symbols = new LinkedHashSet<>(base.getOrDefault(id, List.of()));
                for (String part : rule.stock()) {
                    String key = part.equals("minecraft:oak_planks") ? timber(id, woods) : part;
                    symbols.addAll(base.getOrDefault(key, List.of()));
                }
            }
            if (symbols == null || symbols.isEmpty()) continue;
            rows.put(id, intern.computeIfAbsent(List.copyOf(symbols), key -> key));
            inferred.add(id);
        }
        return new GeneratedMaterials(Map.copyOf(rows), Set.copyOf(inferred));
    }

    /** Match a whole wood name, including multiword species and stripped or rope-prefixed variants. */
    private static String timber(String id, Map<String, List<String>> woods) {
        String[] path = id.substring(id.indexOf(':') + 1).split("/");
        if (path.length >= 2) {
            String mod = path[path.length - 2];
            String name = "_" + path[path.length - 1] + "_";
            for (String wood : woods.getOrDefault(mod, List.of())) {
                if (name.contains("_" + wood + "_")) return mod + ":" + wood + "_planks";
            }
        }
        return "minecraft:oak_planks";
    }
}
