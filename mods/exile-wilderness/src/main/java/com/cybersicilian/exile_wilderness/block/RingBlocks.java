package com.cybersicilian.exile_wilderness.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The ring biomes' own blocks (docs/biomes.md "Thirteen of our own", #1659), on {@link WildBlocks}' registers like
 * {@link WakeBlocks}. Their resources come from tools/gen_ring_biomes.py; {@link #bootstrap()} loads the class
 * before the registers fire.
 */
public final class RingBlocks {
    /**
     * Blackmoss Fen peat (#1708): soft bog dug with a shovel from under the fen's moss, a slow fuel (its burn time is
     * the furnace_fuels data map's, longer than coal's).
     */
    public static final DeferredBlock<Block> PEAT = WildBlocks.BLOCKS.registerSimpleBlock("peat",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.6F).sound(SoundType.MUD)
                    .ignitedByLava());

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(PEAT);
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private RingBlocks() {
    }
}
