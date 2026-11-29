package com.cybersicilian.exile_frontier.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Reads every {@code data/<namespace>/exile/bestiary/*.json} on reload and checks it against Core's format
 * ({@link BestiaryEntry}), then checks that every living Frontier entity type has one (design rule: no mob without a
 * bestiary entry). It is a check, not the book: the Artificer's Bestiary itself is Exile Core's (#19), and once Core
 * reads these files this listener goes. Frontier ships only the data (#18).
 */
public final class BestiaryCheck extends SimpleJsonResourceReloadListener {
    /**
     * Every living Frontier entity type. Adding one means: attributes in {@code ExileFrontier.attributes}, a
     * renderer in {@code FrontierClient}, a loot table, and a bestiary entry; this list makes the last one a
     * startup error instead of a forgotten page.
     */
    public static final List<DeferredHolder<EntityType<?>, ? extends EntityType<?>>> LIVING = List.of(
            FrontierRegistries.TOLLING_RING, FrontierRegistries.TOLLING_BELL,
            FrontierRegistries.FOUNDRY_KEEPER,
            FrontierRegistries.SLAG_REGENT,
            FrontierRegistries.GALE_ORRERY, FrontierRegistries.ORRERY_PLANET);

    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<ResourceLocation, BestiaryEntry> entries = Map.of();

    public BestiaryCheck() {
        super(GSON, "exile/bestiary");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, BestiaryEntry> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            BestiaryEntry entry;
            try {
                entry = BestiaryEntry.parse(json.toString());
            } catch (IllegalArgumentException e) {
                ExileFrontier.LOG.error("Bestiary entry {} does not parse: {}", id, e.getMessage());
                return;
            }
            List<String> problems = entry.problems();
            if (!problems.isEmpty()) {
                ExileFrontier.LOG.error("Bestiary entry {} is invalid: {}", id, String.join("; ", problems));
                return;
            }
            ResourceLocation entity = ResourceLocation.tryParse(entry.entity());
            if (entity == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) {
                ExileFrontier.LOG.warn("Bestiary entry {} names an unknown entity {}", id, entry.entity());
                return;
            }
            if (!entity.equals(id)) {
                ExileFrontier.LOG.warn("Bestiary entry {} should be named after its entity {}", id, entity);
            }
            loaded.put(entity, entry);
        });
        entries = Map.copyOf(loaded);
        int missing = 0;
        for (DeferredHolder<EntityType<?>, ? extends EntityType<?>> type : LIVING) {
            if (!loaded.containsKey(type.getId())) {
                missing++;
                ExileFrontier.LOG.error("No bestiary entry for {}: every Frontier mob and boss needs one (#18)", type.getId());
            }
        }
        ExileFrontier.LOG.info("Checked {} bestiary entries; {} Frontier mobs without one", loaded.size(), missing);
    }

    /** The checked entry for an entity type, if it has one. */
    public static Optional<BestiaryEntry> get(ResourceLocation entity) {
        return Optional.ofNullable(entries.get(entity));
    }
}
