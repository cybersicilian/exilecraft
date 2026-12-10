package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Wild materials no jar in the pack has: ores placed by the one ore data pack (datapacks/exile-ores, docs/worldgen.md
 * "Ores"), and the blocks of the microbiomes and rubber trees.
 * Tin stone (cassiterite, SnO2) is the Act 1 tin (#7): it breaks into cassiterite dust, which smelts to tin.
 * Echo-bearing deepslate is the Act 6 rung (#782): deep deepslate that breaks into echo shards.
 * The fumarole is a fumarole field's vent (#503): a steaming hazard whose crust breaks into sulphur.
 * The rubber log is the jungle's rubber tree (#7): tapped with a bowl for latex from Act 0.
 * Enderite-bearing end stone is the Act 8 gear metal (#1073): outer-End ore that breaks into raw enderite, smelted to
 * the ingot Exile Tinkers forges into its Displace heads.
 */
public final class WildOres {
    public static final DeferredBlock<Block> CASSITERITE_ORE = WildBlocks.BLOCKS.register("cassiterite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredBlock<Block> ECHO_ORE = WildBlocks.BLOCKS.register("echo_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
    public static final DeferredBlock<Block> ENDERITE_ORE = WildBlocks.BLOCKS.register("enderite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).strength(4.5f, 9f)));
    public static final DeferredItem<Item> RAW_ENDERITE = WildBlocks.ITEMS.registerSimpleItem("raw_enderite", new Item.Properties());
    public static final DeferredItem<Item> ENDERITE_INGOT = WildBlocks.ITEMS.registerSimpleItem("enderite_ingot", new Item.Properties());
    public static final DeferredBlock<RubberLogBlock> RUBBER_LOG = WildBlocks.BLOCKS.register("rubber_log",
            () -> new RubberLogBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LOG)));
    public static final DeferredItem<Item> LATEX = WildBlocks.ITEMS.registerSimpleItem("latex",
            new Item.Properties().stacksTo(16).craftRemainder(Items.BOWL));   // the bowl it was tapped into comes back (#2618)
    public static final DeferredBlock<FumaroleBlock> FUMAROLE = WildBlocks.BLOCKS.register("fumarole",
            () -> new FumaroleBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF)));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(CASSITERITE_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(ECHO_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(ENDERITE_ORE);
        WildBlocks.ITEMS.registerSimpleBlockItem(FUMAROLE);
        WildBlocks.ITEMS.registerSimpleBlockItem(RUBBER_LOG);
    }

    /** Loads this class, so its blocks join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private WildOres() {
    }
}
