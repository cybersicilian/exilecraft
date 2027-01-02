package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.storage.client.StorageClient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Act 0 storage (design bible: Storage, Inventory; #16): stockpile stakes, baskets and one wooden crate per wood,
 * the ammo stores, the gear racks and the brew shelf, set-down brews, the items-only rule for chests and barrels, locked inventory rows, and the live {@code StockpileAccess}.
 * ExileCore calls {@link #init} once.
 */
public final class StorageRegistry {
    private StorageRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /**
     * Every vanilla wood with planks, in vanilla's order, then the pack's own. A crate exists for each (logical
     * completion); a crate block is registered even when its wood's mod is absent, its recipe carries a mod_loaded
     * condition (as the stumps' do). The pack's third-party woods follow in {@link PackWoodCrates} (generated, #1025).
     */
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "mangrove", "cherry", "bamboo", "crimson", "warped", "redwood",
            "pear", "peach", "hawthorn", "lychee", "mango", "mangosteen", "durian", "bayberry", "fig",  // Exile Wilderness's fruit woods (#1458): tools/wood/gen_woods.py WOODS
            "olive", "pawpaw", "guava", "starfruit",  // and HarvestCraft 2's (#2521)
            "windspar");  // the Welkin's tree (#3393, #3426)
    private static final List<String> NETHER_WOODS = List.of("crimson", "warped");

    // --- stockpiles ---
    public static final DeferredBlock<StockpileStakeBlock> STAKE = BLOCKS.registerBlock("stockpile_stake",
            StockpileStakeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f)
                    .sound(SoundType.WOOD).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY).ignitedByLava());
    public static final DeferredItem<BlockItem> STAKE_ITEM = ITEMS.registerSimpleBlockItem(STAKE);
    public static final Supplier<BlockEntityType<StockpileStakeBlockEntity>> STAKE_BE = BLOCK_ENTITIES.register("stockpile_stake",
            () -> BlockEntityType.Builder.of(StockpileStakeBlockEntity::new, STAKE.get()).build(null));

    // --- the parts pouch: vanilla's bundle, filled by count with up to 512 small items (Ian, 2026-12-06) ---
    public static final DeferredItem<com.cybersicilian.exile_core.storage.pouch.PartsPouchItem> PARTS_POUCH =
            ITEMS.registerItem("parts_pouch", com.cybersicilian.exile_core.storage.pouch.PartsPouchItem::new);

    // --- item storage ---
    public static final DeferredBlock<StorageBoxBlock> BASKET = BLOCKS.registerBlock("basket",
            p -> new GradedBoxBlock(1, 3, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.8f)
                    .sound(SoundType.GRASS).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> BASKET_ITEM = ITEMS.registerSimpleBlockItem(BASKET);
    /** The hide sack: a basket's nine slots, picked up with its contents inside. */
    public static final DeferredBlock<StorageBoxBlock> HIDE_SACK = BLOCKS.registerBlock("hide_sack",
            p -> new GradedBoxBlock(1, 4, true, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.5f)
                    .sound(SoundType.WOOL).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> HIDE_SACK_ITEM = ITEMS.registerSimpleBlockItem(HIDE_SACK);

    // --- ammo stores (docs/ammo-and-turrets.md): one row of nine, all open, each holding one tag ---
    /** Arrows and rockets ({@code #curios:ammo}) standing in three quivers; an empty hand refills the worn arrow slots. Act 0. */
    public static final DeferredBlock<AmmoStoreBlock> ARROW_RACK = BLOCKS.registerBlock("arrow_rack",
            p -> new AmmoStoreBlock(AmmoStoreBlock.Kind.ARROWS, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).ignitedByLava().noOcclusion());
    public static final DeferredItem<BlockItem> ARROW_RACK_ITEM = ITEMS.registerSimpleBlockItem(ARROW_RACK);
    /** Bullets, rounds, nails and gun rockets ({@code #curios:bullets}) in nine cells; an empty hand refills the worn bullet slots. Act 1. */
    public static final DeferredBlock<AmmoStoreBlock> AMMO_CRATE = BLOCKS.registerBlock("ammo_crate",
            p -> new AmmoStoreBlock(AmmoStoreBlock.Kind.ROUNDS, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN).strength(2.0f).sound(SoundType.WOOD).ignitedByLava().noOcclusion());
    public static final DeferredItem<BlockItem> AMMO_CRATE_ITEM = ITEMS.registerSimpleBlockItem(AMMO_CRATE);
    /** Create Big Cannons' shells, charges and cartridges on three shelves; a cannon's fire control loads from it. Act 3. */
    public static final DeferredBlock<AmmoStoreBlock> MUNITIONS_RACK = BLOCKS.registerBlock("munitions_rack",
            p -> new AmmoStoreBlock(AmmoStoreBlock.Kind.SHELLS, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> MUNITIONS_RACK_ITEM = ITEMS.registerSimpleBlockItem(MUNITIONS_RACK);

    // --- the armory (#389): gear shown where it hangs ---
    /** Four weapons or tools, side by side. Act 0: planks and sticks at the stump. */
    public static final DeferredBlock<GearRackBlock> WEAPON_RACK = BLOCKS.registerBlock("weapon_rack",
            p -> new GearRackBlock(GearRackBlock.Kind.WEAPONS, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(1.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> WEAPON_RACK_ITEM = ITEMS.registerSimpleBlockItem(WEAPON_RACK);
    /** One set of armour, head to feet. Act 0, with cordage to hang it. */
    public static final DeferredBlock<GearRackBlock> ARMOUR_RACK = BLOCKS.registerBlock("armour_rack",
            p -> new GearRackBlock(GearRackBlock.Kind.ARMOUR, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(1.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> ARMOUR_RACK_ITEM = ITEMS.registerSimpleBlockItem(ARMOUR_RACK);
    /** 64 brews on two boards of two places, 16 of one brew to a place. Act 0, planks and sticks at the stump. */
    public static final DeferredBlock<GearRackBlock> BREW_SHELF = BLOCKS.registerBlock("brew_shelf",
            p -> new GearRackBlock(GearRackBlock.Kind.BREWS, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(1.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> BREW_SHELF_ITEM = ITEMS.registerSimpleBlockItem(BREW_SHELF);
    /** Up to four bottles stood on a surface ({@link SetDown}); no item of its own, the bottles are its drops. */
    public static final DeferredBlock<GearRackBlock> SET_DOWN_BREWS = BLOCKS.registerBlock("set_down_brews",
            p -> new GearRackBlock(GearRackBlock.Kind.SET_DOWN, p), BlockBehaviour.Properties.of().mapColor(MapColor.NONE)
                    .instabreak().sound(SoundType.GLASS).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));

    /** The bound chest (#1907): iron-banded, one row of nine, passed by raiding thieves. Act 4, with the Gleaning. */
    public static final DeferredBlock<BoundChestBlock> BOUND_CHEST = BLOCKS.registerBlock("bound_chest", BoundChestBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(3.5f, 6.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> BOUND_CHEST_ITEM = ITEMS.registerSimpleBlockItem(BOUND_CHEST);

    /** The listening shelf (#1589): asked for an item, the stores within 32 blocks holding it answer. Act 6, the Warden. */
    public static final DeferredBlock<com.cybersicilian.exile_core.storage.nearby.ListeningShelfBlock> LISTENING_SHELF =
            BLOCKS.registerBlock("listening_shelf", com.cybersicilian.exile_core.storage.nearby.ListeningShelfBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.5f).sound(SoundType.SCULK_SENSOR));
    public static final DeferredItem<BlockItem> LISTENING_SHELF_ITEM = ITEMS.registerSimpleBlockItem(LISTENING_SHELF);

    /** {@code #exile_core:racks/<kind>}: what a gear rack holds. */
    public static TagKey<Item> rackTag(String kind) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "racks/" + kind));
    }

    /** {@code #exile_core:ammo/<kind>}: what an ammo store holds. */
    public static TagKey<Item> ammoTag(String kind) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ammo/" + kind));
    }

    /** {@code <wood>_crate}, by wood: {@link #WOODS}, then {@link PackWoodCrates#IDS}. */
    public static final Map<String, DeferredBlock<StorageBoxBlock>> CRATES;
    public static final Map<String, DeferredItem<BlockItem>> CRATE_ITEMS;
    /** {@code <wood>_chest} (#3437): the pack's chest, in place of minecraft:chest, one per crate wood. */
    public static final Map<String, DeferredBlock<PackChestBlock>> CHESTS;
    public static final Map<String, DeferredItem<BlockItem>> CHEST_ITEMS;
    /** {@code <wood>_barrel} (#3437): the pack's barrel, bulk of one kind, in place of minecraft:barrel. */
    public static final Map<String, DeferredBlock<PackBarrelBlock>> BARRELS;
    public static final Map<String, DeferredItem<BlockItem>> BARREL_ITEMS;

    static {
        Map<String, DeferredBlock<StorageBoxBlock>> crates = new LinkedHashMap<>();
        Map<String, DeferredItem<BlockItem>> items = new LinkedHashMap<>();
        for (String wood : Stream.concat(WOODS.stream(), PackWoodCrates.IDS.stream()).toList()) {
            // noOcclusion: the crate's boards sit a pixel inside its frame (pack_crate), so it must not black out their light
            BlockBehaviour.Properties props = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD)
                    .noOcclusion();
            if (!NETHER_WOODS.contains(wood)) props = props.ignitedByLava();
            DeferredBlock<StorageBoxBlock> crate = BLOCKS.registerBlock(wood + "_crate", p -> new GradedBoxBlock(1, 6, p), props);   // its fittings show its grade (#3436)
            crates.put(wood, crate);
            items.put(wood, ITEMS.registerSimpleBlockItem(crate));
        }
        CRATES = Collections.unmodifiableMap(crates);
        CRATE_ITEMS = Collections.unmodifiableMap(items);
        Map<String, DeferredBlock<PackChestBlock>> chests = new LinkedHashMap<>();
        Map<String, DeferredItem<BlockItem>> chestItems = new LinkedHashMap<>();
        Map<String, DeferredBlock<PackBarrelBlock>> barrels = new LinkedHashMap<>();
        Map<String, DeferredItem<BlockItem>> barrelItems = new LinkedHashMap<>();
        for (String wood : crates.keySet()) {
            BlockBehaviour.Properties props = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f)
                    .sound(SoundType.WOOD).noOcclusion();
            if (!NETHER_WOODS.contains(wood)) props = props.ignitedByLava();
            DeferredBlock<PackChestBlock> chest = BLOCKS.registerBlock(wood + "_chest", PackChestBlock::new, props);
            chests.put(wood, chest);
            chestItems.put(wood, ITEMS.registerSimpleBlockItem(chest));
            DeferredBlock<PackBarrelBlock> barrel = BLOCKS.registerBlock(wood + "_barrel", PackBarrelBlock::new, props);
            barrels.put(wood, barrel);
            barrelItems.put(wood, ITEMS.registerSimpleBlockItem(barrel));
        }
        CHESTS = Collections.unmodifiableMap(chests);
        CHEST_ITEMS = Collections.unmodifiableMap(chestItems);
        BARRELS = Collections.unmodifiableMap(barrels);
        BARREL_ITEMS = Collections.unmodifiableMap(barrelItems);
    }

    public static final Supplier<BlockEntityType<StorageBoxBlockEntity>> STORAGE_BOX_BE = BLOCK_ENTITIES.register("storage_box",
            () -> {
                List<Block> valid = new ArrayList<>();
                valid.add(BASKET.get());
                com.cybersicilian.exile_core.homecraft.Homecraft.addStores(valid);
                valid.add(HIDE_SACK.get());
                CRATES.values().forEach(c -> valid.add(c.get()));
                CHESTS.values().forEach(c -> valid.add(c.get()));
                BARRELS.values().forEach(c -> valid.add(c.get()));
                valid.add(ARROW_RACK.get());
                valid.add(AMMO_CRATE.get());
                valid.add(MUNITIONS_RACK.get());
                valid.add(WEAPON_RACK.get());
                valid.add(ARMOUR_RACK.get());
                valid.add(BREW_SHELF.get());
                valid.add(SET_DOWN_BREWS.get());
                valid.add(BOUND_CHEST.get());
                return BlockEntityType.Builder.of(StorageBoxBlockEntity::new, valid.toArray(Block[]::new)).build(null);
            });

    public static void init(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Bookcases::use);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        StorageGrade.COMPONENTS.register(modBus);   // graded storage (#3436)
        container.registerConfig(ModConfig.Type.COMMON, StorageConfig.SPEC, "exile_core-storage.toml");

        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(InventoryRowsSync.TYPE, InventoryRowsSync.CODEC, (msg, ctx) -> ctx.enqueueWork(msg::apply))
                .playToClient(BoxTray.View.TYPE, BoxTray.View.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.storage.client.TrayBoard.accept(msg)))
                .playToServer(BoxTray.Take.TYPE, BoxTray.Take.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) BoxTray.take(sp, msg);
                        })));
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STORAGE_BOX_BE.get(), (be, side) -> new InvWrapper(be)));
        modBus.addListener(StorageRegistry::creativeTabs);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(BookcaseGameTest.class);
            if (StorageConfig.STORAGE_11) e.register(BarrelMeasureGameTest.class);
            e.register(GearRackGameTest.class);
            e.register(com.cybersicilian.exile_core.storage.pouch.PouchGameTest.class);
        });

        NeoForge.EVENT_BUS.register(new StorageEvents());
        NeoForge.EVENT_BUS.addListener(SetDown::onRightClickBlock);
        if (StorageConfig.STORAGE_11) NeoForge.EVENT_BUS.addListener(BarrelMeasure::use);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(StockpileSizeTable.INSTANCE));
        ExileServices.install(null, StockpileService.INSTANCE);

        if (FMLEnvironment.dist == Dist.CLIENT) StorageClient.init(modBus);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(BASKET_ITEM);
            e.accept(HIDE_SACK_ITEM);
            for (DeferredItem<BlockItem> crate : CRATE_ITEMS.values()) e.accept(crate);
            for (DeferredItem<BlockItem> chest : CHEST_ITEMS.values()) e.accept(chest);
            for (DeferredItem<BlockItem> barrel : BARREL_ITEMS.values()) e.accept(barrel);
            e.accept(ARROW_RACK_ITEM);
            e.accept(AMMO_CRATE_ITEM);
            e.accept(MUNITIONS_RACK_ITEM);
            e.accept(WEAPON_RACK_ITEM);
            e.accept(ARMOUR_RACK_ITEM);
            e.accept(BREW_SHELF_ITEM);
            e.accept(BOUND_CHEST_ITEM);
            e.accept(LISTENING_SHELF_ITEM);
        }
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PARTS_POUCH);
    }
}
