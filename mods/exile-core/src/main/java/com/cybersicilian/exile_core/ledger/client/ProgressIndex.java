package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * The order the progression tabs stand in: {@code assets/exile_core/progress/tabs.json}, written by
 * {@code tools/advancements/gen.py} (acts 0-10 first, then the trades). The client knows the advancements but not
 * which tab is which act; this says it. Read once per game.
 */
public final class ProgressIndex {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("exile_core", "progress/tabs.json");

    enum Role { MAIN, CHOICE, SIDE }

    /** Roles include cross-tab solutions. A trade can supply a necessary act step. */
    public record Entry(ResourceLocation root, @Nullable Integer act, List<ResourceLocation> route,
                        Map<ResourceLocation, Role> roles) {
        Role role(AdvancementNode node) { return roles.getOrDefault(node.holder().id(), Role.SIDE); }
    }

    public record Root(AdvancementNode node, Entry entry) {}

    private static List<ResourceLocation> ids(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        List<ResourceLocation> ids = new ArrayList<>();
        for (JsonElement id : o.getAsJsonArray(key)) ids.add(ResourceLocation.parse(id.getAsString()));
        return List.copyOf(ids);
    }

    @Nullable private static List<Entry> entries;

    private ProgressIndex() {}

    public static synchronized List<Entry> entries() {
        if (entries != null) return entries;
        List<Entry> out = new ArrayList<>();
        Minecraft.getInstance().getResourceManager().getResource(FILE).ifPresent(r -> {
            try (Reader in = r.openAsReader()) {
                for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                    JsonObject o = e.getAsJsonObject();
                    Integer act = o.has("act") ? o.get("act").getAsInt() : null;
                    Map<ResourceLocation, Role> roles = new HashMap<>();
                    for (ResourceLocation id : ids(o, "main")) roles.put(id, Role.MAIN);
                    for (ResourceLocation id : ids(o, "choices")) roles.put(id, Role.CHOICE);
                    out.add(new Entry(ResourceLocation.parse(o.get("root").getAsString()), act,
                            ids(o, "route"), Map.copyOf(roles)));
                }
            } catch (Exception ex) {
                LOG.warn("Can't read {}: {}", FILE, ex.toString());
            }
        });
        return entries = List.copyOf(out);
    }

    /** The tree's tab roots: the index's in its order, then any root it lacks, in the tree's own order. */
    public static List<Root> roots(AdvancementTree tree) {
        List<Root> out = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (Entry e : entries()) {
            AdvancementNode n = tree.get(e.root());
            if (n != null && seen.add(e.root())) out.add(new Root(n, e));
        }
        for (AdvancementNode n : tree.roots()) {
            if (seen.add(n.holder().id())) out.add(new Root(n, new Entry(n.holder().id(), null, List.of(), Map.of())));
        }
        return out;
    }
}
