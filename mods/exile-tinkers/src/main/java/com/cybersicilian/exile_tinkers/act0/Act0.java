package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlock;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlockEntity;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapEvents;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapSurfaceBlock;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapSurfaceBlockEntity;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.act0.world.GroundClutterBlock;
import com.cybersicilian.exile_tinkers.act0.world.LooseRockFeature;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Act 0, by hand (design doc "By hand" tab, #156): the first tools come from knapping, with no menu. Loose stones and
 * fallen sticks lie on the ground ({@code world}); a hard stone laid on the ground is knapped chip by chip into a
 * Tinkers head ({@code knapping}), and a stick or a bone laid the same way is whittled or carved with a knife into a
 * handle; a knife on the top of a log makes the first bench ({@link StumpCut}); bindings come off that bench's grid
 * (data, {@code recipe/act0}).
 *
 * <p>Kept apart from the rest of Exile Tinkers: one call, {@link #register}, from the mod's constructor.
 */
public final class Act0 {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileTinkers.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, ExileTinkers.MODID);

    // Tags (data/exile_tinkers/tags). Item tags reach the client, so it can predict the sneak-use.
    /** Stones that can be laid on the ground to knap, hard or soft; {@link KnapTable} decides which hold an edge. */
    public static final TagKey<Item> KNAPPING_STONES =
            TagKey.create(Registries.ITEM, ExileTinkers.id("knapping_stones"));
    /** The knapping stones that crumble (KnapTable's {@code knappable: false}), for the client, which lacks the table. */
    public static final TagKey<Item> SOFT_STONES = TagKey.create(Registries.ITEM, ExileTinkers.id("soft_knapping_stones"));
    /** What strikes the chips off: any stone. */
    public static final TagKey<Item> HAMMERSTONES = TagKey.create(Registries.ITEM, ExileTinkers.id("hammerstones"));
    /** Stock that is laid down (sneak-use) to whittle (sticks) or carve (bone); a knife does the cutting. */
    public static final TagKey<Item> CARVING_STOCK = TagKey.create(Registries.ITEM, ExileTinkers.id("carving_stock"));
    /** What whittles and carves: any knife or blade. */
    public static final TagKey<Item> CARVING_KNIVES = TagKey.create(Registries.ITEM, ExileTinkers.id("carving_knives"));
    /**
     * Knapped blades held bare, with no handle: a knife on their own (they cut fibre and whittle the first handle), worn
     * like a hammerstone ({@link com.cybersicilian.exile_tinkers.act0.knapping.HammerWear#BLADE_USES}).
     */
    public static final TagKey<Item> BARE_BLADES = TagKey.create(Registries.ITEM, ExileTinkers.id("bare_blades"));
    /** Every loose rock item. */
    public static final TagKey<Item> LOOSE_ROCKS = TagKey.create(Registries.ITEM, ExileTinkers.id("loose_rocks"));

    /** The rock families that lie loose on the ground, one per stone the world is made of. */
    public static final List<String> ROCKS = List.of(
            "stone", "andesite", "granite", "diorite", "tuff", "deepslate", "basalt", "sandstone", "limestone",
            "calcite");
    public static final Map<String, DeferredBlock<GroundClutterBlock>> LOOSE_ROCK = new LinkedHashMap<>();
    public static final List<DeferredItem<BlockItem>> LOOSE_ROCK_ITEMS = new ArrayList<>();

    static {
        for (String rock : ROCKS) {
            DeferredBlock<GroundClutterBlock> block = BLOCKS.registerBlock("loose_" + rock, GroundClutterBlock::new,
                    clutter(rock.equals("deepslate") ? SoundType.DEEPSLATE
                            : rock.equals("basalt") ? SoundType.BASALT
                            : rock.equals("calcite") ? SoundType.CALCITE : SoundType.STONE));
            LOOSE_ROCK.put(rock, block);
            LOOSE_ROCK_ITEMS.add(ITEMS.registerSimpleBlockItem(block));
        }
    }

    /** Fallen sticks under trees: picking them up (breaking) gives sticks. No item of its own. */
    public static final DeferredBlock<GroundClutterBlock> FALLEN_STICKS = BLOCKS.registerBlock("fallen_sticks",
            GroundClutterBlock::new, clutter(SoundType.WOOD).ignitedByLava());

    private static BlockBehaviour.Properties clutter(SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instabreak().noCollission().noOcclusion()
                .sound(sound).pushReaction(PushReaction.DESTROY);
    }

    // Bindings by hand, in any biome: grass gives plant fibre (loot modifier), three twist into cordage on the stump;
    // stripping a log sheds a bark strip ({@link BarkStrips}); hoofed animals drop rawhide strips (loot modifier).
    // Two of any make a Tinkers binding of its own material (data: recipe/act0/tool_binding_*.json).
    public static final DeferredItem<Item> PLANT_FIBRE = ITEMS.registerSimpleItem("plant_fibre");
    public static final DeferredItem<Item> CORDAGE = ITEMS.registerSimpleItem("cordage");
    public static final DeferredItem<Item> BARK_STRIP = ITEMS.registerSimpleItem("bark_strip");
    public static final DeferredItem<Item> RAWHIDE_STRIP = ITEMS.registerSimpleItem("rawhide_strip");
    public static final List<DeferredItem<Item>> BINDING_ITEMS = List.of(PLANT_FIBRE, CORDAGE, BARK_STRIP, RAWHIDE_STRIP);

    /** The knapping surface: a stone laid flat on the ground, worked chip by chip. Never an item. */
    public static final DeferredBlock<KnapSurfaceBlock> KNAP_SURFACE = BLOCKS.registerBlock("knapping_surface",
            KnapSurfaceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.2F)
                    .sound(SoundType.STONE).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));

    public static final Supplier<BlockEntityType<KnapSurfaceBlockEntity>> KNAP_SURFACE_ENTITY =
            BLOCK_ENTITIES.register("knapping_surface",
                    () -> BlockEntityType.Builder.of(KnapSurfaceBlockEntity::new, KNAP_SURFACE.get()).build(null));

    /** A stick or bone laid flat to whittle or carve, cut pixel by pixel to its part's sprite. Never an item. */
    public static final DeferredBlock<CarvingBlock> CARVING = BLOCKS.registerBlock("carving",
            CarvingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.2F)
                    .sound(SoundType.WOOD).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));

    public static final Supplier<BlockEntityType<CarvingBlockEntity>> CARVING_ENTITY =
            BLOCK_ENTITIES.register("carving",
                    () -> BlockEntityType.Builder.of(CarvingBlockEntity::new, CARVING.get()).build(null));

    public static final DeferredHolder<Feature<?>, LooseRockFeature> LOOSE_ROCK_FEATURE =
            FEATURES.register("loose_rock", LooseRockFeature::new);

    /** Exile Tinkers' own creative tab ({@code registry/TinkersItems}); Act 0's items are added to it. */
    private static final ResourceKey<CreativeModeTab> TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ExileTinkers.id("main"));

    private Act0() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(Act0::fillTab);
        NeoForge.EVENT_BUS.addListener(Act0::addReloadListeners);
        // High: a stick laid to whittle by sneak-use must win over other sneak-use handlers (a plain use plants a post).
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, KnapEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BarkStrips::onToolModify);
        NeoForge.EVENT_BUS.addListener(BarkStrips::onBareHand);
        NeoForge.EVENT_BUS.addListener(StumpCut::onRightClickBlock);
        if (!net.neoforged.fml.loading.FMLEnvironment.production) {
            NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.act0.carving.CarvingDemo::register);
            NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_tinkers.forge.ForgingDemo::register);
        }
        // Knapping's patterns and stones go to joining clients too, for the recipe viewer (Exile Core's ViewerTables).
        com.cybersicilian.exile_core.viewer.ViewerTables.share("exile/knapping", files -> new KnapTable().load(files));
    }

    /**
     * The stone each loose rock belongs to, for world generation: what lies under the soil decides the rock on top.
     * Create's limestone is looked up by id, so the map holds it only when Create is loaded.
     */
    public static Map<Block, Block> looseRockByStone() {
        Map<Block, Block> cached = rockByStone;
        if (cached != null) {
            return cached;
        }
        Map<Block, Block> map = new LinkedHashMap<>();
        map.put(Blocks.STONE, rock("stone"));
        map.put(Blocks.ANDESITE, rock("andesite"));
        map.put(Blocks.GRANITE, rock("granite"));
        map.put(Blocks.DIORITE, rock("diorite"));
        map.put(Blocks.TUFF, rock("tuff"));
        map.put(Blocks.DEEPSLATE, rock("deepslate"));
        map.put(Blocks.BASALT, rock("basalt"));
        map.put(Blocks.SMOOTH_BASALT, rock("basalt"));
        map.put(Blocks.SANDSTONE, rock("sandstone"));
        map.put(Blocks.RED_SANDSTONE, rock("sandstone"));
        map.put(Blocks.CALCITE, rock("calcite"));
        ResourceLocation limestone = ResourceLocation.fromNamespaceAndPath("create", "limestone");
        BuiltInRegistries.BLOCK.getOptional(limestone).ifPresent(b -> map.put(b, rock("limestone")));
        rockByStone = Map.copyOf(map);
        return rockByStone;
    }

    private static volatile Map<Block, Block> rockByStone;

    public static Block rock(String name) {
        return LOOSE_ROCK.get(name).get();
    }

    private static void addReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new KnapTable());
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(TAB)) {
            LOOSE_ROCK_ITEMS.forEach(item -> event.accept(item.get()));
            BINDING_ITEMS.forEach(item -> event.accept(item.get()));
        }
    }
}
