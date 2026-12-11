package com.cybersicilian.exile_wilderness.block;

import java.util.function.Function;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The looks Create's palette stones lack (#2932): cobbled, cracked bricks, mossy bricks, shingles and chiseled for
 * asurine, crimsite, ochrum, scorchia, scoria and veridium, and limestone's shingles, with stairs, slabs and walls of
 * the cobbled, mossy and shingled forms (as vanilla gives its cobblestone and mossy bricks; cracked and chiseled have
 * none). Their art and data come from tools/textures/families.json (family create_palette_stones,
 * designs_palette.py); cobbled smelts back to the stone, Create's cut bricks smelt to the cracked ones, and the cut
 * bricks with moss make the mossy ones. Strength as Create's palette stones.
 */
public final class PaletteStones {
    public static final DeferredBlock<Block> COBBLED_ASURINE = stone("cobbled_asurine", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> CRACKED_ASURINE = stone("cracked_asurine_bricks", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> MOSSY_ASURINE = stone("mossy_asurine_bricks", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> SHINGLES_ASURINE = stone("asurine_shingles", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> CHISELED_ASURINE = stone("chiseled_asurine", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<Block> COBBLED_CRIMSITE = stone("cobbled_crimsite", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> CRACKED_CRIMSITE = stone("cracked_crimsite_bricks", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> MOSSY_CRIMSITE = stone("mossy_crimsite_bricks", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> SHINGLES_CRIMSITE = stone("crimsite_shingles", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> CHISELED_CRIMSITE = stone("chiseled_crimsite", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> COBBLED_OCHRUM = stone("cobbled_ochrum", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<Block> CRACKED_OCHRUM = stone("cracked_ochrum_bricks", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<Block> MOSSY_OCHRUM = stone("mossy_ochrum_bricks", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<Block> SHINGLES_OCHRUM = stone("ochrum_shingles", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<Block> CHISELED_OCHRUM = stone("chiseled_ochrum", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<Block> COBBLED_SCORCHIA = stone("cobbled_scorchia", MapColor.COLOR_BLACK);
    public static final DeferredBlock<Block> CRACKED_SCORCHIA = stone("cracked_scorchia_bricks", MapColor.COLOR_BLACK);
    public static final DeferredBlock<Block> MOSSY_SCORCHIA = stone("mossy_scorchia_bricks", MapColor.COLOR_BLACK);
    public static final DeferredBlock<Block> SHINGLES_SCORCHIA = stone("scorchia_shingles", MapColor.COLOR_BLACK);
    public static final DeferredBlock<Block> CHISELED_SCORCHIA = stone("chiseled_scorchia", MapColor.COLOR_BLACK);
    public static final DeferredBlock<Block> COBBLED_SCORIA = stone("cobbled_scoria", MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<Block> CRACKED_SCORIA = stone("cracked_scoria_bricks", MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<Block> MOSSY_SCORIA = stone("mossy_scoria_bricks", MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<Block> SHINGLES_SCORIA = stone("scoria_shingles", MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<Block> CHISELED_SCORIA = stone("chiseled_scoria", MapColor.TERRACOTTA_BROWN);
    public static final DeferredBlock<Block> COBBLED_VERIDIUM = stone("cobbled_veridium", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> CRACKED_VERIDIUM = stone("cracked_veridium_bricks", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> MOSSY_VERIDIUM = stone("mossy_veridium_bricks", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> SHINGLES_VERIDIUM = stone("veridium_shingles", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> CHISELED_VERIDIUM = stone("chiseled_veridium", MapColor.WARPED_NYLIUM);
    public static final DeferredBlock<Block> SHINGLES_LIMESTONE = stone("limestone_shingles", MapColor.SAND);

    static {
        paletteShapes("cobbled_asurine", COBBLED_ASURINE);
        paletteShapes("mossy_asurine_brick", MOSSY_ASURINE);
        paletteShapes("asurine_shingle", SHINGLES_ASURINE);
        paletteShapes("cobbled_crimsite", COBBLED_CRIMSITE);
        paletteShapes("mossy_crimsite_brick", MOSSY_CRIMSITE);
        paletteShapes("crimsite_shingle", SHINGLES_CRIMSITE);
        paletteShapes("cobbled_ochrum", COBBLED_OCHRUM);
        paletteShapes("mossy_ochrum_brick", MOSSY_OCHRUM);
        paletteShapes("ochrum_shingle", SHINGLES_OCHRUM);
        paletteShapes("cobbled_scorchia", COBBLED_SCORCHIA);
        paletteShapes("mossy_scorchia_brick", MOSSY_SCORCHIA);
        paletteShapes("scorchia_shingle", SHINGLES_SCORCHIA);
        paletteShapes("cobbled_scoria", COBBLED_SCORIA);
        paletteShapes("mossy_scoria_brick", MOSSY_SCORIA);
        paletteShapes("scoria_shingle", SHINGLES_SCORIA);
        paletteShapes("cobbled_veridium", COBBLED_VERIDIUM);
        paletteShapes("mossy_veridium_brick", MOSSY_VERIDIUM);
        paletteShapes("veridium_shingle", SHINGLES_VERIDIUM);
        paletteShapes("limestone_shingle", SHINGLES_LIMESTONE);
    }

    private static BlockBehaviour.Properties props(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.25F, 6.0F).sound(SoundType.STONE);
    }

    private static DeferredBlock<Block> stone(String name, MapColor color) {
        DeferredBlock<Block> block = WildBlocks.BLOCKS.registerBlock(name, Block::new, props(color));
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** {@code <prefix>_stairs}, {@code _slab} and {@code _wall} of a base block (logical completion). */
    private static void paletteShapes(String prefix, DeferredBlock<Block> base) {
        register(prefix + "_stairs", p -> new StairBlock(base.get().defaultBlockState(), p));
        register(prefix + "_slab", SlabBlock::new);
        register(prefix + "_wall", p -> new WallBlock(p.forceSolidOn()));
    }

    private static void register(String name, Function<BlockBehaviour.Properties, ? extends Block> factory) {
        DeferredBlock<Block> block = WildBlocks.BLOCKS.registerBlock(name, factory, props(MapColor.STONE));
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private PaletteStones() {
    }
}
