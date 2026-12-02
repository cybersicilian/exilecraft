package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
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

    private RoleMaterials() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            for (DeferredItem<Item> item : List.of(HOOF, HIDE_GLUE, CONGEALED_BLOOD)) e.accept(item.get());
        });
    }
}
