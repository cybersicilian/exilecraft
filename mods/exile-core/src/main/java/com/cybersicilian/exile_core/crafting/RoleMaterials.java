package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Materials Core adds so an ingredient role has more than one road ({@link IngredientRoles};
 * docs/progression/design-calls-ingredient-roles.md). Each is plain data: its sources are loot and recipes, its uses
 * the role tags it belongs to.
 */
public final class RoleMaterials {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** Dropped by horses, donkeys, mules, cattle and goats (#exile_core:drops_hooves): the glue stock. */
    public static final DeferredItem<Item> HOOF = ITEMS.registerSimpleItem("hoof");
    /** Hooves boiled down in the cooking pot: a binder and, as gelatin is, a gelling agent. */
    public static final DeferredItem<Item> HIDE_GLUE = ITEMS.registerSimpleItem("hide_glue");
    /** Life essence set on salt at the Ara Vitae: the blood mage's binder. */
    public static final DeferredItem<Item> CONGEALED_BLOOD = ITEMS.registerSimpleItem("congealed_blood");
    /** The blight on ripe wheat: the overworld's brewing fungus, standing in for nether wart. */
    public static final DeferredItem<Item> ERGOT = ITEMS.registerSimpleItem("ergot");
    /** Raw hide limed and scraped: a writing surface beside paper. */
    public static final DeferredItem<Item> PARCHMENT = ITEMS.registerSimpleItem("parchment");
    /** Kelp boiled and set: the coast's gelling agent. */
    public static final DeferredItem<Item> AGAR = ITEMS.registerSimpleItem("agar");

    // The brushable_coats entity data map chooses which fibre an animal sheds.
    public static final DeferredItem<Item> BOAR_BRISTLES = ITEMS.registerSimpleItem("boar_bristles");
    public static final DeferredItem<Item> CAPYBARA_FUR = ITEMS.registerSimpleItem("capybara_fur");
    public static final DeferredItem<Item> GAZELLE_FUR = ITEMS.registerSimpleItem("gazelle_fur");
    public static final DeferredItem<Item> ZEBRA_TAIL_HAIR = ITEMS.registerSimpleItem("zebra_tail_hair");

    private static final TagKey<Item> WRITING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "writing_surfaces"));

    private RoleMaterials() {}

    /** Match the recipe role for notes, gestures and readings. Core alone also supplies both plain sheets. */
    public static boolean writingSurface(ItemStack stack) {
        return !stack.isEmpty() && stack.is(WRITING);
    }

    /** A slip, named map, receipt or other annotated sheet must never be spent as stationery. */
    public static boolean blankSheet(ItemStack stack) {
        return writingSurface(stack) && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            for (DeferredItem<Item> item : List.of(HOOF, HIDE_GLUE, CONGEALED_BLOOD, ERGOT, PARCHMENT, AGAR,
                    BOAR_BRISTLES, CAPYBARA_FUR, GAZELLE_FUR, ZEBRA_TAIL_HAIR)) e.accept(item.get());
        });
    }
}
