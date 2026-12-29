package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.Systema;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.neoforged.fml.ModList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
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
 * page is counted in one warning, so a mod that forgot a page shows up at startup. A form with no page of its own (a
 * caterpillar, a summoned copy) counts for its species' page ({@link Systema#page}).
 */
public final class BestiaryBook extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    private static final FileToIdConverter SPECIES = FileToIdConverter.json("exile/taxonomy/species");
    private static volatile Map<ResourceLocation, BestiaryEntry> entries = Map.of(), forms = Map.of();
    /** The genus table, {@code exile/taxonomy/genera.json}: the ranks above each genus. */
    private static final ResourceLocation GENERA = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "exile/taxonomy/genera.json");
    private static volatile Systema systema = new Systema(Map.of(), Map.of());

    private static volatile Map<ResourceLocation, List<ResourceLocation>> groups = Map.of();

    /** Study and reward identity. Physical displays and released entities keep their actual form. */
    public static ResourceLocation studyKey(ResourceLocation id) {
        var group = groups.get(id);
        return group == null ? id : group.getFirst();
    }

    /** Includes the old individual page keys for saves made before forms shared field notes. */
    public static List<ResourceLocation> studyPages(ResourceLocation id) {
        var group = groups.get(id);
        return group == null ? List.of(id) : group;
    }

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
        forms = forms(manager, loaded);
        int missing = 0;
        StringBuilder names = new StringBuilder();
        for (Map.Entry<ResourceKey<EntityType<?>>, EntityType<?>> e : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
            if (e.getValue().getCategory() == MobCategory.MISC || of(e.getKey().location()).isPresent()) continue;
            missing++;
            names.append(' ').append(e.getKey().location());
        }
        ExileCore.LOGGER.info("Bestiary: {} pages, and {} forms that count for one", loaded.size(), forms.size());
        if (missing > 0) ExileCore.LOGGER.warn("Bestiary: {} living entity types have no page:{}", missing, names);
    }

    /** Every creature the Systema names that has no page of its own, by the page of its species. */
    private static Map<ResourceLocation, BestiaryEntry> forms(ResourceManager manager, Map<ResourceLocation, BestiaryEntry> loaded) {
        Map<String, String> files = new HashMap<>();
        SPECIES.listMatchingResources(manager).forEach((file, resource) -> {
            try (BufferedReader in = resource.openAsReader()) {
                files.put(SPECIES.fileToId(file).getPath(), in.lines().collect(Collectors.joining("\n")));
            } catch (IOException e) {
                ExileCore.LOGGER.error("Taxonomy {} can't be read: {}", file, e.getMessage());
            }
        });
        Systema systema = Systema.parse(genera(manager), files);
        BestiaryBook.systema = systema;
        groups = StudyGroups.index(loaded, systema.species());
        Set<String> pages = loaded.keySet().stream().map(ResourceLocation::toString).collect(Collectors.toSet());
        Map<ResourceLocation, BestiaryEntry> out = new HashMap<>();
        for (String id : systema.species().keySet()) {
            ResourceLocation entity = ResourceLocation.tryParse(id);
            if (entity == null || loaded.containsKey(entity) || !BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) continue;
            if (groups.containsKey(entity)) out.put(entity, loaded.get(studyKey(entity)));
            else systema.page(id, pages).ifPresent(page -> out.put(entity, loaded.get(ResourceLocation.parse(page))));
        }
        return Map.copyOf(out);
    }

    /** The genus table's text, or an empty table when it is missing or unreadable. */
    private static String genera(ResourceManager manager) {
        return manager.getResource(GENERA).map(res -> {
            try (BufferedReader in = res.openAsReader()) {
                return in.lines().collect(Collectors.joining("\n"));
            } catch (IOException e) {
                ExileCore.LOGGER.error("Taxonomy {} can't be read: {}", GENERA, e.getMessage());
                return "{}";
            }
        }).orElse("{}");
    }

    /** The server's Systema: every creature's name and the ranks above its genus (a specimen case reads families). */
    public static Systema systema() { return systema; }

    /** The page a creature's studies count for: its own, else its species'. */
    public static Optional<BestiaryEntry> of(ResourceLocation entity) {
        BestiaryEntry own = entries.get(entity);
        return Optional.ofNullable(own != null ? own : forms.get(entity));
    }

    public static Optional<BestiaryEntry> get(ResourceLocation entity) { return Optional.ofNullable(entries.get(entity)); }

    public static Optional<BestiaryEntry> get(EntityType<?> type) { return get(BuiltInRegistries.ENTITY_TYPE.getKey(type)); }

    public static Map<ResourceLocation, BestiaryEntry> all() { return entries; }
}
