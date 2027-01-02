package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import com.cybersicilian.exile_core.work.Workables;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The metal stock ladder's blocks (docs/progression/processing-ladders.md, metal stock; #2337): the bench vise (hand
 * rung: draw plate and jaws) and the crank drawing bench (crank rung). Plates by hand are beaten on the stone anvil
 * ({@link Beating}). The rung after them is Create's press and Crafts &amp; Additions' rolling mill. ExileCore calls
 * {@link #init}.
 */
public final class StockRegistry {
    private StockRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<BenchViseBlock> BENCH_VISE = BLOCKS.registerBlock("bench_vise", BenchViseBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.ANVIL)
                    .requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> BENCH_VISE_ITEM = ITEMS.registerSimpleBlockItem(BENCH_VISE);
    public static final DeferredBlock<DrawingBenchBlock> DRAWING_BENCH = BLOCKS.registerBlock("drawing_bench", DrawingBenchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(3.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> DRAWING_BENCH_ITEM = ITEMS.registerSimpleBlockItem(DRAWING_BENCH);

    public static final Supplier<BlockEntityType<HandStationBlockEntity>> BENCH_VISE_BE = HandStationBlockEntity.type(BLOCK_ENTITIES, BENCH_VISE);
    public static final Supplier<BlockEntityType<DrawingBenchBlockEntity>> DRAWING_BENCH_BE = BLOCK_ENTITIES.register("drawing_bench",
            () -> BlockEntityType.Builder.of(DrawingBenchBlockEntity::new, DRAWING_BENCH.get()).build(null));

    /** Only missing stock. Brass, bronze, steel rods and all other plate forms use their existing providers. */
    private static final java.util.List<DeferredItem<Item>> FRAME_STOCK = java.util.stream.Stream.of(
            "brass_screw","bronze_screw","steel_screw","cobalt_screw","duratium_screw",
            "cobalt_rod","duratium_rod","duratium_plate").map(ITEMS::registerSimpleItem).toList();

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        Workables.register(BENCH_VISE, BenchViseBlock.WORK);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                DRAWING_BENCH_BE.get(), (bench, side) -> bench.access()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) FRAME_STOCK.forEach(i->e.accept(i.get()));
            if (e.getTabKey() == CreativeSections.WORKSHOPS) {
                e.accept(BENCH_VISE_ITEM);
                e.accept(DRAWING_BENCH_ITEM);
            }
        });
    }
}
