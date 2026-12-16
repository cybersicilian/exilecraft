package com.cybersicilian.exile_core.process.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.process.Process;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The process registry on the client, from {@code assets/<ns>/exile_processes/*.json} (docs/process-registry.md). Every mod may
 * add a file of its own; one file is one family. Read by the how-to cards ({@code HintCards}), the item tooltip's goal
 * line ({@link ProcessTooltip}) and the Ledger's Processes page; {@code tools/diegetics/audit.py} checks the same files.
 */
public final class Processes extends SimpleJsonResourceReloadListener {
    private static volatile List<Process> all = List.of();

    private Processes() { super(new Gson(), "exile_processes"); }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new Processes()));
        ProcessTooltip.init();
    }

    /** Every process, by act, then family, then name key. */
    public static List<Process> all() { return all; }

    /**
     * The process the how-to card with the text key {@code text} teaches. Several processes may share one card (the workshop
     * table's card serves the lab and the textile room), so a card standing by a block takes the one worked at
     * {@code at}; with none, or no block, the first.
     */
    public static Optional<Process> forCard(String text, @Nullable BlockState at) {
        Process first = null;
        for (Process p : all) {
            if (!p.taughtBy(text)) continue;
            if (at == null || p.worksAt(at)) return Optional.of(p);
            if (first == null) first = p;
        }
        return Optional.ofNullable(first);
    }

    /** The first process worked at {@code state}. */
    public static Optional<Process> forBlock(BlockState state) {
        for (Process p : all) if (p.worksAt(state)) return Optional.of(p);
        return Optional.empty();
    }

    /** The process an item's block is worked at, for its tooltip. */
    public static Optional<Process> forItem(Item item) {
        return item instanceof BlockItem b ? forBlock(b.getBlock().defaultBlockState()) : Optional.empty();
    }

    /** The items an id or {@code #tag} names, as icons: the item itself, or the tag's first. */
    public static Optional<ItemStack> icon(String id) {
        if (id.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(id.substring(1));
            if (tag == null) return Optional.empty();
            return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tag))
                    .flatMap(set -> set.stream().findFirst()).map(h -> new ItemStack(h.value()));
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Process> out = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject doc = json.getAsJsonObject();
                String family = doc.get("family").getAsString();
                for (Map.Entry<String, JsonElement> e : doc.getAsJsonObject("processes").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    out.add(new Process(e.getKey(), family, o.get("act").getAsInt(), str(o, "skill"), list(o, "blocks"),
                            str(o, "hint"), list(o, "cards"), str(o, "kit"), list(o, "in"), list(o, "out"), list(o, "feeds"), o.get("steps").getAsInt(), lit(o),
                            list(o, "icons")));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Bad process file {}: {}", file, ex.getMessage());   // one typo drops only its family
            }
        });
        out.sort(Comparator.comparingInt(Process::act).thenComparing(Process::family).thenComparing(Process::id));
        all = List.copyOf(out);
    }

    private static String str(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }

    /** {@code "lit": {"load:fuel": 2, "take": 4}}: which step a block's next-step key lights. */
    private static Map<String, Integer> lit(JsonObject o) {
        if (!o.has("lit")) return Map.of();
        Map<String, Integer> out = new java.util.HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("lit").entrySet()) out.put(e.getKey(), e.getValue().getAsInt());
        return out;
    }

    private static List<String> list(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        List<String> out = new ArrayList<>();
        for (JsonElement e : (JsonArray) o.get(key)) out.add(e.getAsString());
        return out;
    }
}
