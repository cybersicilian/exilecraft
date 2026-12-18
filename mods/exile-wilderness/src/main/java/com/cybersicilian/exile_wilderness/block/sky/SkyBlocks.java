package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * What grows and stands on the floating islands (docs/sky-life.md). Shares {@link WildBlocks}' registers.
 * <ul>
 *   <li><b>Cloudcotton</b>: a fibre crop of the high air: the Welkin, or the overworld from y 150 (Act 0). Its bolls are spun into cloudcloth, the cloth
 *   for anything that rides the air. Verb: loft.</li>
 *   <li><b>Sunmelon</b>: a crop only above the cloud sea, in the Welkin (Act 4). Slices to eat; dried, the climbers'
 *   ration, which keeps. Verb: bask.</li>
 *   <li><b>Starmoss</b>: hangs under floating rock; the alchemy scheme's starmoss. Verb: scrape.</li>
 *   <li><b>Starheath</b>: a cushion on the summits above the cloud sea, open only at night. Verb: gather by night.</li>
 *   <li><b>Parasol bloom, kitegrass, mistreed</b>: the Bloom Isle's, Sky Isle's and Sky Fen's own plants
 *   ({@link IslePlantBlock}). Verbs: sow, read, tap.</li>
 *   <li><b>Updraft</b>: rising air off an island's windward rim, which lifts a paraglider. Verb: ride.</li>
 * </ul>
 * Stormbloom, the sky's keystone herb, is Exile Core's ({@code alchemy.KeystoneHerbBlock}), with the other seven.
 */
public final class SkyBlocks {
    public static final DeferredItem<Item> CLOUDCOTTON_SEEDS = WildBlocks.ITEMS.register("cloudcotton_seeds",
            () -> new ItemNameBlockItem(SkyBlocks.CLOUDCOTTON.get(), new Item.Properties()));
    public static final DeferredBlock<SkyCropBlock> CLOUDCOTTON = WildBlocks.BLOCKS.register("cloudcotton",
            () -> new SkyCropBlock(CLOUDCOTTON_SEEDS, crop(MapColor.SNOW)));
    /** A picked boll: light enough to drift off in a breeze. */
    public static final DeferredItem<Item> CLOUDCOTTON_BOLL = WildBlocks.ITEMS.registerSimpleItem("cloudcotton_boll");
    /** Spun and woven from bolls: the glider canopy's and the envelope's cloth. */
    public static final DeferredItem<Item> CLOUDCLOTH = WildBlocks.ITEMS.registerSimpleItem("cloudcloth");

    public static final DeferredItem<Item> SUNMELON_SEEDS = WildBlocks.ITEMS.register("sunmelon_seeds",
            () -> new ItemNameBlockItem(SkyBlocks.SUNMELON.get(), new Item.Properties()));
    public static final DeferredBlock<SkyCropBlock> SUNMELON = WildBlocks.BLOCKS.register("sunmelon",
            () -> new SkyCropBlock(SUNMELON_SEEDS, crop(MapColor.GOLD)));
    public static final DeferredItem<Item> SUNMELON_SLICE = WildBlocks.ITEMS.registerSimpleItem("sunmelon_slice",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.4f).build()));
    /** Dried on a rack: the climbers' ration, light and slow to spoil. */
    public static final DeferredItem<Item> DRIED_SUNMELON = WildBlocks.ITEMS.registerSimpleItem("dried_sunmelon",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6f).build()));

    public static final DeferredBlock<StarmossBlock> STARMOSS = WildBlocks.BLOCKS.register("starmoss",
            () -> new StarmossBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission()
                    .instabreak().sound(SoundType.MOSS_CARPET).lightLevel(s -> 2).pushReaction(PushReaction.DESTROY)));

    /** The summits' night-opening cushion (#3393): grows only in the Welkin above the cloud sea. Verb: gather by night. */
    public static final DeferredBlock<StarheathBlock> STARHEATH = WildBlocks.BLOCKS.register("starheath",
            () -> new StarheathBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks()
                    .instabreak().sound(SoundType.MOSS_CARPET).lightLevel(s -> s.getValue(StarheathBlock.OPEN) ? 4 : 0)
                    .pushReaction(PushReaction.DESTROY).noOcclusion()));
    /** An opened starheath flower: the Starwatch's chart ink, and an alchemy ingredient. */
    public static final DeferredItem<Item> STARHEATH_FLOWER = WildBlocks.ITEMS.registerSimpleItem("starheath_flower");

    /** The Bloom Isle's flower: its seed-parasols lift off. Verb: sow. */
    public static final DeferredBlock<ParasolBloomBlock> PARASOL_BLOOM = WildBlocks.BLOCKS.register("parasol_bloom",
            () -> new ParasolBloomBlock(islePlant(MapColor.COLOR_PINK).randomTicks()));
    /** The Sky Isle's grass, leaning along its island's long axis, towards the updrafts. Verb: read. */
    public static final DeferredBlock<KitegrassBlock> KITEGRASS = WildBlocks.BLOCKS.register("kitegrass",
            () -> new KitegrassBlock(islePlant(MapColor.SAND)));
    /** The Sky Fen's reed, which beads water out of the cloud. Verb: tap. */
    public static final DeferredBlock<MistreedBlock> MISTREED = WildBlocks.BLOCKS.register("mistreed",
            () -> new MistreedBlock(islePlant(MapColor.QUARTZ).randomTicks()));

    public static final DeferredBlock<UpdraftBlock> UPDRAFT = WildBlocks.BLOCKS.register("updraft",
            () -> new UpdraftBlock(BlockBehaviour.Properties.of().noCollission().noLootTable().replaceable()
                    .pushReaction(PushReaction.DESTROY).noOcclusion()));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(STARMOSS);
        WildBlocks.ITEMS.registerSimpleBlockItem(STARHEATH);
        WildBlocks.ITEMS.registerSimpleBlockItem(PARASOL_BLOOM);
        WildBlocks.ITEMS.registerSimpleBlockItem(KITEGRASS);
        WildBlocks.ITEMS.registerSimpleBlockItem(MISTREED);
    }

    private static BlockBehaviour.Properties islePlant(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).noCollission().instabreak().sound(SoundType.GRASS)
                .pushReaction(PushReaction.DESTROY).noOcclusion().offsetType(BlockBehaviour.OffsetType.XZ);
    }

    private static BlockBehaviour.Properties crop(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).noCollission().randomTicks().instabreak()
                .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY);
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private SkyBlocks() {
    }
}
