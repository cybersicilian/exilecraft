package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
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

/** The storehouse's blocks: the controller (with its block entity) and the rack, an addon that raises density. */
public final class StorehouseRegistry {
    private StorehouseRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<StorehouseControllerBlock> CONTROLLER = BLOCKS.registerBlock("storehouse_controller",
            StorehouseControllerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f)
                    .sound(SoundType.WOOD).ignitedByLava().noOcclusion());
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(CONTROLLER);
    public static final Supplier<BlockEntityType<StorehouseControllerBlockEntity>> CONTROLLER_BE = BLOCK_ENTITIES.register("storehouse_controller",
            () -> BlockEntityType.Builder.of(StorehouseControllerBlockEntity::new, CONTROLLER.get()).build(null));

    public static final DeferredBlock<Block> RACK = BLOCKS.registerSimpleBlock("storehouse_rack",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> RACK_ITEM = ITEMS.registerSimpleBlockItem(RACK);

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CONTROLLER_BE.get(), (be, side) -> be.frameSite().direct(be.counter())));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.STORAGE) {
                e.accept(CONTROLLER_ITEM);
                e.accept(RACK_ITEM);
            }
        });
    }
}
