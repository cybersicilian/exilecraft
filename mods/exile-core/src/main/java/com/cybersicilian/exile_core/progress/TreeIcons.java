package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Emblem items for the formed machines that have no item of their own, so their tree nodes have an icon to draw
 * (docs/progression/advancements.md: a node's icon is an item, and a formed machine's id is not one). Ian,
 * 2026-12-14, of the vanilla stand-ins these four nodes wore: "draw the art".
 * {@code tools/textures/tree_icons.py} draws each emblem and writes its item model; its {@code ICONS} lists the same
 * ids in the same order. The emblems are in no creative tab, no recipe and no loot, and are tagged
 * {@code c:hidden_from_recipe_viewers}: nothing offers them, they are only drawn.
 */
public final class TreeIcons {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** {@code construction/stoneworks}: the yard's saw in a dressed block. */
    public static final DeferredItem<Item> STONEWORKS_YARD = ITEMS.registerSimpleItem("stoneworks_yard_emblem");
    /** {@code husbandry/parlour}: a pail of milk on the milking stool. */
    public static final DeferredItem<Item> MILKING_PARLOUR = ITEMS.registerSimpleItem("milking_parlour_emblem");
    /** {@code husbandry/abattoir}: a hung carcass. */
    public static final DeferredItem<Item> ABATTOIR = ITEMS.registerSimpleItem("abattoir_emblem");
    /** {@code husbandry/cloning_vat}: a creature growing in the vat. */
    public static final DeferredItem<Item> CLONING_VAT = ITEMS.registerSimpleItem("cloning_vat_emblem");

    private TreeIcons() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
