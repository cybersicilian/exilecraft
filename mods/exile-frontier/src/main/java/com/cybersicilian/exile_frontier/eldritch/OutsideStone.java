package com.cybersicilian.exile_frontier.eldritch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The outside palette as blocks (#2380; docs/progression/eldritch-end.md § The look in one line): the eight faces the
 * End's outer islands wear from Act 8, drawn by vanilla's rules (never a recolour of End stone). Bone white, bruised
 * violet, oil-slick and a cold cyan that glows.
 *
 * <p>Each has its own job, so the set is not eight coats of one stone: <b>bone stone</b> is the islands' skin and
 * cuts into <b>bone bricks</b> and the <b>repeat tile</b>; <b>bruised stone</b> is the flesh under the skin;
 * <b>slick stone</b> is slippery underfoot; the <b>cyan vein</b> is the palette's one light; the
 * <b>hanging root</b> grows downward from whatever it hangs under ({@link HangingRootBlock}); and the
 * <b>eye stone</b> knows when it is watched ({@link EyeStoneBlock}). {@link OutsideEndFeature} lays them over
 * Nullscape's outer End as each chunk generates. On registers of its own so the Frontier's main registry does not grow.
 */
public final class OutsideStone {
    private OutsideStone() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileFrontier.MOD_ID);

    private static BlockBehaviour.Properties stone(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3.0F, 9.0F).sound(SoundType.STONE)
                .requiresCorrectToolForDrops();
    }

    /** The outer islands' skin: bone white, banded. */
    public static final DeferredBlock<Block> BONE_STONE = BLOCKS.registerSimpleBlock("bone_stone",
            stone(MapColor.SAND));
    /** The flesh under the skin and on every underside: bruised violet. */
    public static final DeferredBlock<Block> BRUISED_STONE = BLOCKS.registerSimpleBlock("bruised_stone",
            stone(MapColor.COLOR_PURPLE));
    /** Oil-slick pools of stone: as slippery as packed ice. */
    public static final DeferredBlock<Block> SLICK_STONE = BLOCKS.registerSimpleBlock("slick_stone",
            stone(MapColor.COLOR_BLUE).friction(0.98F));
    /** The cold cyan that glows: thin veins across the skin and the tips of what hangs. */
    public static final DeferredBlock<Block> CYAN_VEIN = BLOCKS.registerSimpleBlock("cyan_vein",
            stone(MapColor.COLOR_CYAN).lightLevel(s -> 9));
    /** Bone stone, cut. */
    public static final DeferredBlock<Block> BONE_BRICKS = BLOCKS.registerSimpleBlock("bone_bricks",
            stone(MapColor.SAND));
    /** The tile that repeats too many times. */
    public static final DeferredBlock<Block> REPEAT_TILE = BLOCKS.registerSimpleBlock("repeat_tile",
            stone(MapColor.COLOR_LIGHT_BLUE));
    /** Roots with no plant: they hang under the islands and grow downward. */
    public static final DeferredBlock<HangingRootBlock> HANGING_ROOT = BLOCKS.registerBlock("hanging_root",
            HangingRootBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.0F, 3.0F)
                    .sound(SoundType.ROOTS).randomTicks());
    /** A stone with an eye in it: it lights and gives a redstone signal while a player looks at it. */
    public static final DeferredBlock<EyeStoneBlock> EYE_STONE = BLOCKS.registerBlock("eye_stone",
            EyeStoneBlock::new, stone(MapColor.COLOR_BLUE).randomTicks()
                    .lightLevel(s -> s.getValue(EyeStoneBlock.WATCHED) ? 12 : 3));

    /** Every block of the palette, in creative-tab order. */
    static final List<DeferredBlock<? extends Block>> ALL = List.of(BONE_STONE, BRUISED_STONE, SLICK_STONE, CYAN_VEIN,
            BONE_BRICKS, REPEAT_TILE, HANGING_ROOT, EYE_STONE);
    static final List<DeferredItem<BlockItem>> ITEMS_ALL = ALL.stream()
            .map(b -> ITEMS.registerSimpleBlockItem(b)).toList();

    public static final Supplier<OutsideEndFeature> OUTSIDE_END = FEATURES.register("outside_end",
            () -> new OutsideEndFeature(NoneFeatureConfiguration.CODEC));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(OutsideStone::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        for (DeferredItem<BlockItem> item : ITEMS_ALL) event.accept(item.get());
    }
}
