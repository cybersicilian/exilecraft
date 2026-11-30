package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.neoforged.fml.ModList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * The Artificer's Bestiary's pages (design bible: "Combat skills, the bestiary and the map"): every
 * {@code data/<namespace>/exile/bestiary/*.json} of every mod, read through Core's one {@link BestiaryEntry} record
 * (format: {@code docs/bestiary.md}). A bad file is logged as an error and skipped; a living entity type with no
 * page is counted in one warning, so a mod that forgot a page shows up at startup.
 */
public final class BestiaryBook extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<ResourceLocation, BestiaryEntry> entries = Map.of();

    public static final BestiaryBook INSTANCE = new BestiaryBook();

    private BestiaryBook() {
        super(GSON, "exile/bestiary");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, BestiaryEntry> loaded = new LinkedHashMap<>();
        files.forEach((file, json) -> {
            BestiaryEntry entry;
            try {
                entry = BestiaryEntry.parse(json.toString());
            } catch (IllegalArgumentException e) {
                ExileCore.LOGGER.error("Bestiary entry {} does not parse: {}", file, e.getMessage());
                return;
            }
            if (!entry.problems().isEmpty()) {
                ExileCore.LOGGER.error("Bestiary entry {} is invalid: {}", file, String.join("; ", entry.problems()));
                return;
            }
            ResourceLocation entity = ResourceLocation.tryParse(entry.entity());
            if (entity == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) {
                // a page for a mod that isn't installed (a dev run, a trimmed pack) is expected, not a mistake (#1027)
                if (entity != null && !ModList.get().isLoaded(entity.getNamespace())) return;
                ExileCore.LOGGER.warn("Bestiary entry {} names an unknown entity {}", file, entry.entity());
                return;
            }
            if (!entity.equals(file)) ExileCore.LOGGER.warn("Bestiary entry {} should be named after its entity {}", file, entity);
            if (loaded.put(entity, entry) != null) ExileCore.LOGGER.warn("Bestiary has two pages for {}; the later one wins", entity);
        });
        entries = Map.copyOf(loaded);
        int missing = 0;
        StringBuilder names = new StringBuilder();
        for (Map.Entry<ResourceKey<EntityType<?>>, EntityType<?>> e : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
            if (e.getValue().getCategory() == MobCategory.MISC || loaded.containsKey(e.getKey().location())) continue;
            missing++;
            names.append(' ').append(e.getKey().location());
        }
        ExileCore.LOGGER.info("Bestiary: {} pages", loaded.size());
        if (missing > 0) ExileCore.LOGGER.warn("Bestiary: {} living entity types have no page:{}", missing, names);
    }

    public static Optional<BestiaryEntry> get(ResourceLocation entity) { return Optional.ofNullable(entries.get(entity)); }

    public static Optional<BestiaryEntry> get(EntityType<?> type) { return get(BuiltInRegistries.ENTITY_TYPE.getKey(type)); }

    public static Map<ResourceLocation, BestiaryEntry> all() { return entries; }
}
