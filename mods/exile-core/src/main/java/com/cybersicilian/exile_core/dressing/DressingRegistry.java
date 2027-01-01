package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import com.cybersicilian.exile_core.work.Workables;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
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
 * The ore ladder's dressing blocks below Create (docs/progression/processing-ladders.md, ore; #2336): the spalling stone
 * (hand, hammer), the rocker box (hand, water) and the crank stamp mill (crank). Create's crushing wheels and fan
 * washing are the rotation rung after them. ExileCore calls {@link #init}.
 */
public final class DressingRegistry {
    private DressingRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion();
    }

    public static final DeferredBlock<SpallingStoneBlock> SPALLING_STONE = BLOCKS.registerBlock("spalling_stone", SpallingStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5f, 6f).sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> SPALLING_STONE_ITEM = ITEMS.registerSimpleBlockItem(SPALLING_STONE);
    public static final DeferredBlock<RockerBoxBlock> ROCKER_BOX = BLOCKS.registerBlock("rocker_box", RockerBoxBlock::new, wood());
    public static final DeferredItem<BlockItem> ROCKER_BOX_ITEM = ITEMS.registerSimpleBlockItem(ROCKER_BOX);
    public static final DeferredBlock<CrankStampMillBlock> CRANK_STAMP_MILL =
            BLOCKS.registerBlock("crank_stamp_mill", CrankStampMillBlock::new, wood().strength(3.0f));
    public static final DeferredItem<BlockItem> CRANK_STAMP_MILL_ITEM = ITEMS.registerSimpleBlockItem(CRANK_STAMP_MILL);

    public static final Supplier<BlockEntityType<HandStationBlockEntity>> SPALLING_STONE_BE = HandStationBlockEntity.type(BLOCK_ENTITIES, SPALLING_STONE);
    public static final Supplier<BlockEntityType<HandStationBlockEntity>> ROCKER_BOX_BE = HandStationBlockEntity.type(BLOCK_ENTITIES, ROCKER_BOX);
    public static final Supplier<BlockEntityType<CrankStampMillBlockEntity>> CRANK_STAMP_MILL_BE = BLOCK_ENTITIES.register("crank_stamp_mill",
            () -> BlockEntityType.Builder.of(CrankStampMillBlockEntity::new, CRANK_STAMP_MILL.get()).build(null));

    public static void init(IEventBus modBus) {
        OreFlows.init();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        Workables.register(SPALLING_STONE, SpallingStoneBlock.WORK);
        Workables.register(ROCKER_BOX, RockerBoxBlock.WORK);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                CRANK_STAMP_MILL_BE.get(), (mill, side) -> mill.access()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(SPALLING_STONE_ITEM);
                e.accept(ROCKER_BOX_ITEM);
                e.accept(CRANK_STAMP_MILL_ITEM);
            }
        });
    }
}
