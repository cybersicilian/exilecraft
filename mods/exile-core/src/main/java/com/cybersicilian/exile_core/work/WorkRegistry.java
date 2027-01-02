package com.cybersicilian.exile_core.work;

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
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Station work's blocks (docs/station-work.md): the Work Crate, its capability (hoppers and Create see the lid's
 * rules through {@link SidedInvWrapper}). ExileCore calls {@link #init}.
 */
public final class WorkRegistry {
    private WorkRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<WorkCrateBlock> WORK_CRATE = BLOCKS.registerBlock("work_crate", WorkCrateBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> WORK_CRATE_ITEM = ITEMS.registerSimpleBlockItem(WORK_CRATE);

    public static final Supplier<BlockEntityType<WorkCrateBlockEntity>> WORK_CRATE_BE = BLOCK_ENTITIES.register("work_crate",
            () -> BlockEntityType.Builder.of(WorkCrateBlockEntity::new, WORK_CRATE.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                WORK_CRATE_BE.get(), (crate, side) -> WorkCrates.sided(crate, new SidedInvWrapper(crate, side))));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.STORAGE) e.accept(WORK_CRATE_ITEM);
        });
    }
}
