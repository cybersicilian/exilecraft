package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Glass that suits the setting (Ian, 2026-12-17: plain glass panes feel "anachronistic"). Leaded and stained glass are
 * Chipped's; these are the two ends it lacks, each a block and a pane that drop themselves:
 * <ul>
 *   <li><b>Crude glass</b>: forest glass, green from the iron in the sand and full of bubbles. Cheap, and it blurs what
 *       stands behind it. Sand and ash on the lab's roasting hearth, or red sand in any kiln (Act 0).</li>
 *   <li><b>Crystal glass</b>: quartz melted in place of sand, so no tint; bevelled and star-cut (Act 4).</li>
 * </ul>
 * Structures get them by what their walls are made of: {@code world/motif/Glazing}.
 */
public final class PeriodGlass {
    public static final DeferredBlock<TransparentBlock> CRUDE_GLASS = WildBlocks.BLOCKS.register("crude_glass",
            () -> new TransparentBlock(like(Blocks.GLASS, MapColor.COLOR_GREEN)));
    public static final DeferredBlock<IronBarsBlock> CRUDE_GLASS_PANE = WildBlocks.BLOCKS.register("crude_glass_pane",
            () -> new IronBarsBlock(like(Blocks.GLASS_PANE, MapColor.COLOR_GREEN)));
    public static final DeferredBlock<TransparentBlock> CRYSTAL_GLASS = WildBlocks.BLOCKS.register("crystal_glass",
            () -> new TransparentBlock(like(Blocks.GLASS, MapColor.QUARTZ)));
    public static final DeferredBlock<IronBarsBlock> CRYSTAL_GLASS_PANE = WildBlocks.BLOCKS.register("crystal_glass_pane",
            () -> new IronBarsBlock(like(Blocks.GLASS_PANE, MapColor.QUARTZ)));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(CRUDE_GLASS);
        WildBlocks.ITEMS.registerSimpleBlockItem(CRUDE_GLASS_PANE);
        WildBlocks.ITEMS.registerSimpleBlockItem(CRYSTAL_GLASS);
        WildBlocks.ITEMS.registerSimpleBlockItem(CRYSTAL_GLASS_PANE);
    }

    private static BlockBehaviour.Properties like(net.minecraft.world.level.block.Block glass, MapColor colour) {
        return BlockBehaviour.Properties.ofFullCopy(glass).mapColor(colour);
    }

    /** Loads the class, so its blocks join {@link WildBlocks}' registers before they fire. */
    public static void bootstrap() {
    }

    private PeriodGlass() {
    }
}
