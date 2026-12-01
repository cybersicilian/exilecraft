package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The seams between the globe's layers (docs/globe.md, #1574): what stands where bedrock would at a floor or roof that
 * opens onto another layer. They drop nothing and take the layer's pick (block tags), so the gate is the tool, never a
 * flag. The mantle seam lies between the Undergarden and the Nether (iron tier, Act 4); the core seam lies between the
 * Nether and the Core and under the Core's floor (the Act 8 tier, Enderite).
 */
public final class SeamBlocks {
    public static final DeferredBlock<Block> MANTLE_SEAM = WildBlocks.BLOCKS.register("mantle_seam",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).strength(25f, 1200f)
                    .requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> CORE_SEAM = WildBlocks.BLOCKS.register("core_seam",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).strength(50f, 1200f)
                    .requiresCorrectToolForDrops()));

    /** Loads this class, so its blocks join WildBlocks' register before it is registered. */
    public static void bootstrap() {
    }

    private SeamBlocks() {
    }
}
