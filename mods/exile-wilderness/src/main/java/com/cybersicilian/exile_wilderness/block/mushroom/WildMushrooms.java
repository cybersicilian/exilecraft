package com.cybersicilian.exile_wilderness.block.mushroom;

import com.cybersicilian.exile.rules.mushroom.Species;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The woodland mushrooms (#1776): one block and one item a species ({@link Species}), the truffle's a block of earth.
 * The death cap and the young puffball share the name "White Button", so only a spore print ({@link SporePaperBlock})
 * says which is food. The sulphur shelf ({@link SulphurShelfBlock}, #1709) is the Fogwood deadfall's bracket fungus;
 * its item is the block. Shares {@link WildBlocks}' registers.
 */
public final class WildMushrooms {
    private static final FoodProperties RAW = new FoodProperties.Builder().nutrition(1).saturationModifier(0.2f).build();
    private static final FoodProperties SHELF = new FoodProperties.Builder().nutrition(2).saturationModifier(0.3f).build();

    private static final Map<Species, DeferredBlock<WoodlandMushroomBlock>> BLOCKS = new EnumMap<>(Species.class);
    private static final Map<Species, DeferredItem<Item>> ITEMS = new EnumMap<>(Species.class);
    public static final DeferredBlock<SporePaperBlock> SPORE_PAPER = WildBlocks.BLOCKS.register("spore_paper",
            () -> new SporePaperBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).noCollission().instabreak()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY).noLootTable()));

    static {
        for (Species s : Species.values()) {
            BLOCKS.put(s, WildBlocks.BLOCKS.register(s == Species.TRUFFLE ? "truffle_earth" : s.id(), () -> new WoodlandMushroomBlock(s,
                    s == Species.TRUFFLE ? BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT)
                            : BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak()
                                    .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY))));
            ITEMS.put(s, WildBlocks.ITEMS.register(s.id(), () -> s.deadly() ? new DeadlyItem(new Item.Properties().food(RAW))
                    : new Item(new Item.Properties().food(RAW))));
        }
    }

    public static final DeferredBlock<WoodlandMushroomBlock> TRUFFLE_EARTH = BLOCKS.get(Species.TRUFFLE);

    public static final DeferredBlock<SulphurShelfBlock> SULPHUR_SHELF = WildBlocks.BLOCKS.register("sulphur_shelf",
            () -> new SulphurShelfBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).noCollission()
                    .instabreak().sound(SoundType.FUNGUS).pushReaction(PushReaction.DESTROY)));
    /** Placed back on a log it grows there; eaten from the hand anywhere else. */
    public static final DeferredItem<BlockItem> SULPHUR_SHELF_ITEM = WildBlocks.ITEMS.registerSimpleBlockItem(SULPHUR_SHELF,
            new Item.Properties().food(SHELF));

    private WildMushrooms() {
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    public static WoodlandMushroomBlock block(Species s) { return BLOCKS.get(s).get(); }

    public static Item item(Species s) { return ITEMS.get(s).get(); }

    /** The species an item is, or null: what a spore print can be taken from. */
    public static Species species(ItemStack stack) {
        for (Map.Entry<Species, DeferredItem<Item>> e : ITEMS.entrySet()) {
            if (stack.is(e.getValue().get())) return e.getKey();
        }
        return null;
    }

    /** A death cap: fine going down; the sickness comes on at once here, as poison and hunger. */
    static final class DeadlyItem extends Item {
        DeadlyItem(Properties properties) { super(properties); }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
            if (!level.isClientSide) {
                eater.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 60, 1));
                eater.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20 * 30));
            }
            return super.finishUsingItem(stack, level, eater);
        }
    }
}
