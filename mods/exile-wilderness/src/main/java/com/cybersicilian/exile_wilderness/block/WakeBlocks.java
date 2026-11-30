package com.cybersicilian.exile_wilderness.block;

import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The Wake ring's own biomes (docs/biomes.md): the Sedgemere's rush, the Chalk Downs' chalk family and flint, and
 * the Hazel Coppice's stools, withies and wattle. They share {@link WildBlocks}' registers, so they land in the same
 * creative tabs; {@link #bootstrap()} loads the class before the registers fire.
 */
public final class WakeBlocks {
    /** A chalk family member: the block, its stairs, slab and wall (logical completion). */
    public record StoneSet(DeferredBlock<Block> base, DeferredBlock<StairBlock> stairs, DeferredBlock<SlabBlock> slab,
                           DeferredBlock<WallBlock> wall) {
    }

    // Sedgemere
    public static final DeferredBlock<RushBlock> RUSH = block("rush", () -> new RushBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS)
            .offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava().pushReaction(PushReaction.DESTROY)));

    /** Rush dipped in tallow: a dim light that burns out (#471). */
    public static final DeferredBlock<RushlightBlock> RUSHLIGHT = block("rushlight", () -> new RushlightBlock(BlockBehaviour.Properties.of()
            .noCollission().instabreak().lightLevel(s -> 10).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY)));

    // Chalk Downs: soft rock, quick to dig, white on the map.
    private static BlockBehaviour.Properties chalk(float strength) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(strength, strength * 4).sound(SoundType.CALCITE);
    }

    public static final StoneSet CHALK = stoneSet("chalk", "chalk", 0.8F);
    /** Chalk with flint nodules: breaks into flint, the Act 0 knapper's stone. */
    public static final DeferredBlock<Block> FLINTY_CHALK = block("flinty_chalk", () -> new Block(chalk(1.0F)));
    public static final StoneSet POLISHED_CHALK = stoneSet("polished_chalk", "polished_chalk", 1.2F);
    public static final StoneSet CHALK_BRICKS = stoneSet("chalk_bricks", "chalk_brick", 1.2F);

    // Hazel Coppice
    public static final DeferredBlock<CoppiceStoolBlock> COPPICE_STOOL = block("coppice_stool",
            () -> new CoppiceStoolBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F)
                    .sound(SoundType.WOOD).noOcclusion().randomTicks().ignitedByLava()));
    public static final DeferredItem<Item> WITHY = WildBlocks.ITEMS.registerSimpleItem("withy");
    public static final DeferredBlock<FenceBlock> WATTLE_FENCE = block("wattle_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE).strength(1.5F)));
    public static final DeferredBlock<FenceGateBlock> WATTLE_FENCE_GATE = block("wattle_fence_gate",
            () -> new FenceGateBlock(WoodType.OAK, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE).strength(1.5F)));

    private static StoneSet stoneSet(String base, String prefix, float strength) {
        DeferredBlock<Block> b = block(base, () -> new Block(chalk(strength)));
        return new StoneSet(b,
                block(prefix + "_stairs", () -> new StairBlock(b.get().defaultBlockState(), chalk(strength))),
                block(prefix + "_slab", () -> new SlabBlock(chalk(strength))),
                block(prefix + "_wall", () -> new WallBlock(chalk(strength).forceSolidOn())));
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        DeferredBlock<B> b = WildBlocks.BLOCKS.register(name, factory);
        WildBlocks.ITEMS.registerSimpleBlockItem(b);
        return b;
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private WakeBlocks() {
    }
}
