package com.cybersicilian.exile_wilderness.block.garden;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The wild garden's registration (#2494). No item: gardens are found, not planted; breaking one drops its seeds by the
 * block loot table. Shares {@link WildBlocks}' registers.
 */
public final class WildGardens {
    public static final DeferredBlock<WildGardenBlock> WILD_GARDEN = WildBlocks.BLOCKS.register("wild_garden",
            () -> new WildGardenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak()
                    .sound(SoundType.SWEET_BERRY_BUSH).offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY)));

    private WildGardens() {
    }

    /** Loads this class, so its block joins WildBlocks' register before it is registered. */
    public static void bootstrap() {
    }
}
