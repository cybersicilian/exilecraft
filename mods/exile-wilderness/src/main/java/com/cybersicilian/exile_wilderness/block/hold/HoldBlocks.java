package com.cybersicilian.exile_wilderness.block.hold;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Fathom building organisms and their sacrificial frame. */
public final class HoldBlocks {
    public static final DeferredBlock<HoldShellBlock> SHELL = WildBlocks.BLOCKS.register("hold_shell",
            () -> new HoldShellBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CALCITE)));
    public static final DeferredBlock<HoldFrameBlock> FRAME = WildBlocks.BLOCKS.register("hold_frame",
            () -> new HoldFrameBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SCAFFOLDING).randomTicks()));
    public static final DeferredBlock<HoldPolypBlock> POLYP = WildBlocks.BLOCKS.register("lamp_polyp",
            () -> new HoldPolypBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CALCITE).randomTicks()
                    .lightLevel(state -> state.getValue(HoldPolypBlock.AGE) * 5)));
    public static final DeferredBlock<Block> DEAD_POLYP = WildBlocks.BLOCKS.register("dead_lamp_polyp",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BUBBLE_CORAL_BLOCK)));
    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(SHELL);
        WildBlocks.ITEMS.registerSimpleBlockItem(FRAME);
        WildBlocks.ITEMS.registerSimpleBlockItem(POLYP);
        WildBlocks.ITEMS.registerSimpleBlockItem(DEAD_POLYP);
    }
    public static void bootstrap() {}
    private HoldBlocks() {}
}
