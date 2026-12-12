package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The bridge's data, under {@code data/<ns>/exile_tinkers/bridge/}:
 * <ul>
 *   <li>{@code rarities.json}: Apotheosis rarity id to the Tinkers modifier that stands for it on a tool.</li>
 *   <li>{@code categories.json}: Tinkers item id to the Apotheosis loot category it counts as (sword to melee
 *       weapon, longbow to bow, javelin to trident, and so on), read by {@code mixin/LootCategoryMixin}.</li>
 * </ul>
 * Rows from every namespace merge, later packs winning. The listener is registered first (highest priority) so
 * the tables are loaded before Apotheosis validates its affix loot entries against the categories.
 * The enchantment map lives in Tinkers' own format, {@code data/tconstruct/tinkering/enchantments_to_modifiers.json}.
 */
public final class BridgeTables extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String FOLDER = "exile_tinkers/bridge";
    private static final String RARITIES = "rarities";
    private static final String CATEGORIES = "categories";

    private static volatile Map<ResourceLocation, ModifierId> rarities = Map.of();
    private static volatile Map<ResourceLocation, ResourceLocation> categories = Map.of();

    private BridgeTables() {
        super(GSON, FOLDER);
    }

    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new BridgeTables());
    }

    /** Registers {@link #addReloadListener} ahead of other mods' listeners. */
    public static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, BridgeTables::addReloadListener);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, ModifierId> rarityRows = new LinkedHashMap<>();
        Map<ResourceLocation, ResourceLocation> categoryRows = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            String table = file.getKey().getPath();
            for (Map.Entry<String, JsonElement> row : file.getValue().getAsJsonObject().entrySet()) {
                ResourceLocation key = ResourceLocation.parse(row.getKey());
                ResourceLocation value = ResourceLocation.parse(row.getValue().getAsString());
                if (RARITIES.equals(table)) {
                    rarityRows.put(key, new ModifierId(value));
                } else if (CATEGORIES.equals(table)) {
                    categoryRows.put(key, value);
                }
            }
        }
        rarities = Map.copyOf(rarityRows);
        categories = Map.copyOf(categoryRows);
        ExileTinkers.LOGGER.info("Bridge tables: {} rarity rows, {} category rows", rarities.size(), categories.size());
    }

    /** The Apotheosis loot category a Tinkers item, firearm, prefab, or artefact counts as, or null when unmapped. */
    @Nullable
    public static LootCategory category(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        ResourceLocation mapped = categories.get(id);
        if (mapped != null) {
            return Apoth.BuiltInRegs.LOOT_CATEGORY.get(mapped);
        }
        if (Gunsmith.adapter(stack).isPresent()) {
            return Apoth.BuiltInRegs.LOOT_CATEGORY.get(ResourceLocation.fromNamespaceAndPath("apotheosis", "bow"));
        }
        if (!(stack.getItem() instanceof IModifiable)) {
            return null;
        }
        return Apoth.BuiltInRegs.LOOT_CATEGORY.get(ResourceLocation.fromNamespaceAndPath("apotheosis", fallbackCategory(id.getPath(), stack)));
    }

    private static String fallbackCategory(String path, ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) {
            return switch (armor.getType()) {
                case HELMET -> "helmet";
                case CHESTPLATE, BODY -> "chestplate";
                case LEGGINGS -> "leggings";
                case BOOTS -> "boots";
            };
        }
        if (path.contains("shield") || path.contains("bulwark")) return "shield";
        if (path.contains("spear") || path.contains("javelin") || path.contains("trident") || path.contains("harpoon")) return "trident";
        if (path.contains("bow") || path.contains("crossbow") || path.contains("repeater") || path.contains("sling")) return "bow";
        if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)
                || path.contains("pick") || path.contains("mattock") || path.contains("excavator") || path.contains("sledge")
                || path.equals("saw") || path.equals("file") || path.equals("chisel") || path.equals("wire_cutters")
                || path.equals("screwdriver") || path.equals("soft_mallet") || path.equals("fishing_rod")
                || path.equals("flint_and_brick")) {
            return "breaker";
        }
        return "melee_weapon";
    }

    /** The modifier for an Apotheosis rarity, or null when the rarity has no row. */
    @Nullable
    public static ModifierId rarityModifier(ResourceLocation rarity) {
        return rarities.get(rarity);
    }

    /** Every modifier a rarity row names; the bridge clears these before writing the current one. */
    public static Collection<ModifierId> rarityModifiers() {
        return rarities.values();
    }
}
