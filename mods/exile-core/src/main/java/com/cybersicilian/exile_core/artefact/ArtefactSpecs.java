package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

/**
 * The Artefacts a server can hold, from {@code data/<ns>/exile/artefacts/<id>.json} (any mod or datapack):
 *
 * <pre>{@code {"item": "exile_tinkers:ember_choir", "act": 5, "archetype": "magic", "source": "craft",
 *  "plan": "exile_tinkers:ember_choir"}
 * {"item": "...", "act": 3, "archetype": "ranged", "source": "find"}
 * {"item": "...", "act": 7, "archetype": "melee", "source": "buy", "seller": "exile_legends:emporium", "price": 4000}}</pre>
 *
 * {@code source} says how it is made: {@code craft} by the prefab plan {@code plan} (Exile Tinkers' bench, graded by
 * the quality system), {@code find} through the loot function {@code exile_core:artefact} in a loot table, {@code buy}
 * from the seller {@code seller} for {@code price} copper. Its name is the translation key
 * {@code artefact.<ns>.<path>}. A file whose item is missing is skipped, so an Artefact of an absent mod costs nothing.
 */
public final class ArtefactSpecs extends SimpleJsonResourceReloadListener {
    public static final ArtefactSpecs INSTANCE = new ArtefactSpecs();

    public enum Source { CRAFT, FIND, BUY }

    /** One Artefact as data. */
    public record Spec(ResourceLocation id, Item item, int act, String archetype, Source source,
                       Optional<ResourceLocation> plan, Optional<ResourceLocation> seller, long price) {
        /** {@code artefact.<ns>.<path>}: its name. */
        public String nameKey() {
            return "artefact." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        }
    }

    private volatile Map<ResourceLocation, Spec> specs = Map.of();

    private ArtefactSpecs() {
        super(new Gson(), "exile/artefacts");
    }

    public Map<ResourceLocation, Spec> all() {
        return specs;
    }

    public Optional<Spec> get(ResourceLocation id) {
        return Optional.ofNullable(specs.get(id));
    }

    /** The Artefact a prefab plan crafts, if any. */
    public Optional<Spec> craftedBy(ResourceLocation plan) {
        return specs.values().stream().filter(s -> s.source() == Source.CRAFT && s.plan().filter(plan::equals).isPresent())
                .findFirst();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Spec> out = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            try {
                parse(id, json.getAsJsonObject()).ifPresent(s -> out.put(id, s));
            } catch (RuntimeException e) {
                ExileCore.LOGGER.warn("Artefact {} skipped: {}", id, e.getMessage());
            }
        });
        specs = Map.copyOf(out);
        ExileCore.LOGGER.info("Artefacts: {} of {} loaded", out.size(), files.size());
    }

    static Optional<Spec> parse(ResourceLocation id, JsonObject json) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(json, "item")));
        if (item.isEmpty()) return Optional.empty();
        Source source = Source.valueOf(GsonHelper.getAsString(json, "source").toUpperCase(Locale.ROOT));
        Optional<ResourceLocation> plan = optional(json, "plan"), seller = optional(json, "seller");
        if (source == Source.CRAFT && plan.isEmpty()) throw new IllegalArgumentException("a craft Artefact names its plan");
        if (source == Source.BUY && seller.isEmpty()) throw new IllegalArgumentException("a bought Artefact names its seller");
        return Optional.of(new Spec(id, item.get(), GsonHelper.getAsInt(json, "act"),
                GsonHelper.getAsString(json, "archetype"), source, plan, seller, GsonHelper.getAsLong(json, "price", 0L)));
    }

    private static Optional<ResourceLocation> optional(JsonObject json, String key) {
        return json.has(key) ? Optional.of(ResourceLocation.parse(json.get(key).getAsString())) : Optional.empty();
    }

    /** Bought Artefacts this seller may list at {@code act}, in file order. */
    public List<Spec> soldBy(ResourceLocation seller, int act) {
        return specs.values().stream().filter(s -> s.source() == Source.BUY && s.act() <= act
                && s.seller().filter(seller::equals).isPresent()).toList();
    }
}
