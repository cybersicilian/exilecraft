package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Strips every advancement the pack doesn't own before vanilla parses them (the mixin at the head of
 * {@code ServerAdvancementManager#apply} calls {@link #apply}). Rules, merged across data packs, from
 * {@code data/<ns>/exile/advancement_filter.json}: {@code {"keep": [globs], "silent": [globs]}}.
 * <ul>
 *   <li>{@code keep}: loaded as written (the progression tabs).</li>
 *   <li>{@code silent}: loaded without {@code display} or {@code parent}: an invisible switch that code or other
 *       advancements read (Twilight Forest's progress locks, the dimension locks).</li>
 *   <li>Anything else with no {@code display}, except recipe unlocks: kept, it is already a switch.</li>
 *   <li>Everything else, recipe unlocks included: dropped.</li>
 * </ul>
 * A kept node whose {@code neoforge:mod_loaded} condition fails is dropped here, so the tree can be mended: a displayed
 * node whose parent was dropped hangs from its nearest ancestor left (or is dropped when none is), and a switch with
 * no display loses its parent, so vanilla drops nothing as an orphan.
 */
public final class AdvancementFilter {
    /** The rules: globs over advancement ids (an id, or {@code *} for any run of characters). */
    public record Rules(List<String> keep, List<String> silent) {
        static final Rules NONE = new Rules(List.of(), List.of());

        public boolean isEmpty() { return keep.isEmpty() && silent.isEmpty(); }
    }

    /** What a pass did, for the log and tests. */
    public record Result(int kept, int silenced, int switches, int dropped) {}

    private AdvancementFilter() {}

    /** Filters the loaded advancement files in place, by the rules the resource manager holds. */
    public static void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm) {
        Rules rules = rules(rm);
        if (rules.isEmpty()) return;   // no rules loaded (a vanilla-only test world): leave everything
        Result r = filter(files, rules);
        ExileCore.LOGGER.info("Advancements: {} kept, {} silenced, {} switches kept, {} dropped",
                r.kept(), r.silenced(), r.switches(), r.dropped());
    }

    /** The filter itself, on plain JSON. */
    public static Result filter(Map<ResourceLocation, JsonElement> files, Rules rules) {
        return filter(files, rules, modid -> net.neoforged.fml.ModList.get().isLoaded(modid));
    }

    /** The filter, with whether a mod is loaded given (tests pass their own). */
    public static Result filter(Map<ResourceLocation, JsonElement> files, Rules rules, Predicate<String> modLoaded) {
        Map<ResourceLocation, ResourceLocation> parents = new HashMap<>();
        files.forEach((id, json) -> {
            if (json.isJsonObject() && json.getAsJsonObject().has("parent")) {
                ResourceLocation p = ResourceLocation.tryParse(json.getAsJsonObject().get("parent").getAsString());
                if (p != null) parents.put(id, p);
            }
        });
        int kept = 0, silenced = 0, switches = 0, dropped = 0;
        for (Iterator<Map.Entry<ResourceLocation, JsonElement>> it = files.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<ResourceLocation, JsonElement> e = it.next();
            String id = e.getKey().toString();
            JsonObject json = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject() : null;
            if (matches(rules.keep(), id)) {
                if (json != null && !modsLoaded(json, modLoaded)) {   // its mod is missing: NeoForge would skip it anyway
                    it.remove();
                    dropped++;
                    continue;
                }
                kept++;
            } else if (json != null && matches(rules.silent(), id)) {
                JsonObject quiet = json.deepCopy();
                quiet.remove("display");
                quiet.remove("parent");
                e.setValue(quiet);
                silenced++;
            } else if (json != null && !json.has("display") && !e.getKey().getPath().startsWith("recipes/")) {
                switches++;
            } else {
                it.remove();
                dropped++;
            }
        }
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject json = e.getValue().getAsJsonObject();
            if (!json.has("parent")) continue;
            ResourceLocation parent = ResourceLocation.tryParse(json.get("parent").getAsString());
            if (parent != null && files.containsKey(parent)) continue;
            JsonObject orphan = json.deepCopy();
            ResourceLocation up = parent;
            while (up != null && !files.containsKey(up)) up = parents.get(up);
            if (up != null && json.has("display")) orphan.addProperty("parent", up.toString());   // hangs from the nearest ancestor left
            else orphan.remove("parent");
            e.setValue(orphan);
        }
        // a displayed node with no ancestor left would open a tab of its own: drop it instead
        for (Iterator<Map.Entry<ResourceLocation, JsonElement>> it = files.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<ResourceLocation, JsonElement> e = it.next();
            JsonObject json = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject() : null;
            if (json != null && json.has("display") && !json.has("parent") && parents.containsKey(e.getKey())) {
                it.remove();
                kept--;
                dropped++;
            }
        }
        return new Result(kept, silenced, switches, dropped);
    }

    /** Whether every {@code neoforge:mod_loaded} condition on the file names a loaded mod (other conditions: NeoForge's). */
    static boolean modsLoaded(JsonObject json, Predicate<String> modLoaded) {
        if (!json.has("neoforge:conditions")) return true;
        for (JsonElement c : json.getAsJsonArray("neoforge:conditions")) {
            if (!c.isJsonObject()) continue;
            JsonObject o = c.getAsJsonObject();
            if (o.has("type") && "neoforge:mod_loaded".equals(o.get("type").getAsString()) && o.has("modid")
                    && !modLoaded.test(o.get("modid").getAsString())) return false;
        }
        return true;
    }

    static boolean matches(List<String> globs, String id) {
        for (String g : globs) if (HintBook.glob(g, id)) return true;
        return false;
    }

    /** Every {@code exile/advancement_filter.json} in every namespace, every pack, merged. */
    static Rules rules(ResourceManager rm) {
        List<String> keep = new ArrayList<>(), silent = new ArrayList<>();
        for (String ns : rm.getNamespaces()) {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(ns, "exile/advancement_filter.json");
            for (Resource res : rm.getResourceStack(file)) {
                try (Reader r = res.openAsReader()) {
                    JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                    if (o.has("keep")) o.getAsJsonArray("keep").forEach(x -> keep.add(x.getAsString()));
                    if (o.has("silent")) o.getAsJsonArray("silent").forEach(x -> silent.add(x.getAsString()));
                } catch (Exception ex) {
                    ExileCore.LOGGER.error("Bad advancement filter {}: {}", file, ex.getMessage());
                }
            }
        }
        return keep.isEmpty() && silent.isEmpty() ? Rules.NONE : new Rules(List.copyOf(keep), List.copyOf(silent));
    }
}
