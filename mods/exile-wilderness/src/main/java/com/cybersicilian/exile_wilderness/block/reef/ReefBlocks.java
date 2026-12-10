package com.cybersicilian.exile_wilderness.block.reef;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** The barrier reef's growths (#1782). Shares {@link WildBlocks}' registers. */
public final class ReefBlocks {
    public static final DeferredBlock<AnemoneBlock> ANEMONE = WildBlocks.BLOCKS.register("anemone",
            () -> new AnemoneBlock(growth(MapColor.COLOR_PINK).randomTicks()));
    public static final DeferredBlock<ReefGrowthBlock> SEA_FAN = WildBlocks.BLOCKS.register("sea_fan",
            () -> new ReefGrowthBlock(growth(MapColor.COLOR_PURPLE)));
    public static final DeferredBlock<UrchinBlock> URCHIN = WildBlocks.BLOCKS.register("urchin",
            () -> new UrchinBlock(growth(MapColor.COLOR_BLACK)));
    public static final DeferredItem<Item> URCHIN_ROE = WildBlocks.ITEMS.register("urchin_roe",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.4f).build())));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(ANEMONE);
        WildBlocks.ITEMS.registerSimpleBlockItem(SEA_FAN);
        WildBlocks.ITEMS.registerSimpleBlockItem(URCHIN);
    }

    private ReefBlocks() {
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private static BlockBehaviour.Properties growth(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().instabreak().sound(SoundType.CORAL_BLOCK)
                .pushReaction(PushReaction.DESTROY);
    }
}
