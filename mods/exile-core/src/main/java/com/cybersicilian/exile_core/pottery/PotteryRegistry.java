package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pottery.client.PotteryClient;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Act 0 pottery (design doc, By hand tab, #156): clay formed by hand on the ground, fired in a lined pit kiln,
 * charcoal from a sealed log pile, copper melted in a fired crucible and poured into a clay mould that is broken to
 * free a Tinkers part, and the first food containers (crock, storage jar). Everything here; ExileCore calls
 * {@link #init} once.
 */
public final class PotteryRegistry {
    private PotteryRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    // --- tags ---
    public static final TagKey<Item> CLAY = itemTag("pottery/clay");
    /** Client hint: items a sneak-use lays in a pit kiln (the server checks the firing table). */
    public static final TagKey<Item> FIRABLE = itemTag("pottery/firable");
    /** What makes a fire catch (a pit kiln needs at least one); also fuel by the fuel table. */
    public static final TagKey<Item> KINDLING = itemTag("pottery/kiln_kindling");
    public static final TagKey<Item> IGNITERS = itemTag("pottery/igniters");
    /** Block items a crock or jar still takes (seeds, string, redstone): loose goods, not placeable blocks. */
    public static final TagKey<Item> LOOSE_ITEMS = itemTag("storage/loose_items");
    public static final TagKey<Block> CRUCIBLE_HEAT = blockTag("pottery/crucible_heat_sources");
    public static final TagKey<Block> CHARCOAL_LOGS = blockTag("pottery/charcoal_pit_logs");
    /** What a built kiln's chamber is walled with (the hatch counts as wall). */
    public static final TagKey<Block> KILN_WALLS = blockTag("kiln_walls");
    /** High-grade refractory linings (#3274): seared/fireproof bricks and termite mounds; cuts kiln fuel need by 25%. */
    public static final TagKey<Block> REFRACTORY_WALLS = blockTag("refractory_walls");

    // --- data component ---
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Molten>> MOLTEN =
            COMPONENTS.registerComponentType("molten", b -> b.persistent(Molten.CODEC).networkSynchronized(Molten.STREAM));

    // --- blocks ---
    public static final DeferredBlock<ClayFormingBlock> CLAY_FORMING = BLOCKS.registerBlock("clay_forming",
            ClayFormingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.CLAY).strength(0.4f)
                    .sound(SoundType.GRAVEL).noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<PitKilnBlock> PIT_KILN = BLOCKS.registerBlock("pit_kiln",
            PitKilnBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.6f)
                    .sound(SoundType.GRASS).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY)
                    .lightLevel(s -> s.getValue(PitKilnBlock.STAGE) == PitKilnBlock.BURNING ? 15 : 0));
    public static final DeferredBlock<CharcoalPitBlock> CHARCOAL_PIT = BLOCKS.registerBlock("charcoal_pit",
            CharcoalPitBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5f)
                    .sound(SoundType.WOOD).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY).lightLevel(s -> 12));
    public static final DeferredBlock<Block> KILN_BRICKS = BLOCKS.registerSimpleBlock("kiln_bricks",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(2.0f, 6.0f).sound(SoundType.STONE));
    public static final DeferredBlock<Block> FIREBRICKS = BLOCKS.registerSimpleBlock("firebricks",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(2.0f, 6.0f).sound(SoundType.STONE));
    public static final DeferredBlock<Block> CHARCOAL_PILE = BLOCKS.registerSimpleBlock("charcoal_pile",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.6f).sound(SoundType.GRAVEL));
    public static final DeferredBlock<CrucibleBlock> CRUCIBLE = BLOCKS.registerBlock("crucible",
            CrucibleBlock::new, fired());
    public static final DeferredBlock<PotteryStorageBlock> CROCK = BLOCKS.registerBlock("crock",
            p -> new PotteryStorageBlock(p, Spoilage.Container.CROCK, 4), fired());
    public static final DeferredBlock<PotteryStorageBlock> STORAGE_JAR = BLOCKS.registerBlock("storage_jar",
            p -> new PotteryStorageBlock(p, Spoilage.Container.STORAGE_JAR, 6), fired());
    public static final DeferredBlock<MouldBlock> PICK_HEAD_MOULD = BLOCKS.registerBlock("pick_head_mould", MouldBlock::new, fired().noLootTable());
    public static final DeferredBlock<MouldBlock> AXE_HEAD_MOULD = BLOCKS.registerBlock("axe_head_mould", MouldBlock::new, fired().noLootTable());
    public static final DeferredBlock<MouldBlock> BLADE_MOULD = BLOCKS.registerBlock("blade_mould", MouldBlock::new, fired().noLootTable());
    public static final DeferredBlock<MouldBlock> INGOT_MOULD = BLOCKS.registerBlock("ingot_mould", MouldBlock::new, fired().noLootTable());
    /** The clay cooking pot (#2910): Farmer's Delight's cooking pot in clay, the pot's Act 0 form ({@link ClayPot}). */
    public static final DeferredBlock<Block> CLAY_COOKING_POT_BLOCK = BLOCKS.registerBlock("clay_cooking_pot",
            ClayPot::block, fired());
    public static final DeferredBlock<MouldBlock> JEWEL_BAND_MOULD = BLOCKS.registerBlock("jewel_band_mould", MouldBlock::new, fired().noLootTable());

    /** The built kiln's door (Act 1, copper hinges): docs/progression/vanilla-rework.md, section 1. */
    public static final DeferredBlock<KilnHatchBlock> KILN_HATCH = BLOCKS.registerBlock("kiln_hatch",
            KilnHatchBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.5f)
                    .sound(SoundType.METAL).lightLevel(s -> s.getValue(KilnHatchBlock.LIT) ? 10 : 0));

    private static BlockBehaviour.Properties fired() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8f)
                .sound(SoundType.DECORATED_POT).noOcclusion();
    }

    // --- block entities ---
    public static final Supplier<BlockEntityType<ClayFormingBlockEntity>> CLAY_FORMING_BE = BLOCK_ENTITIES.register("clay_forming",
            () -> BlockEntityType.Builder.of(ClayFormingBlockEntity::new, CLAY_FORMING.get()).build(null));
    public static final Supplier<BlockEntityType<PitKilnBlockEntity>> PIT_KILN_BE = BLOCK_ENTITIES.register("pit_kiln",
            () -> BlockEntityType.Builder.of(PitKilnBlockEntity::new, PIT_KILN.get()).build(null));
    public static final Supplier<BlockEntityType<CharcoalPitBlockEntity>> CHARCOAL_PIT_BE = BLOCK_ENTITIES.register("charcoal_pit",
            () -> BlockEntityType.Builder.of(CharcoalPitBlockEntity::new, CHARCOAL_PIT.get()).build(null));
    public static final Supplier<BlockEntityType<CrucibleBlockEntity>> CRUCIBLE_BE = BLOCK_ENTITIES.register("crucible",
            () -> BlockEntityType.Builder.of(CrucibleBlockEntity::new, CRUCIBLE.get()).build(null));
    public static final Supplier<BlockEntityType<PotteryStorageBlockEntity>> STORAGE_BE = BLOCK_ENTITIES.register("pottery_storage",
            () -> BlockEntityType.Builder.of(PotteryStorageBlockEntity::new, CROCK.get(), STORAGE_JAR.get()).build(null));
    public static final Supplier<BlockEntityType<KilnHatchBlockEntity>> KILN_HATCH_BE = BLOCK_ENTITIES.register("kiln_hatch",
            () -> BlockEntityType.Builder.of(KilnHatchBlockEntity::new, KILN_HATCH.get()).build(null));
    public static final Supplier<BlockEntityType<MouldBlockEntity>> MOULD_BE = BLOCK_ENTITIES.register("mould",
            () -> BlockEntityType.Builder.of(MouldBlockEntity::new,
                    PICK_HEAD_MOULD.get(), AXE_HEAD_MOULD.get(), BLADE_MOULD.get(), INGOT_MOULD.get(),
                    JEWEL_BAND_MOULD.get()).build(null));

    // --- items: unfired forms (what the clay forming table makes) ---
    public static final DeferredItem<Item> UNFIRED_GUARD = unfired("unfired_guard");
    public static final DeferredItem<Item> FIRED_GUARD = ITEMS.registerSimpleItem("fired_guard", new Item.Properties().stacksTo(1));
    private static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> FIGURES =
            DeferredRegister.create(Registries.ENTITY_TYPE,ExileCore.MODID);
    public static final Supplier<net.minecraft.world.entity.EntityType<TerracottaGuard>> GUARD = FIGURES.register("terracotta_guard",
            () -> net.minecraft.world.entity.EntityType.Builder.<TerracottaGuard>of(TerracottaGuard::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(.65f,1.95f).clientTrackingRange(8).build("terracotta_guard"));
    public static final DeferredItem<Item> UNFIRED_BOWL = unfired("unfired_bowl");
    public static final DeferredItem<Item> UNFIRED_COOKING_POT = unfired("unfired_cooking_pot");
    public static final DeferredItem<Item> UNFIRED_CROCK = unfired("unfired_crock");
    public static final DeferredItem<Item> UNFIRED_STORAGE_JAR = unfired("unfired_storage_jar");
    public static final DeferredItem<Item> UNFIRED_CRUCIBLE = unfired("unfired_crucible");
    public static final DeferredItem<Item> UNFIRED_FLOWER_POT = unfired("unfired_flower_pot");
    /** Fires into the clay cauldron, the first alchemy vessel (its block lives in alchemy). */
    public static final DeferredItem<Item> UNFIRED_CLAY_CAULDRON = ITEMS.registerSimpleItem("unfired_clay_cauldron", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> UNFIRED_ROOF_SHINGLES = ITEMS.registerSimpleItem("unfired_roof_shingles");
    /** Four bricks formed as one tray; the pit kiln fires them into vanilla bricks (the furnace no longer does). */
    public static final DeferredItem<Item> UNFIRED_BRICKS = ITEMS.registerSimpleItem("unfired_bricks");
    public static final DeferredItem<Item> UNFIRED_PICK_HEAD_MOULD = unfired("unfired_pick_head_mould");
    public static final DeferredItem<Item> UNFIRED_AXE_HEAD_MOULD = unfired("unfired_axe_head_mould");
    public static final DeferredItem<Item> UNFIRED_BLADE_MOULD = unfired("unfired_blade_mould");
    public static final DeferredItem<Item> UNFIRED_INGOT_MOULD = unfired("unfired_ingot_mould");
    public static final DeferredItem<Item> UNFIRED_JEWEL_BAND_MOULD = unfired("unfired_jewel_band_mould");

    private static DeferredItem<Item> unfired(String name) {
        return ITEMS.registerSimpleItem(name, new Item.Properties().stacksTo(16));
    }

    // --- items: fired ---
    public static final DeferredItem<BlockItem> CLAY_COOKING_POT = ITEMS.register("clay_cooking_pot",
            () -> new BlockItem(CLAY_COOKING_POT_BLOCK.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ROOF_SHINGLES = ITEMS.registerSimpleItem("roof_shingles");
    public static final DeferredItem<CrucibleItem> CRUCIBLE_ITEM = ITEMS.register("crucible",
            () -> new CrucibleItem(CRUCIBLE.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> CROCK_ITEM = ITEMS.registerSimpleBlockItem(CROCK);
    public static final DeferredItem<BlockItem> STORAGE_JAR_ITEM = ITEMS.registerSimpleBlockItem(STORAGE_JAR);
    public static final DeferredItem<BlockItem> PICK_HEAD_MOULD_ITEM = ITEMS.registerSimpleBlockItem(PICK_HEAD_MOULD);
    public static final DeferredItem<BlockItem> AXE_HEAD_MOULD_ITEM = ITEMS.registerSimpleBlockItem(AXE_HEAD_MOULD);
    public static final DeferredItem<BlockItem> BLADE_MOULD_ITEM = ITEMS.registerSimpleBlockItem(BLADE_MOULD);
    public static final DeferredItem<BlockItem> INGOT_MOULD_ITEM = ITEMS.registerSimpleBlockItem(INGOT_MOULD);
    public static final DeferredItem<BlockItem> JEWEL_BAND_MOULD_ITEM = ITEMS.registerSimpleBlockItem(JEWEL_BAND_MOULD);
    public static final DeferredItem<BlockItem> KILN_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(KILN_BRICKS);
    public static final DeferredItem<BlockItem> FIREBRICKS_ITEM = ITEMS.registerSimpleBlockItem(FIREBRICKS);
    public static final DeferredItem<BlockItem> CHARCOAL_PILE_ITEM = ITEMS.registerSimpleBlockItem(CHARCOAL_PILE);
    public static final DeferredItem<BlockItem> KILN_HATCH_ITEM = ITEMS.registerSimpleBlockItem(KILN_HATCH);

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** The one call from ExileCore's constructor. */
    public static void init(IEventBus modBus) {
        FIGURES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(GUARD.get(), net.minecraft.world.entity.Mob.createMobAttributes().build()));
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(PotteryRegistry::creativeTabs);
        modBus.addListener(EventPriority.HIGHEST, false, RegisterCapabilitiesEvent.class, ClayPot::capabilities);
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STORAGE_BE.get(), (be, side) -> be.items());
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, KILN_HATCH_BE.get(), (be, side) -> KeptStores.exposed(be,be.handler()));
        });
        NeoForge.EVENT_BUS.register(new PotteryEvents());
        KilnHearths.register();
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(PotteryTables.FORMS_LISTENER);
            e.addListener(PotteryTables.FIRING_LISTENER);
            e.addListener(PotteryTables.MELTING_LISTENER);
            e.addListener(PotteryTables.CASTING_LISTENER);
            e.addListener(KilnRecipes.LISTENER);
        });
        if (FMLEnvironment.dist == Dist.CLIENT) PotteryClient.init(modBus);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            for (DeferredItem<Item> i : List.of(UNFIRED_BOWL, UNFIRED_COOKING_POT, UNFIRED_CROCK, UNFIRED_STORAGE_JAR,
                    UNFIRED_CRUCIBLE, UNFIRED_CLAY_CAULDRON, UNFIRED_FLOWER_POT, UNFIRED_ROOF_SHINGLES, UNFIRED_PICK_HEAD_MOULD,
                    UNFIRED_AXE_HEAD_MOULD, UNFIRED_BLADE_MOULD, UNFIRED_INGOT_MOULD, ROOF_SHINGLES)) e.accept(i);
            e.accept(UNFIRED_GUARD);
            e.accept(FIRED_GUARD);
            e.accept(CHARCOAL_PILE_ITEM);
        } else if (e.getTabKey() == CreativeSections.WORKSHOPS) {
            e.accept(CRUCIBLE_ITEM);
            e.accept(KILN_BRICKS_ITEM);
            e.accept(FIREBRICKS_ITEM);
            e.accept(KILN_HATCH_ITEM);
            e.accept(CROCK_ITEM);
            e.accept(STORAGE_JAR_ITEM);
            e.accept(PICK_HEAD_MOULD_ITEM);
            e.accept(AXE_HEAD_MOULD_ITEM);
            e.accept(BLADE_MOULD_ITEM);
            e.accept(INGOT_MOULD_ITEM);
            e.accept(CLAY_COOKING_POT);
        }
    }
}
