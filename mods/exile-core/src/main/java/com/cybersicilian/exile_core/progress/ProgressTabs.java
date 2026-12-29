package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * The progression tabs' sidecars, {@code data/<ns>/exile/tabs/<tab>.json}, written by {@code tools/advancements/gen.py}
 * beside each tab's advancements (guide: {@code docs/progression/advancements.md}):
 * <pre>{ "root": "exile_core:landfall/root", "act": 0,
 *   "nodes": ["exile_core:landfall/stump", ...],            // in the tab's order
 *   "required": ["exile_core:landfall/stump", ...],         // act tabs: what opens the next act
 *   "notes": { "exile_core:landfall/clay": ["exile_core:first_clay"] },
 *   "flags": { "pottery": "exile_core:landfall/clay" },
 *   "shared": { "exile_commons:commons/founding": "town" } }   // nodes a group closes together (#262)</pre>
 * Vanilla's advancement tree holds the nodes; this holds what it can't: the act, the order, notes and old flags.
 */
public final class ProgressTabs extends SimpleJsonResourceReloadListener {
    public static final ProgressTabs INSTANCE = new ProgressTabs();

    /** One tab: its root, its act ({@code -1} for a trade tab), its nodes in order, and what earning a node writes. */
    public record Tab(ResourceLocation id, ResourceLocation root, int act, List<ResourceLocation> nodes,
                      List<ResourceLocation> required, Map<ResourceLocation, List<String>> notes,
                      Map<ResourceLocation, String> shared) {
        public boolean isAct() { return act >= 0; }
    }

    private volatile List<Tab> tabs = List.of();
    private volatile Map<ResourceLocation, Tab> byRoot = Map.of();
    private volatile Map<ResourceLocation, Tab> byNode = Map.of();
    private volatile Map<String, ResourceLocation> flags = Map.of();

    private ProgressTabs() { super(new Gson(), "exile/tabs"); }

    /** Every tab, act tabs first by act, then trade tabs by id. */
    public List<Tab> tabs() { return tabs; }

    /** Reloaded with the tabs. Includes roots, even for tabs with no children. */
    public java.util.Set<ResourceLocation> sharedIds() { return byNode.keySet(); }

    /** The tab whose root this is, or null. */
    @Nullable
    public Tab byRoot(ResourceLocation root) { return byRoot.get(root); }

    /** The tab a node (or root) belongs to, or null. */
    @Nullable
    public Tab byNode(ResourceLocation node) { return byNode.get(node); }

    /** The advancement an old Lead flag now names ({@code pottery}, {@code exile_core:fire}), or null. */
    @Nullable
    public ResourceLocation flag(String flag) {
        ResourceLocation rl = flags.get(flag);
        if (rl != null) return rl;
        int colon = flag.indexOf(':');
        return colon < 0 ? null : flags.get(flag.substring(colon + 1));
    }

    /** The kind of group that shares {@code node} ({@code town}), or null when it is the player's alone. */
    @Nullable
    public String sharedKind(ResourceLocation node) {
        Tab t = byNode.get(node);
        return t == null ? null : t.shared().get(node);
    }

    /** The notes earning {@code node} writes. */
    public List<String> notes(ResourceLocation node) {
        Tab t = byNode.get(node);
        return t == null ? List.of() : t.notes().getOrDefault(node, List.of());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Tab> out = new ArrayList<>();
        Map<String, ResourceLocation> fl = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                ResourceLocation root = ResourceLocation.parse(GsonHelper.getAsString(o, "root"));
                Map<ResourceLocation, List<String>> notes = new HashMap<>();
                if (o.has("notes")) {
                    o.getAsJsonObject("notes").entrySet().forEach(e -> {
                        List<String> ids = new ArrayList<>();
                        e.getValue().getAsJsonArray().forEach(n -> ids.add(n.getAsString()));
                        notes.put(ResourceLocation.parse(e.getKey()), List.copyOf(ids));
                    });
                }
                if (o.has("flags")) {
                    o.getAsJsonObject("flags").entrySet()
                            .forEach(e -> fl.put(e.getKey(), ResourceLocation.parse(e.getValue().getAsString())));
                }
                Map<ResourceLocation, String> shared = new HashMap<>();
                if (o.has("shared")) {
                    o.getAsJsonObject("shared").entrySet()
                            .forEach(e -> shared.put(ResourceLocation.parse(e.getKey()), e.getValue().getAsString()));
                }
                out.add(new Tab(file, root, GsonHelper.getAsInt(o, "act", -1), ids(o, "nodes"), ids(o, "required"),
                        Map.copyOf(notes), Map.copyOf(shared)));
            } catch (RuntimeException e) {
                ExileCore.LOGGER.error("Bad progression tab {}: {}", file, e.getMessage());
            }
        });
        out.sort(Comparator.comparingInt((Tab t) -> t.act() < 0 ? Integer.MAX_VALUE : t.act())
                .thenComparing(t -> t.id().toString()));
        Map<ResourceLocation, Tab> roots = new HashMap<>(), nodes = new HashMap<>();
        for (Tab t : out) {
            roots.put(t.root(), t);
            nodes.put(t.root(), t);
            for (ResourceLocation n : t.nodes()) nodes.put(n, t);
        }
        tabs = List.copyOf(out);
        byRoot = Map.copyOf(roots);
        byNode = Map.copyOf(nodes);
        flags = Map.copyOf(fl);
        ExileCore.LOGGER.info("Progression: {} tabs, {} nodes", out.size(), nodes.size() - out.size());
    }

    private static List<ResourceLocation> ids(JsonObject o, String key) {
        List<ResourceLocation> out = new ArrayList<>();
        if (o.has(key)) o.getAsJsonArray(key).forEach(e -> out.add(ResourceLocation.parse(e.getAsString())));
        return List.copyOf(out);
    }
}
