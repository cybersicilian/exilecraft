package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.bestiary.PlantNames;
import com.cybersicilian.exile.rules.bestiary.Systema;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.PlantLatin;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.HasSpecies;
import com.cybersicilian.exile_core.itemtext.ItemSubtitles;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The Systema's scientific name under an item's name, in grey italics as a naturalist writes it: a plant's every item
 * ("Quercus robur" on an oak sapling, log, leaves and seed) from the herbarium, every part of a tree by its stem
 * ({@link PlantNames}), and a creature's items from its species: its
 * spawn egg, its bucket ({@code cod_bucket}) and an item that is the creature itself ({@code minecraft:cod}). The same
 * names show on Jade's look-at panel for creatures and plant blocks ({@code compat/jade/SystemaJade}); a person of a
 * playable species (a townsperson, a player) shows their species' name from the table's {@code peoples}, not their
 * entity type's.
 *
 * <p>The table is {@code assets/exile_core/systema.json}, generated with the server's taxonomy files by
 * {@code tools/bestiary/gen_systema.py} from {@code species.csv}, {@code flora.csv} and {@code peoples.csv}, so the
 * bestiary, the herbarium and the tooltips say the same thing. A resource pack can replace it; it reloads with
 * resources.
 */
public final class TaxonTooltips {
    static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "systema.json");
    /** Item path wrappers around a creature's entity path: {@code axolotl_bucket}, {@code fox_spawn_egg}. */
    static final List<String> SUFFIXES = List.of("_bucket", "_spawn_egg");
    static final List<String> PREFIXES = List.of("spawn_egg_");

    private static Map<String, String> entities = Map.of();
    private static Systema systema = new Systema(Map.of(), Map.of());
    private static PlantNames plants = new PlantNames(Map.of());
    /** Playable species id ({@code exile/characters/species.json}) to its scientific name. */
    private static Map<String, String> peoples = Map.of();

    private TaxonTooltips() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) TaxonTooltips::load));
        ItemSubtitles.register(TaxonTooltips::subtitle);
    }

    static void load(ResourceManager rm) {
        Optional<Resource> res = rm.getResource(TABLE);
        if (res.isEmpty()) {
            entities = peoples = Map.of();
            plants = new PlantNames(Map.of());
            systema = new Systema(Map.of(), Map.of());
            return;
        }
        try (Reader r = res.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            entities = strings(root, "entities");
            plants = new PlantNames(strings(root, "items"));
            peoples = strings(root, "peoples");
            systema = new Systema(lineages(root), entities);
        } catch (Exception ex) { // a broken table should cost the Latin line, not the game
            ExileCore.LOGGER.warn("Could not read {}: {}", TABLE, ex.getMessage());
            entities = peoples = Map.of();
            plants = new PlantNames(Map.of());
            systema = new Systema(Map.of(), Map.of());
        }
    }

    private static Map<String, List<String>> lineages(JsonObject root) {
        if (!root.has("genera")) return Map.of();
        Map<String, List<String>> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> en : root.getAsJsonObject("genera").entrySet()) {
            out.put(en.getKey(), en.getValue().getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList());
        }
        return out;
    }

    /** The client's copy of the Systema: every creature's name and the tree above its genus. */
    public static Systema systema() { return systema; }

    private static Map<String, String> strings(JsonObject root, String key) {
        if (!root.has(key)) return Map.of();
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> en : root.getAsJsonObject(key).entrySet()) out.put(en.getKey(), en.getValue().getAsString());
        return out;
    }

    static @Nullable Component subtitle(ItemStack stack) {
        String taxon = taxon(stack);
        return taxon == null ? null : Component.literal(taxon).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
    }

    /** The stack's scientific name: the herbarium's for the item, else its creature's; {@code null} when unnamed. */
    public static @Nullable String taxon(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String plant = plants.taxon(id.toString());
        if (plant != null) return PlantLatin.shown(plant);   // grass and shrubs only once studied
        if (stack.getItem() instanceof SpawnEggItem egg) {
            String named = entities.get(BuiltInRegistries.ENTITY_TYPE.getKey(egg.getType(stack)).toString());
            if (named != null) return named;
        }
        for (String entity : creatureIds(id)) {
            String named = entities.get(entity);
            if (named != null) return named;
        }
        return null;
    }

    /**
     * A creature's scientific name: a person's species' when they are of one (a townsperson whatever their species, a
     * player by their character), else their entity type's; {@code null} when the Systema has none.
     */
    public static @Nullable String taxon(Entity entity) {
        String species = entity instanceof HasSpecies h ? h.species()
                : entity instanceof Player p && p.hasData(Characters.DATA) ? p.getData(Characters.DATA).species() : null;
        String named = species == null ? null : peoples.get(species);
        return named != null ? named : taxon(entity.getType());
    }

    /** A creature's scientific name by its entity type; {@code null} when the Systema has none. */
    public static @Nullable String taxon(EntityType<?> type) {
        return entities.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    /**
     * A plant block's scientific name: the block's own id or the tree it is a part of ({@link PlantNames}), else the
     * item a player would pick from it (a Dynamic Trees branch picks its seed).
     */
    public static @Nullable String taxon(Block block, ItemStack picked) {
        String named = plants.taxon(BuiltInRegistries.BLOCK.getKey(block).toString());
        return named != null ? PlantLatin.shown(named) : picked.isEmpty() ? null : taxon(picked);
    }

    /** The entity ids an item id may stand for: itself, then with a bucket or spawn-egg wrapper taken off. */
    static List<String> creatureIds(ResourceLocation item) {
        String ns = item.getNamespace() + ":", path = item.getPath();
        List<String> out = new ArrayList<>(List.of(ns + path));
        for (String s : SUFFIXES) if (path.endsWith(s)) out.add(ns + path.substring(0, path.length() - s.length()));
        for (String p : PREFIXES) if (path.startsWith(p)) out.add(ns + path.substring(p.length()));
        return out;
    }
}
