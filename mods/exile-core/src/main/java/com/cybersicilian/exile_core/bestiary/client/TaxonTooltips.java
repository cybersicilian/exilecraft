package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile_core.ExileCore;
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
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The Systema's scientific name under an item's name, in grey italics as a naturalist writes it: a plant's every item
 * ("Quercus robur" on an oak sapling, log and seed) from the herbarium, and a creature's items from its species: its
 * spawn egg, its bucket ({@code cod_bucket}) and an item that is the creature itself ({@code minecraft:cod}).
 *
 * <p>The table is {@code assets/exile_core/systema.json}, generated with the server's taxonomy files by
 * {@code tools/bestiary/gen_systema.py} from {@code species.csv} and {@code flora.csv}, so the bestiary, the herbarium
 * and the tooltips say the same thing. A resource pack can replace it; it reloads with resources.
 */
public final class TaxonTooltips {
    static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "systema.json");
    /** Item path wrappers around a creature's entity path: {@code axolotl_bucket}, {@code fox_spawn_egg}. */
    static final List<String> SUFFIXES = List.of("_bucket", "_spawn_egg");
    static final List<String> PREFIXES = List.of("spawn_egg_");

    private static Map<String, String> entities = Map.of();
    private static Map<String, String> items = Map.of();

    private TaxonTooltips() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) TaxonTooltips::load));
        ItemSubtitles.register(TaxonTooltips::subtitle);
    }

    static void load(ResourceManager rm) {
        Optional<Resource> res = rm.getResource(TABLE);
        if (res.isEmpty()) {
            entities = items = Map.of();
            return;
        }
        try (Reader r = res.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            entities = strings(root, "entities");
            items = strings(root, "items");
        } catch (Exception ex) { // a broken table should cost the Latin line, not the game
            ExileCore.LOGGER.warn("Could not read {}: {}", TABLE, ex.getMessage());
            entities = items = Map.of();
        }
    }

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
    static @Nullable String taxon(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String plant = items.get(id.toString());
        if (plant != null) return plant;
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

    /** The entity ids an item id may stand for: itself, then with a bucket or spawn-egg wrapper taken off. */
    static List<String> creatureIds(ResourceLocation item) {
        String ns = item.getNamespace() + ":", path = item.getPath();
        List<String> out = new ArrayList<>(List.of(ns + path));
        for (String s : SUFFIXES) if (path.endsWith(s)) out.add(ns + path.substring(0, path.length() - s.length()));
        for (String p : PREFIXES) if (path.startsWith(p)) out.add(ns + path.substring(p.length()));
        return out;
    }
}
