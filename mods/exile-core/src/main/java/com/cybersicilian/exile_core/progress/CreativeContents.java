package com.cybersicilian.exile_core.progress;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

/** Curate the built collections. Empty categories disappear from both vanilla pages and the tab list. */
public final class CreativeContents {
    private static final TagKey<Item> CREATIVE_ONLY =
            TagKey.create(Registries.ITEM, ResourceLocation.parse("exile_core:creative_only"));

    private CreativeContents() {}

    public static void rebuild() {
        rebuild(stack -> CutItems.cut(stack) && !stack.is(CREATIVE_ONLY));
    }

    static void rebuild(Predicate<ItemStack> retired) {
        var registry = BuiltInRegistries.CREATIVE_MODE_TAB;
        var tools = registry.getOrThrow(CreativeModeTabs.TOOLS_AND_UTILITIES);
        var combat = registry.getOrThrow(CreativeModeTabs.COMBAT);
        Map<String, CreativeModeTab> owners = new HashMap<>();
        var multiple = new HashSet<String>();
        for (var tab : registry) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY && tab.getType() != CreativeModeTab.Type.SEARCH)
                continue;
            tab.getDisplayItems().removeIf(retired);
            tab.getSearchTabDisplayItems().removeIf(retired);
            if (tab.getType() == CreativeModeTab.Type.CATEGORY && tab != tools && tab != combat && tab.shouldDisplay()) {
                String namespace = registry.getKey(tab).getNamespace();
                if (owners.putIfAbsent(namespace, tab) != null) multiple.add(namespace);
            }
        }

        multiple.forEach(owners::remove);

        // Preserve parent-only and search-only variants independently. Global Search already includes
        // the surviving stacks and does not count as a category home.
        move(tools.getDisplayItems(), combat.getDisplayItems(), owners, false);
        move(tools.getSearchTabDisplayItems(), combat.getSearchTabDisplayItems(), owners, true);
    }

    private static void move(Collection<ItemStack> tools, Collection<ItemStack> combat,
                             Map<String, CreativeModeTab> owners, boolean search) {
        var pending = ItemStackLinkedSet.createTypeAndComponentsSet();
        pending.addAll(tools);
        pending.addAll(combat);
        tools.clear();
        combat.clear();
        for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
            if (pending.isEmpty()) return;
            if (tab.getType() == CreativeModeTab.Type.CATEGORY && tab.shouldDisplay())
                pending.removeIf(entries(tab, search)::contains);
        }
        for (var stack : pending) entries(destination(stack, owners), search).add(stack);
    }

    private static Collection<ItemStack> entries(CreativeModeTab tab, boolean search) {
        return search ? tab.getSearchTabDisplayItems() : tab.getDisplayItems();
    }

    private static CreativeModeTab destination(ItemStack stack, Map<String, CreativeModeTab> owners) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("minecraft") && owners.containsKey(id.getNamespace()))
            return owners.get(id.getNamespace());
        var registry = BuiltInRegistries.CREATIVE_MODE_TAB;
        return registry.getOptional(category(id.getPath()))
                .orElseGet(() -> registry.getOrThrow(CreativeModeTabs.FUNCTIONAL_BLOCKS));
    }

    static ResourceKey<CreativeModeTab> category(String path) {
        return switch (path) {
            case "rail", "powered_rail", "detector_rail", "activator_rail", "minecart", "chest_minecart",
                    "tnt_minecart", "tnt", "fire_charge", "firework_rocket" -> CreativeModeTabs.REDSTONE_BLOCKS;
            case "egg", "snowball", "bone_meal", "ender_pearl", "ender_eye", "wind_charge",
                    "end_crystal" -> CreativeModeTabs.INGREDIENTS;
            case "milk_bucket", "potion", "splash_potion", "lingering_potion" -> CreativeModeTabs.FOOD_AND_DRINKS;
            case "cod_bucket", "salmon_bucket", "pufferfish_bucket", "tropical_fish_bucket",
                    "axolotl_bucket", "tadpole_bucket" -> CreativeModeTabs.NATURAL_BLOCKS;
            case "compass", "recovery_compass", "clock", "spyglass", "map", "brush", "writable_book",
                    "saddle", "lead", "name_tag", "carrot_on_a_stick", "warped_fungus_on_a_stick",
                    "totem_of_undying", "wolf_armor" -> CreativeSections.TRAVEL;
            case "goat_horn", "kazoo" -> CreativeSections.MUSIC;
            case "breeders_loupe" -> CreativeSections.FARMING;
            case "spotters_glass", "chronicle", "forged_paper" -> CreativeSections.TRAVEL;
            case "heirloom" -> CreativeSections.APPAREL;
            case "blueprint_workbench", "carving_chisel" -> CreativeSections.WORKSHOPS;
            case "road_tamper", "asphalt_paver", "coin_cannon" -> CreativeSections.MACHINERY;
            default -> {
                if (path.endsWith("_boat") || path.endsWith("_raft") || path.endsWith("_horse_armor"))
                    yield CreativeSections.TRAVEL;
                if (path.startsWith("music_disc_")) yield CreativeSections.MUSIC;
                yield CreativeModeTabs.FUNCTIONAL_BLOCKS;
            }
        };
    }
}
