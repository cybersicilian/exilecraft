package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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

    /** A tab's root, and its act (null for a trade). */
    public record Entry(ResourceLocation root, @Nullable Integer act) {}

    /** A root in the tree the client holds, with its act. */
    public record Root(AdvancementNode node, @Nullable Integer act) {}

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
                    out.add(new Entry(ResourceLocation.parse(o.get("root").getAsString()), act));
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
            if (n != null && seen.add(e.root())) out.add(new Root(n, e.act()));
        }
        for (AdvancementNode n : tree.roots()) {
            if (seen.add(n.holder().id())) out.add(new Root(n, null));
        }
        return out;
    }
}
