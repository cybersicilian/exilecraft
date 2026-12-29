package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.HerbItem;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alchemy ingredients named for a species that had no item of its own (#3030; Ian, 2026-12-11: new items, not
 * renames). Each is an ingredient the alchemy roster ({@code tools/gen_alchemy.py}) names; where each is found is
 * data, in {@code loot_modifiers/alchemy_stock_*.json}: the four flowers come off the vanilla plant they grow as
 * (yarrow from oxeye daisies, meadowsweet from lilies of the valley, chime lily from alliums, copperleaf from small
 * dripleaf), steam toad oil from warm frogs, salmon roe from salmon, sculk bloom from sculk, crater beetle shells
 * from meteor sky stone, and cogvine sprigs from the Mossback Engine.
 */
public final class AlchemyStock {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    private static final EnumMap<Sickness, DeferredItem<HerbItem>> HERBS = new EnumMap<>(Sickness.class);
    public static final DeferredItem<HerbItem> YARROW = herb("yarrow", Sickness.INFECTION, Items.OXEYE_DAISY);
    public static final DeferredItem<HerbItem> MEADOWSWEET = herb("meadowsweet", Sickness.FOOD_POISONING, Items.LILY_OF_THE_VALLEY);
    public static final DeferredItem<HerbItem> CHIME_LILY = herb("chime_lily", Sickness.LUNG_SICKNESS, Items.ALLIUM);

    private static DeferredItem<HerbItem> herb(String id, Sickness sickness, Item flower) {
        DeferredItem<HerbItem> item = ITEMS.registerItem(id, p -> new HerbItem(p, sickness, flower), new Item.Properties());
        HERBS.put(sickness, item);
        return item;
    }

    public static HerbItem remedy(Sickness sickness) {
        var herb = HERBS.get(sickness);
        return herb == null ? null : herb.get();
    }

    public static final DeferredItem<Item> COPPERLEAF = ITEMS.registerSimpleItem("copperleaf");
    public static final DeferredItem<Item> COGVINE_SPRIG = ITEMS.registerSimpleItem("cogvine_sprig");
    public static final DeferredItem<Item> STEAM_TOAD_OIL = ITEMS.registerSimpleItem("steam_toad_oil",
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> CRATER_BEETLE_SHELL = ITEMS.registerSimpleItem("crater_beetle_shell");
    public static final DeferredItem<Item> SCULK_BLOOM = ITEMS.registerSimpleItem("sculk_bloom");
    public static final DeferredItem<Item> SALMON_ROE = ITEMS.registerSimpleItem("salmon_roe");

    /** Every one, in the order the creative tab lists them. */
    public static final List<DeferredItem<? extends Item>> ALL = List.of(YARROW, MEADOWSWEET, CHIME_LILY, COPPERLEAF,
            COGVINE_SPRIG, STEAM_TOAD_OIL, CRATER_BEETLE_SHELL, SCULK_BLOOM, SALMON_ROE);

    private AlchemyStock() {
    }

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
