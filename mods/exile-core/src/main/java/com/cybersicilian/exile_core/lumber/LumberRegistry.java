package com.cybersicilian.exile_core.lumber;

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
 * The wood ladder's blocks (docs/progression/processing-ladders.md): the sawhorse (hand rung) and the crank sawmill
 * (crank rung). The rung after them is Create's mechanical saw, and the one after that is tracked in the ladder doc.
 * ExileCore calls {@link #init}.
 */
public final class LumberRegistry {
    private LumberRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion();
    }

    public static final DeferredItem<net.minecraft.world.item.Item> FROE =
            ITEMS.registerSimpleItem("froe", new net.minecraft.world.item.Item.Properties().durability(192));
    public static final DeferredItem<net.minecraft.world.item.Item> WOOD_TAR =
            ITEMS.registerSimpleItem("wood_tar", new net.minecraft.world.item.Item.Properties());

    public static final DeferredBlock<SawhorseBlock> SAWHORSE = BLOCKS.registerBlock("sawhorse", SawhorseBlock::new, wood());
    public static final DeferredItem<BlockItem> SAWHORSE_ITEM = ITEMS.registerSimpleBlockItem(SAWHORSE);
    public static final DeferredBlock<CrankSawmillBlock> CRANK_SAWMILL =
            BLOCKS.registerBlock("crank_sawmill", CrankSawmillBlock::new, wood().strength(2.5f));
    public static final DeferredItem<BlockItem> CRANK_SAWMILL_ITEM = ITEMS.registerSimpleBlockItem(CRANK_SAWMILL);

    public static final Supplier<BlockEntityType<HandStationBlockEntity>> SAWHORSE_BE = HandStationBlockEntity.type(BLOCK_ENTITIES, SAWHORSE);
    public static final Supplier<BlockEntityType<CrankSawmillBlockEntity>> CRANK_SAWMILL_BE = BLOCK_ENTITIES.register("crank_sawmill",
            () -> BlockEntityType.Builder.of(CrankSawmillBlockEntity::new, CRANK_SAWMILL.get()).build(null));

    public static void init(IEventBus modBus) {
        CuredWood.init(modBus);
        Shelter.init(modBus);
        com.cybersicilian.exile_core.homecraft.Homecraft.init(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        Workables.register(SAWHORSE, SawhorseBlock.WORK);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                CRANK_SAWMILL_BE.get(), (mill, side) -> mill.access()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(SAWHORSE_ITEM);
                e.accept(CRANK_SAWMILL_ITEM);
            }
        });
    }
}
