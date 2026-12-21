package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.world.globe.BurrowBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The seams between the globe's layers (docs/globe.md, #1574): what stands where bedrock would at a floor or roof that
 * opens onto another layer. They drop nothing and take the layer's pick (block tags), so the gate is the tool, never a
 * flag. The hive seam takes Act 7 heads; mantle seam lies between the Undergarden and the Nether (iron tier,
 * Act 4); the core seam lies between the Nether and the Core and under the Core's floor (the Act 8 tier, Enderite).
 * The burrow's mouth is the other way between layers: the Outlands' nests that lead down into the hive.
 */
public final class SeamBlocks {
    public static final DeferredBlock<Block> MANTLE_SEAM = WildBlocks.BLOCKS.register("mantle_seam",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).strength(25f, 1200f)
                    .requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> HIVE_SEAM = WildBlocks.BLOCKS.register("hive_seam",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).strength(25f, 1200f)
                    .requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> CORE_SEAM = WildBlocks.BLOCKS.register("core_seam",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).strength(50f, 1200f)
                    .requiresCorrectToolForDrops()));
    /**
     * A burrow's mouth, the way from the Outlands down into the hive and back (world.globe.Burrows, 2026-12-03):
     * unseen, unbreakable, no item, like the end portal it stands in for.
     */
    public static final DeferredBlock<BurrowBlock> BURROW = WildBlocks.BLOCKS.register("burrow",
            () -> new BurrowBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).noCollission()
                    .noLootTable().noOcclusion().strength(-1.0F, 3_600_000.0F).pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state, level, pos, type) -> false)));

    /** Loads this class, so its blocks join WildBlocks' register before it is registered. */
    public static void bootstrap() {
    }

    private SeamBlocks() {
    }
}
