package com.cybersicilian.exile_wilderness.block.sea;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Farming the sea and the tide (calls dashboard csea-1 and csea-3, 2026-12-14; docs/oceans.md wave 2): oyster ropes,
 * kelp lines, the fish pen's float and the tidewater of the flats. Shares {@link WildBlocks}' registers.
 */
public final class SeaFarmBlocks {
    public static final DeferredBlock<SeaLineBlock> OYSTER_ROPE = WildBlocks.BLOCKS.register("oyster_rope",
            () -> new SeaLineBlock(SeaLineBlock.Crop.OYSTER, line(MapColor.TERRACOTTA_WHITE)));
    public static final DeferredBlock<SeaLineBlock> KELP_LINE = WildBlocks.BLOCKS.register("kelp_line",
            () -> new SeaLineBlock(SeaLineBlock.Crop.KELP, line(MapColor.PLANT)));
    public static final DeferredBlock<PenFloatBlock> PEN_FLOAT = WildBlocks.BLOCKS.register("pen_float",
            () -> new PenFloatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.6F).noOcclusion()
                    .sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<TidewaterBlock> TIDEWATER = WildBlocks.BLOCKS.register("tidewater",
            () -> new TidewaterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WATER).noCollission().noOcclusion()
                    .replaceable().instabreak().noLootTable().randomTicks().sound(SoundType.MUD)
                    .pushReaction(PushReaction.DESTROY)));
    /** What the ropes and the flats give: eaten raw, or tied to a rope as the seed of the next. */
    public static final DeferredItem<Item> ROCK_OYSTER = WildBlocks.ITEMS.register("rock_oyster",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.4f).build())));

    /** A hand-held reel that sounds and fishes below a surface angler (#3686). */
    public static final DeferredItem<DeepLineItem> DEEP_LINE = WildBlocks.ITEMS.register("deep_line",
            () -> new DeepLineItem(new Item.Properties()));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(OYSTER_ROPE);
        WildBlocks.ITEMS.registerSimpleBlockItem(KELP_LINE);
        WildBlocks.ITEMS.register("pen_float", () -> new PlaceOnWaterBlockItem(PEN_FLOAT.get(), new Item.Properties()));
    }

    private SeaFarmBlocks() {
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private static BlockBehaviour.Properties line(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().strength(0.2F).sound(SoundType.WET_GRASS)
                .pushReaction(PushReaction.DESTROY);
    }

    /** Drops one roll of {@code exile_wilderness:<table>} at a block picked by hand. */
    static void harvest(ServerLevel level, BlockPos pos, @Nullable Player player, String table) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
        level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath("exile_wilderness", table))).getRandomItems(params)
                .forEach(stack -> Block.popResource(level, pos, stack));
    }
}
