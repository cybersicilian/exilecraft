package com.cybersicilian.exile_wilderness.block;

import java.util.function.Function;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The stones and drops of the Larvikite Caverns and Marble Galleries:
 * <ul>
 *   <li><b>Larvikite</b> ("Blue Pearl Granite"): a coarse midnight-blue plutonic granitoid whose feldspar crystals
 *       flash electric cyan-blue schiller; {@link #SCHILLER_LARVikite} is its glowing vein rock in the caverns,
 *       yielding {@link #LARVIKITE_CORE}.</li>
 *   <li><b>Marble</b>: classical veined white-and-gold metamorphic limestone of the underground galleries.</li>
 * </ul>
 * Block states, models, loot, recipes, tags, Chipped groups and pack manifest rows come from
 * {@code tools/textures/blockdata.py} ({@code families.json} families {@code larvikite} and {@code marble}).
 */
public final class CavernStones {
    private static BlockBehaviour.Properties larvikiteProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLUE)
                .instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                .strength(2.2F, 6.5F).sound(SoundType.DEEPSLATE);
    }

    private static BlockBehaviour.Properties marbleProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ)
                .instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                .strength(1.8F, 6.0F).sound(SoundType.CALCITE);
    }

    // ---- Larvikite family ------------------------------------------------------------------------------------------
    public static final DeferredBlock<Block> LARVIKITE = larvikite("larvikite", Block::new);
    public static final DeferredBlock<Block> SCHILLER_LARVIKITE = WildBlocks.BLOCKS.registerBlock(
            "schiller_larvikite", Block::new, larvikiteProps().lightLevel(s -> 7));
    public static final DeferredBlock<Block> COBBLED_LARVIKITE = larvikite("cobbled_larvikite", Block::new);
    public static final DeferredBlock<Block> POLISHED_LARVIKITE = larvikite("polished_larvikite", Block::new);
    public static final DeferredBlock<Block> LARVIKITE_BRICKS = larvikite("larvikite_bricks", Block::new);
    public static final DeferredBlock<Block> CRACKED_LARVIKITE_BRICKS = larvikite("cracked_larvikite_bricks", Block::new);
    public static final DeferredBlock<Block> MOSSY_LARVIKITE_BRICKS = larvikite("mossy_larvikite_bricks", Block::new);
    public static final DeferredBlock<Block> LARVIKITE_TILES = larvikite("larvikite_tiles", Block::new);
    public static final DeferredBlock<Block> LARVIKITE_SHINGLES = larvikite("larvikite_shingles", Block::new);
    public static final DeferredBlock<RotatedPillarBlock> LARVIKITE_PILLAR = larvikite("larvikite_pillar", RotatedPillarBlock::new);
    public static final DeferredBlock<Block> CHISELED_LARVIKITE = larvikite("chiseled_larvikite", Block::new);
    public static final DeferredBlock<Block> CUT_LARVIKITE = larvikite("cut_larvikite", Block::new);

    // ---- Marble family ---------------------------------------------------------------------------------------------
    public static final DeferredBlock<Block> MARBLE = marble("marble", Block::new);
    public static final DeferredBlock<Block> COBBLED_MARBLE = marble("cobbled_marble", Block::new);
    public static final DeferredBlock<Block> POLISHED_MARBLE = marble("polished_marble", Block::new);
    public static final DeferredBlock<Block> MARBLE_BRICKS = marble("marble_bricks", Block::new);
    public static final DeferredBlock<Block> CRACKED_MARBLE_BRICKS = marble("cracked_marble_bricks", Block::new);
    public static final DeferredBlock<Block> MOSSY_MARBLE_BRICKS = marble("mossy_marble_bricks", Block::new);
    public static final DeferredBlock<Block> MARBLE_TILES = marble("marble_tiles", Block::new);
    public static final DeferredBlock<Block> MARBLE_SHINGLES = marble("marble_shingles", Block::new);
    public static final DeferredBlock<RotatedPillarBlock> MARBLE_PILLAR = marble("marble_pillar", RotatedPillarBlock::new);
    public static final DeferredBlock<Block> CHISELED_MARBLE = marble("chiseled_marble", Block::new);
    public static final DeferredBlock<Block> CUT_MARBLE = marble("cut_marble", Block::new);

    // ---- Cavern drops & reagents -----------------------------------------------------------------------------------
    /** Glowing schiller-feldspar heart from schiller larvikite, Larvikite Elementals and Larvikite Golems. */
    public static final DeferredItem<Item> LARVIKITE_CORE = WildBlocks.ITEMS.registerSimpleItem("larvikite_core");
    /** Petrifying eye trophy/reagent from the Gorgon of the Marble Galleries. */
    public static final DeferredItem<Item> GORGON_EYE = WildBlocks.ITEMS.registerSimpleItem("gorgon_eye");
    /** Weathered bronze spearhead relic from Hoplites: melts to bronze or modifies Tinkers thrown weapons. */
    public static final DeferredItem<Item> HOPLITE_SPEARHEAD = WildBlocks.ITEMS.registerSimpleItem("hoplite_spearhead");

    static {
        WildBlocks.ITEMS.registerSimpleBlockItem(SCHILLER_LARVIKITE);
        larvikiteShapes("cobbled_larvikite", COBBLED_LARVIKITE);
        larvikiteShapes("polished_larvikite", POLISHED_LARVIKITE);
        larvikiteShapes("larvikite_brick", LARVIKITE_BRICKS);
        larvikiteShapes("larvikite_tile", LARVIKITE_TILES);

        marbleShapes("cobbled_marble", COBBLED_MARBLE);
        marbleShapes("polished_marble", POLISHED_MARBLE);
        marbleShapes("marble_brick", MARBLE_BRICKS);
        marbleShapes("marble_tile", MARBLE_TILES);
    }

    private static <B extends Block> DeferredBlock<B> larvikite(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = WildBlocks.BLOCKS.registerBlock(name, factory, larvikiteProps());
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static <B extends Block> DeferredBlock<B> marble(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = WildBlocks.BLOCKS.registerBlock(name, factory, marbleProps());
        WildBlocks.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static void larvikiteShapes(String prefix, DeferredBlock<Block> base) {
        larvikite(prefix + "_stairs", p -> new StairBlock(base.get().defaultBlockState(), p));
        larvikite(prefix + "_slab", SlabBlock::new);
        larvikite(prefix + "_wall", p -> new WallBlock(p.forceSolidOn()));
    }

    private static void marbleShapes(String prefix, DeferredBlock<Block> base) {
        marble(prefix + "_stairs", p -> new StairBlock(base.get().defaultBlockState(), p));
        marble(prefix + "_slab", SlabBlock::new);
        marble(prefix + "_wall", p -> new WallBlock(p.forceSolidOn()));
    }

    public static void bootstrap() {
    }

    private CavernStones() {
    }
}
