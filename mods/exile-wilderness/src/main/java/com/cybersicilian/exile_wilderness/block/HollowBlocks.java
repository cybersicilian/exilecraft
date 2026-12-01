package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The Foxfire Hollows' own (docs/biomes.md): foxfire, a glowing mushroom, and its huge caps. Foxfire is a living light:
 * like any mushroom it spreads by itself in the dark and bone meal grows a huge one, so a cave can be lit without
 * fuel, and it is an Alchemy ingredient. The stems are vanilla mushroom stems and the floor is vanilla mycelium,
 * which the hollows are now the only home of. The glowworm is the hollows' critter. Shares {@link WildBlocks}'
 * registers; {@link #bootstrap()} loads the class before they fire.
 */
public final class HollowBlocks {
    /** Grown by bone meal on foxfire, and scattered over the hollows' floors. */
    public static final ResourceKey<ConfiguredFeature<?, ?>> HUGE_FOXFIRE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            ExileWilderness.id("huge_foxfire"));

    public static final DeferredBlock<MushroomBlock> FOXFIRE = block("foxfire", () -> new MushroomBlock(HUGE_FOXFIRE,
            BlockBehaviour.Properties.ofFullCopy(Blocks.RED_MUSHROOM).mapColor(MapColor.COLOR_CYAN).lightLevel(s -> 10)));

    public static final DeferredBlock<HugeMushroomBlock> FOXFIRE_CAP = block("foxfire_cap", () -> new HugeMushroomBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.RED_MUSHROOM_BLOCK).mapColor(MapColor.COLOR_CYAN).lightLevel(s -> 13)));

    /** A glowworm taken from its thread: rare bait (Tide) and an Alchemy ingredient's road. Caught alive, it goes in a jar. */
    public static final DeferredItem<Item> GLOWWORM = WildBlocks.ITEMS.registerSimpleItem("glowworm");

    public static final DeferredItem<DeferredSpawnEggItem> GLOWWORM_SPAWN_EGG = WildBlocks.ITEMS.register("glowworm_spawn_egg",
            () -> new DeferredSpawnEggItem(WildEntities.GLOWWORM, 0x1C2A3A, 0x7FF3FF, new Item.Properties()));

    private static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        DeferredBlock<B> b = WildBlocks.BLOCKS.register(name, factory);
        WildBlocks.ITEMS.registerSimpleBlockItem(b);
        return b;
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private HollowBlocks() {
    }
}
