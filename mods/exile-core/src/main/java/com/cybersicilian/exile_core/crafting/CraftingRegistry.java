package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.client.CraftingClient;
import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The inventory handles one 3x3 hand craft at a time. A knife on a log makes a crafting stump
 * ({@link LogStumps}) for instant batches. Its 2x2 grows to 3x3 one inlaid cell at a time. The workbench,
 * engineering bench and grand assembly table support 4x4, 5x5 and 6x6. Recipes are assigned to stations by
 * data ({@link StationAssignments}), and the recipe-card rack crafts from storage in reach ({@link RecipeRack}).
 * Registered from ExileCore's constructor with one call.
 */
public final class CraftingRegistry {
    private CraftingRegistry() {}

    /**
     * Every wood with a stump (logical completion): vanilla's eleven, then the pack's own; the pack's third-party woods
     * follow in {@link PackWoodStumps} (generated, #1024). A stump block is registered even when its wood's mod is
     * absent; its source, a log cut with a knife ({@link LogStumps}), reads {@code exile_core:stump_logs/<wood>}.
     */
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
            "cherry", "crimson", "warped", "bamboo", "redwood",
            "pear", "peach", "hawthorn", "lychee", "mango", "mangosteen", "durian", "bayberry", "fig",  // Exile Wilderness's fruit woods (#1458): tools/wood/gen_woods.py WOODS
            "olive", "pawpaw", "guava", "starfruit",  // and HarvestCraft 2's (#2521)
            "windspar");  // the Welkin's tree (#3393, #3426)

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    static {
        for (String name : java.util.List.of("hydraulic_press", "robotic_arm")) {
            var head = BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(5.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
            ITEMS.registerSimpleBlockItem(head);
        }
    }
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** Entity type only. Never persist a killed mob's NBT or equipment on gear. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.resources.ResourceLocation>> BOUND_SOUL =
            COMPONENTS.registerComponentType("bound_soul", b -> b.persistent(net.minecraft.resources.ResourceLocation.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /** A stump's owned cells (a {@link com.cybersicilian.exile.rules.CraftGrid} bit set), kept on the item when broken. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> CELLS =
            COMPONENTS.registerComponentType("craft_cells", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final Map<String, DeferredBlock<CraftingStumpBlock>> STUMPS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> STUMP_ITEMS = new LinkedHashMap<>();

    static {
        for (String wood : java.util.stream.Stream.concat(WOODS.stream(), PackWoodStumps.IDS.stream()).toList()) {
            SoundType sound = switch (wood) {
                case "crimson", "warped" -> SoundType.NETHER_WOOD;
                case "bamboo" -> SoundType.BAMBOO_WOOD;
                default -> SoundType.WOOD;
            };
            DeferredBlock<CraftingStumpBlock> block = BLOCKS.registerBlock(wood + "_crafting_stump", CraftingStumpBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(sound).noOcclusion());
            STUMPS.put(wood, block);
            STUMP_ITEMS.put(wood, ITEMS.registerSimpleBlockItem(block));
        }
    }

    /**
     * The grid stations after the stump (design: Crafting, The grid): workbench 4x4 (Act 1), engineering bench 5x5
     * (Act 4), grand assembly table 6x6 (Act 7); the Arcana bench, the study's tray for magic (Act 1); and the sewing table, the textile room's tray for
     * cloth and leather goods (Act 0, #1809). Each is a
     * {@link CraftingStumpBlock} of its {@link StationKind}.
     */
    public static final Map<StationKind, DeferredBlock<CraftingStumpBlock>> STATIONS = new LinkedHashMap<>();
    public static final Map<StationKind, DeferredItem<BlockItem>> STATION_ITEMS = new LinkedHashMap<>();

    static {
        station(StationKind.WORKBENCH, MapColor.WOOD, SoundType.WOOD, 2.5f);
        station(StationKind.ENGINEERING_BENCH, MapColor.METAL, SoundType.COPPER, 3.5f);
        station(StationKind.GRAND_ASSEMBLY_TABLE, MapColor.METAL, SoundType.NETHERITE_BLOCK, 5.0f);
        station(StationKind.ARCANA_BENCH, MapColor.COLOR_BROWN, SoundType.WOOD, 2.5f);
        station(StationKind.HEARTBLOOD_ALTAR, MapColor.STONE, SoundType.DEEPSLATE, 3.5f);
        station(StationKind.SEWING_TABLE, MapColor.WOOD, SoundType.WOOD, 2.5f);
    }

    private static void station(StationKind kind, MapColor color, SoundType sound, float strength) {
        DeferredBlock<CraftingStumpBlock> block = BLOCKS.registerBlock(kind.id().getPath(), p -> new CraftingStumpBlock(p, kind),
                BlockBehaviour.Properties.of().mapColor(color).strength(strength).sound(sound).noOcclusion());
        STATIONS.put(kind, block);
        STATION_ITEMS.put(kind, ITEMS.registerSimpleBlockItem(block));
    }

    /**
     * The kitchen's prep table (food tab: Building a kitchen): the stump's grid on a butcher's block, working by the
     * {@code exile_core:prep_table} station file, which claims every dish recipe, trains Cooking and stamps each dish.
     * It is the kitchen's {@code prep} appliance, and the surface the cook's hand tools work on ({@code food/kitchen/Handwork}).
     */
    public static final DeferredBlock<CraftingStumpBlock> PREP_TABLE = BLOCKS.registerBlock("prep_table",
            p -> new CraftingStumpBlock(p, StationKind.PREP_TABLE),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<net.minecraft.world.item.Item> BLOOD_VESSEL =
            ITEMS.registerSimpleItem("blood_vessel", new net.minecraft.world.item.Item.Properties().stacksTo(16));
    public static final DeferredItem<BlockItem> PREP_TABLE_ITEM = ITEMS.registerSimpleBlockItem(PREP_TABLE);

    public static final Supplier<BlockEntityType<CraftingStumpBlockEntity>> STUMP_BE = BLOCK_ENTITIES.register("crafting_stump",
            () -> BlockEntityType.Builder.of(CraftingStumpBlockEntity::new, java.util.stream.Stream.concat(
                    STUMPS.values().stream(), java.util.stream.Stream.concat(STATIONS.values().stream(), java.util.stream.Stream.of(PREP_TABLE)))
                    .map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);
    /** {@code exile_core:shaped}: shaped recipes up to 6x6 ({@link GridShapedRecipe}). */
    public static final DeferredHolder<RecipeSerializer<?>, GridShapedRecipe.Serializer<GridShapedRecipe>> GRID_SHAPED =
            SERIALIZERS.register("shaped", () -> new GridShapedRecipe.Serializer<>(GridShapedRecipe::new));
    /** {@code exile_core:shaped_colour}: a shaped recipe whose result takes the {@code base_color} of what it is made from ({@link ColourShapedRecipe}, #2787). */
    public static final DeferredHolder<RecipeSerializer<?>, GridShapedRecipe.Serializer<ColourShapedRecipe>> COLOUR_SHAPED =
            SERIALIZERS.register("shaped_colour", () -> new GridShapedRecipe.Serializer<>(ColourShapedRecipe::new));
    /** {@code exile_core:tool_shapeless}: a shapeless recipe that hands its craft tools back worn ({@link ToolShapelessRecipe}, #2334). */
    public static final DeferredHolder<RecipeSerializer<?>, ToolShapelessRecipe.Serializer> TOOL_SHAPELESS =
            SERIALIZERS.register("tool_shapeless", ToolShapelessRecipe.Serializer::new);

    public static void init(IEventBus modBus) {
        var circle = new HeartbloodCircle();
        com.cybersicilian.exile_core.multiblock.form.FormBehaviours.register(HeartbloodCircle.ID, circle);
        com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.register(circle,
                (m,level,part) -> part.equals("chalice") ? new ChaliceInlet(m) : null);
        NeoForge.EVENT_BUS.addListener(CairnSpawns::checkPeace);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> RecipeRack.clearIndex());
        NeoForge.EVENT_BUS.register(circle);
        // patterns up to the biggest grid: vanilla's own 3x3 menus still match only what fits them
        ShapedRecipePattern.setCraftingSize(GridShapedRecipe.MAX, GridShapedRecipe.MAX);
        HeartbloodEffects.SOUNDS.register(modBus);
        SERIALIZERS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        // a bench's shelf is a container like any other: the rack, hoppers, funnels and nearby storage reach it
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, STUMP_BE.get(),
                (be, side) -> be.shelf() == null ? null : new net.neoforged.neoforge.items.wrapper.InvWrapper(be.shelf())));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.WORKSHOPS) return;
            for (DeferredItem<BlockItem> item : STUMP_ITEMS.values()) e.accept(item.get());
            for (DeferredItem<BlockItem> item : STATION_ITEMS.values()) e.accept(item.get());
            e.accept(PREP_TABLE_ITEM.get());
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(HeartbloodMessages.Panel.TYPE, HeartbloodMessages.Panel.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> CraftingClient.openRites(msg)))
                .playToServer(HeartbloodMessages.Cast.TYPE, HeartbloodMessages.Cast.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) HeartbloodCircle.cast(sp, msg);
                        }))
                .playToClient(RackPayloads.Cards.TYPE, RackPayloads.Cards.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> CraftingClient.openRack(msg)))
                .playToServer(GridPlacement.TYPE, GridPlacement.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) msg.apply(sp);
                        }))
                .playToServer(RackPayloads.Pick.TYPE, RackPayloads.Pick.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) RecipeRack.pick(sp, msg);
                        })));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> { e.register(RecipeRackGameTest.class); e.register(BigGridGameTest.class); e.register(StationCoverageGameTest.class); e.register(BenchShelfGameTest.class); e.register(BenchTierGameTest.class); e.register(com.cybersicilian.exile_core.crafting.rules.RecipeRulesGameTest.class); });
        NeoForge.EVENT_BUS.register(new CraftingEvents());
        IngredientSwaps.register(NeoForge.EVENT_BUS);
        RoleMaterials.init(modBus);
        PackMetals.init(modBus);   // the pack's own metals, verdigris alloy first (#934)
        MetalFamily.init(modBus);  // dust, rod, wire and gear where no mod has them (#1826)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(StationAssignments.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(RecipeSkills.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SkyWorkings.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(com.cybersicilian.exile_core.crafting.tier.StationLadders.INSTANCE));
        if (FMLEnvironment.dist == Dist.CLIENT) CraftingClient.init(modBus);
    }
}
