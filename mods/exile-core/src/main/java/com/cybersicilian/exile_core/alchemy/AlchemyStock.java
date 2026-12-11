package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alchemy ingredients named for a species that had no item of its own (#3030; Ian, 2026-12-11: new items, not
 * renames). Each is a plain ingredient the alchemy roster ({@code tools/gen_alchemy.py}) names; where each is found is
 * data, in {@code loot_modifiers/alchemy_stock_*.json}: the four flowers come off the vanilla plant they grow as
 * (yarrow from oxeye daisies, meadowsweet from lilies of the valley, chime lily from alliums, copperleaf from small
 * dripleaf), steam toad oil from warm frogs, salmon roe from salmon, sculk bloom from sculk, crater beetle shells
 * from meteor sky stone, and cogvine sprigs from the Mossback Engine.
 */
public final class AlchemyStock {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredItem<Item> YARROW = ITEMS.registerSimpleItem("yarrow");
    public static final DeferredItem<Item> MEADOWSWEET = ITEMS.registerSimpleItem("meadowsweet");
    public static final DeferredItem<Item> CHIME_LILY = ITEMS.registerSimpleItem("chime_lily");
    public static final DeferredItem<Item> COPPERLEAF = ITEMS.registerSimpleItem("copperleaf");
    public static final DeferredItem<Item> COGVINE_SPRIG = ITEMS.registerSimpleItem("cogvine_sprig");
    public static final DeferredItem<Item> STEAM_TOAD_OIL = ITEMS.registerSimpleItem("steam_toad_oil",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> CRATER_BEETLE_SHELL = ITEMS.registerSimpleItem("crater_beetle_shell");
    public static final DeferredItem<Item> SCULK_BLOOM = ITEMS.registerSimpleItem("sculk_bloom");
    public static final DeferredItem<Item> SALMON_ROE = ITEMS.registerSimpleItem("salmon_roe");

    /** Every one, in the order the creative tab lists them. */
    public static final List<DeferredItem<Item>> ALL = List.of(YARROW, MEADOWSWEET, CHIME_LILY, COPPERLEAF,
            COGVINE_SPRIG, STEAM_TOAD_OIL, CRATER_BEETLE_SHELL, SCULK_BLOOM, SALMON_ROE);

    private AlchemyStock() {
    }

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
