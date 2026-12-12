package com.cybersicilian.exile_wilderness.block;

import net.minecraft.util.ColorRGBA;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The sea and coast biomes' own blocks (docs/biome-expansion.md § 3c, #1667): black sand (#3351), glasswort (#3350),
 * giant kelp (#3348), manganese nodules and sargassum (#3349). Shares {@link WildBlocks}' registers;
 * {@link #bootstrap()} loads the class before the registers fire.
 */
public final class SeaBlocks {
    /**
     * Black Sand Coast (#3351): volcanic sand washed for iron sand ({@code chemlib:iron_oxide_dust}), smelted in the
     * bloomery as a second road to iron.
     */
    public static final DeferredBlock<ColoredFallingBlock> BLACK_SAND = WildBlocks.BLOCKS.register("black_sand",
            () -> new ColoredFallingBlock(new ColorRGBA(0xFF1E2024),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.SAND).mapColor(MapColor.COLOR_BLACK).sound(SoundType.SAND)));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(BLACK_SAND);
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private SeaBlocks() {
    }
}
