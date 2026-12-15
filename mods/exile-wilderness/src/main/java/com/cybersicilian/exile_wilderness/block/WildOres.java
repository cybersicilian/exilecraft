package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Wild materials no jar in the pack has: ores placed by the one ore data pack (datapacks/exile-ores, docs/worldgen.md
 * "Ores"), and the blocks of the microbiomes and rubber trees.
 * Tin stone (cassiterite, SnO2) is the Act 1 tin (#7): it breaks into cassiterite dust, which smelts to tin.
 * Deepslate tin stone is the same ore where a vein runs down into the deepslate (the full ore set; Ian, 2026-12-13,
 * #3485): a block with an item of its own, the same loot, placed by the ore pack's tin row.
 * Echo-bearing deepslate is the Act 6 rung (#782): deep deepslate that breaks into echo shards.
 * The fumarole is a fumarole field's vent (#503): a steaming hazard whose crust breaks into sulphur.
 * The rubber log is the jungle's rubber tree (#7): tapped with a bowl for latex from Act 0.
 * Enderite-bearing end stone is the Act 8 gear metal (#1073): outer-End ore that breaks into raw enderite, smelted to
 * the ingot Exile Tinkers forges into its Displace heads.
 * The ore geodes (Ian, 2026-12-09, "let's have ore geodes"): five metals each have a vug lined with their own druse,
 * a building stone that mines to itself, and grow their own crystals, which break into the metal's raw ore (Silk Touch
 * keeps them as decor). Placed by datapacks/tools/gen_ores.py (GEODES); its list must match {@link #GEODES}.
 */
public final class WildOres {
    public static final DeferredBlock<Block> CASSITERITE_ORE = WildBlocks.BLOCKS.register("cassiterite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredBlock<Block> DEEPSLATE_CASSITERITE_ORE = WildBlocks.BLOCKS.register("deepslate_cassiterite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
    /**
     * Tin stone in the other ore-bearing rocks (#3129): Seamless Ores has no host variants for our own ore, so these
     * are ours, placed by the ore pack's host targets (gen_ores.py HOSTED, same ids). Each drops the base ore's loot and
     * reads as it (exile_core SeamlessOres.hosted); none has an item, so none reaches a player.
     */
    public static final java.util.Map<String, DeferredBlock<Block>> HOSTED = java.util.Map.of(
            "granite", hosted("granite_cassiterite_ore", Blocks.GRANITE),
            "diorite", hosted("diorite_cassiterite_ore", Blocks.DIORITE),
            "andesite", hosted("andesite_cassiterite_ore", Blocks.ANDESITE));
    public static final DeferredBlock<Block> ECHO_ORE = WildBlocks.BLOCKS.register("echo_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
    public static final DeferredBlock<Block> ENDERITE_ORE = WildBlocks.BLOCKS.register("enderite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).strength(4.5f, 9f)));
    public static final DeferredItem<Item> RAW_ENDERITE = WildBlocks.ITEMS.registerSimpleItem("raw_enderite", new Item.Properties());
    public static final DeferredItem<Item> ENDERITE_INGOT = WildBlocks.ITEMS.registerSimpleItem("enderite_ingot", new Item.Properties());
    public static final DeferredItem<Item> ENDERITE_NUGGET = WildBlocks.ITEMS.registerSimpleItem("enderite_nugget", new Item.Properties());
    public static final DeferredBlock<Block> ENDERITE_BLOCK = WildBlocks.BLOCKS.register("enderite_block",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK)));
    public static final DeferredBlock<RubberLogBlock> RUBBER_LOG = WildBlocks.BLOCKS.register("rubber_log",
            () -> new RubberLogBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LOG)));
    public static final DeferredItem<Item> LATEX = WildBlocks.ITEMS.registerSimpleItem("latex",
            new Item.Properties().stacksTo(16).craftRemainder(Items.BOWL));   // the bowl it was tapped into comes back (#2618)
    public static final DeferredBlock<FumaroleBlock> FUMAROLE = WildBlocks.BLOCKS.register("fumarole",
            () -> new FumaroleBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF)));

    /** Geode linings and crystals by metal: iron, copper, gold, tin, zinc (gen_ores.py GEODES, same order). */
    public static final DeferredBlock<Block> HEMATITE_DRUSE = druse("hematite_druse", MapColor.TERRACOTTA_BLACK, SoundType.STONE);
    public static final DeferredBlock<AmethystClusterBlock> HEMATITE_ROSE = crystals("hematite_rose", MapColor.COLOR_GRAY, SoundType.METAL);
    public static final DeferredBlock<Block> MALACHITE_DRUSE = druse("malachite_druse", MapColor.COLOR_GREEN, SoundType.CALCITE);
    public static final DeferredBlock<AmethystClusterBlock> NATIVE_COPPER = crystals("native_copper", MapColor.COLOR_ORANGE, SoundType.COPPER);
    public static final DeferredBlock<Block> GOLD_QUARTZ_DRUSE = druse("gold_quartz_druse", MapColor.QUARTZ, SoundType.CALCITE);
    public static final DeferredBlock<AmethystClusterBlock> WIRE_GOLD = crystals("wire_gold", MapColor.GOLD, SoundType.METAL);
    public static final DeferredBlock<Block> CASSITERITE_DRUSE = druse("cassiterite_druse", MapColor.TERRACOTTA_BROWN, SoundType.STONE);
    public static final DeferredBlock<AmethystClusterBlock> CASSITERITE_CLUSTER = crystals("cassiterite_cluster", MapColor.TERRACOTTA_BROWN, SoundType.STONE);
    public static final DeferredBlock<Block> SMITHSONITE_DRUSE = druse("smithsonite_druse", MapColor.COLOR_LIGHT_BLUE, SoundType.CALCITE);
    public static final DeferredBlock<AmethystClusterBlock> SPHALERITE_CLUSTER = crystals("sphalerite_cluster", MapColor.TERRACOTTA_ORANGE, SoundType.STONE);
    public static final java.util.List<String> GEODES = java.util.List.of(
            "hematite_druse", "hematite_rose", "malachite_druse", "native_copper", "gold_quartz_druse", "wire_gold",
            "cassiterite_druse", "cassiterite_cluster", "smithsonite_druse", "sphalerite_cluster");

    private static DeferredBlock<Block> druse(String id, MapColor color, SoundType sound) {
        DeferredBlock<Block> block = WildBlocks.BLOCKS.register(id, () -> new Block(BlockBehaviour.Properties.of()
                .mapColor(color).strength(1.5F, 6.0F).sound(sound).requiresCorrectToolForDrops()));
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** As vanilla's amethyst cluster (stands out from the face it grows on), without its glow. */
    private static DeferredBlock<AmethystClusterBlock> crystals(String id, MapColor color, SoundType sound) {
        DeferredBlock<AmethystClusterBlock> block = WildBlocks.BLOCKS.register(id, () -> new AmethystClusterBlock(7.0F, 3.0F,
                BlockBehaviour.Properties.of().mapColor(color).forceSolidOn().noOcclusion().strength(1.5F)
                        .sound(sound).requiresCorrectToolForDrops().pushReaction(PushReaction.DESTROY)));
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(CASSITERITE_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(DEEPSLATE_CASSITERITE_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(ECHO_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(ENDERITE_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(ENDERITE_BLOCK);
        WildBlocks.ITEMS.registerSimpleBlockItem(FUMAROLE);
        WildBlocks.ITEMS.registerSimpleBlockItem(RUBBER_LOG);
    }

    private static DeferredBlock<Block> hosted(String id, Block rock) {
        return WildBlocks.BLOCKS.register(id, () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).mapColor(rock.defaultMapColor())));
    }

    /** Has Exile Core read each host variant of tin stone as tin stone (mining XP, makeup); called at common setup. */
    public static void readHostedAsBase() {
        for (DeferredBlock<Block> b : HOSTED.values()) com.cybersicilian.exile_core.compat.SeamlessOres.hosted(b.get(), CASSITERITE_ORE.get());
        com.cybersicilian.exile_core.compat.SeamlessOres.hosted(DEEPSLATE_CASSITERITE_ORE.get(), CASSITERITE_ORE.get());
    }

    /** Loads this class, so its blocks join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private WildOres() {
    }
}
