package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.world.SaltLicks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Act 0 camp (food tab: Kitchens by act, "Campfire, drying rack, quern, salt pan"; Design tab, By hand: Fire).
 * What Core adds and what it reuses, so nothing is done two ways:
 * <ul>
 *   <li>Campfire: vanilla's, roasting meat and fish into the campfire tier (vanilla rows in the food table). Placed
 *       cold; lit with the {@link BowDrillItem}; burns down on a fuel store ({@link CampfireFuel}: the light gives about
 *       two minutes, anything that burns adds more, at zero it goes out); rain on an open fire puts it out (mixins).</li>
 *   <li>Drying rack: Twilight Forest's, one per wood, with its jerky and dried fish; Core adds weather
 *       ({@code DryingRackWeatherMixin}) and drying recipes for herbs and hides.</li>
 *   <li>Hides: animals drop a {@link #RAW_HIDE} where they dropped leather (Exile Tinkers' Mantle loot swap). Packed
 *       with two bark strips on the stump it is a {@link #BARKED_HIDE}, which the rack dries into leather; a raw hide
 *       dried as it is gives rawhide strips. Four rabbit hides make one raw hide.</li>
 *   <li>Salt pan: Core's ({@link SaltPanBlock}), making the pack's one salt.</li>
 *   <li>Campfire dishes Core adds: ash flatbread (dough on a campfire) and herb tea (dried herbs and water).</li>
 * </ul>
 * {@link #init} is the one line ExileFood calls.
 */
public final class CampfireRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredBlock<SaltPanBlock> SALT_PAN = BLOCKS.registerBlock("salt_pan", SaltPanBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0f).sound(SoundType.DECORATED_POT).noOcclusion());
    public static final DeferredItem<BlockItem> SALT_PAN_ITEM = ITEMS.registerSimpleBlockItem(SALT_PAN);

    public static final DeferredItem<BowDrillItem> BOW_DRILL = ITEMS.register("bow_drill",
            () -> new BowDrillItem(new Item.Properties().durability(32)));

    public static final DeferredItem<Item> ASH_FLATBREAD = ITEMS.registerSimpleItem("ash_flatbread",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).build()));
    public static final DeferredItem<Item> DRIED_HERBS = ITEMS.registerSimpleItem("dried_herbs", new Item.Properties());
    public static final DeferredItem<Item> SINEW = ITEMS.registerSimpleItem("sinew", new Item.Properties());
    public static final DeferredItem<Item> RAW_HIDE = ITEMS.registerSimpleItem("raw_hide", new Item.Properties());
    public static final DeferredItem<Item> DRY_LEATHER = ITEMS.registerSimpleItem("dry_leather", new Item.Properties());
    public static final DeferredItem<Item> BARKED_HIDE = ITEMS.registerSimpleItem("barked_hide", new Item.Properties());
    public static final DeferredItem<HerbTeaItem> HERB_TEA = ITEMS.register("herb_tea",
            () -> new HerbTeaItem(new Item.Properties().stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build())));

    private CampfireRegistry() {}

    private static void dropSinew(LivingDropsEvent event) {
        var animal = event.getEntity();
        if (!animal.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (animal.isBaby() || !animal.getType().is(SaltLicks.GRAZERS) || !animal.getRandom().nextBoolean()) return;
        event.getDrops().add(new ItemEntity(animal.level(), animal.getX(), animal.getY(), animal.getZ(),
                new ItemStack(SINEW.get())));
    }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(CampfireRegistry::dropSinew);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        // Fuel is energy (FireRules): the fuel table serves the campfire and the pit kiln alike.
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(FuelTable.LISTENER));
        NeoForge.EVENT_BUS.addListener(FuelTable::furnaceBurnTime);
        NeoForge.EVENT_BUS.register(new CampfireFuelEvents());
        NeoForge.EVENT_BUS.addListener(DryingRackTakes::onUse);
        // a cold campfire tells the bow drill and, sneaking, the looker's odds and a draw's calories (#2677)
        com.cybersicilian.exile_core.cue.Tells.source(net.minecraft.tags.BlockTags.CAMPFIRES, BowDrillItem::tell);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.WORKSHOPS) {
                e.accept(SALT_PAN_ITEM.get());
                e.accept(BOW_DRILL.get());
            }
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                e.accept(ASH_FLATBREAD.get());
                e.accept(HERB_TEA.get());
            }
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(DRIED_HERBS.get());
                e.accept(RAW_HIDE.get());
                e.accept(SINEW.get());
                e.accept(BARKED_HIDE.get());
                e.accept(DRY_LEATHER.get());
            }
        });
    }
}
