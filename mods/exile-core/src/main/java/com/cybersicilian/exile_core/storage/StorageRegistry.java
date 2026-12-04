package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.storage.client.StorageClient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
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
 * the items-only rule for chests and barrels, locked inventory rows, and the live {@code StockpileAccess}.
 * ExileCore calls {@link #init} once.
 */
public final class StorageRegistry {
    private StorageRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** Every vanilla wood with planks, in vanilla's order. A crate exists for each (logical completion). */
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "mangrove", "cherry", "bamboo", "crimson", "warped");
    private static final List<String> NETHER_WOODS = List.of("crimson", "warped");

    // --- stockpiles ---
    public static final DeferredBlock<StockpileStakeBlock> STAKE = BLOCKS.registerBlock("stockpile_stake",
            StockpileStakeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f)
                    .sound(SoundType.WOOD).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY).ignitedByLava());
    public static final DeferredItem<BlockItem> STAKE_ITEM = ITEMS.registerSimpleBlockItem(STAKE);
    public static final Supplier<BlockEntityType<StockpileStakeBlockEntity>> STAKE_BE = BLOCK_ENTITIES.register("stockpile_stake",
            () -> BlockEntityType.Builder.of(StockpileStakeBlockEntity::new, STAKE.get()).build(null));

    // --- item storage ---
    public static final DeferredBlock<StorageBoxBlock> BASKET = BLOCKS.registerBlock("basket",
            p -> new StorageBoxBlock(1, 3, false, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.8f)
                    .sound(SoundType.GRASS).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> BASKET_ITEM = ITEMS.registerSimpleBlockItem(BASKET);
    /** The hide sack: a basket's nine slots, picked up with its contents inside. */
    public static final DeferredBlock<StorageBoxBlock> HIDE_SACK = BLOCKS.registerBlock("hide_sack",
            p -> new StorageBoxBlock(1, 4, true, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.5f)
                    .sound(SoundType.WOOL).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> HIDE_SACK_ITEM = ITEMS.registerSimpleBlockItem(HIDE_SACK);

    // --- ammo stores (docs/ammo-and-turrets.md): one row of nine, all open, each holding one tag ---
    /** Arrows and rockets ({@code #curios:ammo}); opening it refills the worn arrow slots. Act 0. */
    public static final DeferredBlock<StorageBoxBlock> ARROW_RACK = BLOCKS.registerBlock("arrow_rack",
            p -> new StorageBoxBlock(1, 9, false, ammoTag("arrows"), Ammo.Kind.ARROWS, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> ARROW_RACK_ITEM = ITEMS.registerSimpleBlockItem(ARROW_RACK);
    /** Bullets, rounds, nails and gun rockets ({@code #curios:bullets}); opening it refills the worn bullet slots. Act 1. */
    public static final DeferredBlock<StorageBoxBlock> AMMO_CRATE = BLOCKS.registerBlock("ammo_crate",
            p -> new StorageBoxBlock(1, 9, false, ammoTag("bullets"), Ammo.Kind.BULLETS, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN).strength(2.0f).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> AMMO_CRATE_ITEM = ITEMS.registerSimpleBlockItem(AMMO_CRATE);
    /** Create Big Cannons' shells, charges and cartridges; a cannon's fire control loads from it. Act 3. */
    public static final DeferredBlock<StorageBoxBlock> MUNITIONS_RACK = BLOCKS.registerBlock("munitions_rack",
            p -> new StorageBoxBlock(1, 9, false, ammoTag("munitions"), null, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> MUNITIONS_RACK_ITEM = ITEMS.registerSimpleBlockItem(MUNITIONS_RACK);

    /** {@code #exile_core:ammo/<kind>}: what an ammo store holds. */
    public static TagKey<Item> ammoTag(String kind) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ammo/" + kind));
    }

    /** {@code <wood>_crate}, by wood. */
    public static final Map<String, DeferredBlock<StorageBoxBlock>> CRATES;
    public static final Map<String, DeferredItem<BlockItem>> CRATE_ITEMS;

    static {
        Map<String, DeferredBlock<StorageBoxBlock>> crates = new LinkedHashMap<>();
        Map<String, DeferredItem<BlockItem>> items = new LinkedHashMap<>();
        for (String wood : WOODS) {
            BlockBehaviour.Properties props = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD);
            if (!NETHER_WOODS.contains(wood)) props = props.ignitedByLava();
            DeferredBlock<StorageBoxBlock> crate = BLOCKS.registerBlock(wood + "_crate", p -> new StorageBoxBlock(1, 6, false, p), props);
            crates.put(wood, crate);
            items.put(wood, ITEMS.registerSimpleBlockItem(crate));
        }
        CRATES = Collections.unmodifiableMap(crates);
        CRATE_ITEMS = Collections.unmodifiableMap(items);
    }

    public static final Supplier<BlockEntityType<StorageBoxBlockEntity>> STORAGE_BOX_BE = BLOCK_ENTITIES.register("storage_box",
            () -> {
                List<Block> valid = new ArrayList<>();
                valid.add(BASKET.get());
                valid.add(HIDE_SACK.get());
                CRATES.values().forEach(c -> valid.add(c.get()));
                valid.add(ARROW_RACK.get());
                valid.add(AMMO_CRATE.get());
                valid.add(MUNITIONS_RACK.get());
                return BlockEntityType.Builder.of(StorageBoxBlockEntity::new, valid.toArray(Block[]::new)).build(null);
            });

    public static void init(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, StorageConfig.SPEC, "exile_core-storage.toml");

        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(InventoryRowsSync.TYPE, InventoryRowsSync.CODEC, (msg, ctx) -> ctx.enqueueWork(msg::apply)));
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STORAGE_BOX_BE.get(), (be, side) -> new InvWrapper(be)));
        modBus.addListener(StorageRegistry::creativeTabs);

        NeoForge.EVENT_BUS.register(new StorageEvents());
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(StockpileSizeTable.INSTANCE));
        ExileServices.install(null, StockpileService.INSTANCE);

        if (FMLEnvironment.dist == Dist.CLIENT) StorageClient.init(modBus);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(BASKET_ITEM);
            e.accept(HIDE_SACK_ITEM);
            for (DeferredItem<BlockItem> crate : CRATE_ITEMS.values()) e.accept(crate);
            e.accept(ARROW_RACK_ITEM);
            e.accept(AMMO_CRATE_ITEM);
            e.accept(MUNITIONS_RACK_ITEM);
        }
    }
}
