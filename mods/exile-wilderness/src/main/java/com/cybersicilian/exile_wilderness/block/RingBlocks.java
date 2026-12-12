package com.cybersicilian.exile_wilderness.block;

import java.util.function.Function;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The ring biomes' own blocks (docs/biomes.md "Thirteen of our own", #1659), on {@link WildBlocks}' registers like
 * {@link WakeBlocks}. Peat, gorse and reindeer lichen resources come from tools/gen_ring_biomes.py; the petrified wood
 * family's from tools/textures/blockdata.py (families.json "petrified_wood", which checks every id below is registered).
 * {@link #bootstrap()} loads the class before the registers fire.
 */
public final class RingBlocks {
    /**
     * Blackmoss Fen peat (#1708): soft bog dug with a shovel from under the fen's moss, a slow fuel (its burn time is
     * the furnace_fuels data map's, longer than coal's).
     */
    public static final DeferredBlock<Block> PEAT = WildBlocks.BLOCKS.registerSimpleBlock("peat",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.6F).sound(SoundType.MUD)
                    .ignitedByLava());

    /**
     * Gorse Common shrub (#3266): waist-high spiny shrub with yellow flowers; cut with shears or an axe for sprigs,
     * bound into fast-burning faggots.
     */
    public static final DeferredBlock<GorseBlock> GORSE = WildBlocks.BLOCKS.register("gorse",
            () -> new GorseBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission()
                    .strength(0.4F).sound(SoundType.AZALEA).offsetType(BlockBehaviour.OffsetType.XZ)
                    .ignitedByLava().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<Item> GORSE_SPRIG = WildBlocks.ITEMS.registerSimpleItem("gorse_sprig");
    public static final DeferredItem<Item> GORSE_FAGGOT = WildBlocks.ITEMS.registerSimpleItem("gorse_faggot");

    /**
     * Pinewood Barrens resin and pitch (#3267): resin tapped from living pine trunks (Dynamic Trees
     * {@code exile_core:pine_resin_tap} pod, via {@link RubberTapping}) and boiled at the Chemist's bench to pitch
     * (rosin) for waterproofing barrels and sealants.
     */
    public static final DeferredItem<Item> PINE_RESIN = WildBlocks.ITEMS.registerSimpleItem("pine_resin");
    public static final DeferredItem<Item> PITCH = WildBlocks.ITEMS.registerSimpleItem("pitch");

    /**
     * Gall-Oak Pasture oak gall (#3268): drops from oak leaves in the Gall-Oak Pasture; leaches richer tannin in the
     * Chemist's tub for iron-gall ink and crushes into black dye.
     */
    public static final DeferredItem<Item> OAK_GALL = WildBlocks.ITEMS.registerSimpleItem("oak_gall");

    /**
     * Termite Savanna refractory clay (#3274): harvested from cathedral mounds and termite mounds; fires 2:1 into
     * Tinkers seared bricks in a kiln (no grout) and yields 4 fireclay balls per 2 clay.
     */
    public static final DeferredItem<Item> TERMITE_CLAY = WildBlocks.ITEMS.registerSimpleItem("termite_clay");

    /**
     * Cork Dehesa cork (#3269): stripped from mature living {@code exile_core:cork_oak} trunks via
     * {@link CorkStripping}; seals brews at the Alchemy bench and buoys fishing nets and bobbers.
     */
    public static final DeferredItem<Item> CORK = WildBlocks.ITEMS.registerSimpleItem("cork");

    /**
     * Lichen Woodland reindeer lichen (#3270): pale grey-green carpet-like ground cover; crushes to purple dye
     * (orchil) and feeds grazing livestock as winter fodder.
     */
    public static final DeferredBlock<CarpetBlock> REINDEER_LICHEN = WildBlocks.BLOCKS.register("reindeer_lichen",
            () -> new CarpetBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY)
                    .strength(0.1F).sound(SoundType.MOSS_CARPET).ignitedByLava().pushReaction(PushReaction.DESTROY)));

    /**
     * Titan's Rest opalised giant bone (#3272): placed only by worldgen inside the giants' femurs and ribs; breaking it
     * drops a plain bone block (even with Silk Touch, so each opalised bone rolls once) and can give a rough black opal
     * to a pick (data/exile_wilderness/exile/specimens/titans_rest.json).
     */
    public static final DeferredBlock<RotatedPillarBlock> OPALISED_BONE = WildBlocks.BLOCKS.register("opalised_bone",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK)));

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(PEAT);
        WildBlocks.ITEMS.registerSimpleBlockItem(GORSE);
        WildBlocks.ITEMS.registerSimpleBlockItem(REINDEER_LICHEN);
        WildBlocks.ITEMS.registerSimpleBlockItem(OPALISED_BONE);
    }

    // Stonewood Barrens petrified wood (#1711): a stone family with a wood grain. Silica, so it wants a pick; the
    // log is the raw stone and breaks to cobbled, the heart (only worldgen places one) gives a specimen.
    private static BlockBehaviour.Properties petrified() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(SoundType.DRIPSTONE_BLOCK);
    }

    public static final DeferredBlock<RotatedPillarBlock> PETRIFIED_LOG = petrified("petrified_log", RotatedPillarBlock::new);
    public static final DeferredBlock<RotatedPillarBlock> PETRIFIED_HEART = petrified("petrified_heart", RotatedPillarBlock::new);
    public static final DeferredBlock<Block> COBBLED_PETRIFIED_WOOD = petrified("cobbled_petrified_wood", Block::new);
    public static final DeferredBlock<Block> POLISHED_PETRIFIED_WOOD = petrified("polished_petrified_wood", Block::new);
    public static final DeferredBlock<Block> PETRIFIED_WOOD_BRICKS = petrified("petrified_wood_bricks", Block::new);
    public static final DeferredBlock<Block> CRACKED_PETRIFIED_WOOD_BRICKS = petrified("cracked_petrified_wood_bricks", Block::new);
    public static final DeferredBlock<Block> MOSSY_PETRIFIED_WOOD_BRICKS = petrified("mossy_petrified_wood_bricks", Block::new);
    public static final DeferredBlock<Block> PETRIFIED_WOOD_TILES = petrified("petrified_wood_tiles", Block::new);
    public static final DeferredBlock<Block> PETRIFIED_WOOD_SHINGLES = petrified("petrified_wood_shingles", Block::new);
    public static final DeferredBlock<RotatedPillarBlock> PETRIFIED_WOOD_PILLAR = petrified("petrified_wood_pillar", RotatedPillarBlock::new);
    public static final DeferredBlock<Block> CHISELED_PETRIFIED_WOOD = petrified("chiseled_petrified_wood", Block::new);
    public static final DeferredBlock<Block> CUT_PETRIFIED_WOOD = petrified("cut_petrified_wood", Block::new);

    static {
        petrifiedShapes("cobbled_petrified_wood", COBBLED_PETRIFIED_WOOD);
        petrifiedShapes("polished_petrified_wood", POLISHED_PETRIFIED_WOOD);
        petrifiedShapes("petrified_wood_brick", PETRIFIED_WOOD_BRICKS);
        petrifiedShapes("petrified_wood_tile", PETRIFIED_WOOD_TILES);
    }

    private static <B extends Block> DeferredBlock<B> petrified(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = WildBlocks.BLOCKS.registerBlock(name, factory, petrified());
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** {@code <prefix>_stairs}, {@code _slab} and {@code _wall} of a base block (logical completion). */
    private static void petrifiedShapes(String prefix, DeferredBlock<Block> base) {
        petrified(prefix + "_stairs", p -> new StairBlock(base.get().defaultBlockState(), p));
        petrified(prefix + "_slab", SlabBlock::new);
        petrified(prefix + "_wall", p -> new WallBlock(p.forceSolidOn()));
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private RingBlocks() {
    }
}
