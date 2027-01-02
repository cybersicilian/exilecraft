package com.cybersicilian.exile_core.quern;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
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
 * The grain ladder's crank rung (docs/progression/processing-ladders.md, grain; #2331): the quern, between the mortar
 * and pestle on the prep table and Create's millstone. ExileCore calls {@link #init}.
 */
public final class QuernRegistry {
    private QuernRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<QuernBlock> QUERN = BLOCKS.registerBlock("quern", QuernBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5f, 6f).sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> QUERN_ITEM = ITEMS.registerSimpleBlockItem(QUERN);

    // Keep the .10.2 block and item IDs and propertyless state for existing worlds and inventories.
    public static final DeferredBlock<net.minecraft.world.level.block.Block> MILL_RUNNER = BLOCKS.registerSimpleBlock("mill_runner",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5f, 6f).sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> MILL_RUNNER_ITEM = ITEMS.registerSimpleBlockItem(MILL_RUNNER);

    public static final Supplier<BlockEntityType<QuernBlockEntity>> QUERN_BE = BLOCK_ENTITIES.register("quern",
            () -> BlockEntityType.Builder.of(QuernBlockEntity::new, QUERN.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                QUERN_BE.get(), (quern, side) -> quern.access()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.WORKSHOPS) {
                e.accept(QUERN_ITEM);
                e.accept(MILL_RUNNER_ITEM);
            }
        });
    }
}
