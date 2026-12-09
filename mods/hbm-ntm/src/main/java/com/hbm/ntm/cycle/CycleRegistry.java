package com.hbm.ntm.cycle;

import com.hbm.ntm.HbmNtm;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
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
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 4 (#2526): the back of the fuel cycle. PUREX ({@link Purex}), the waste drum ({@link WasteDrum}), the Chicago
 * Pile's channel ({@link Pile}), the RTG ({@link Rtg}); nuclear waste, irradiated uranium, plutonium-238 (the
 * outgasser's yield from neptunium), the RTG pellet and the pile's control rod.
 */
public final class CycleRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HbmNtm.MODID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HbmNtm.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    private static BlockBehaviour.Properties steel() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 30f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final DeferredBlock<Purex.PurexBlock> PUREX = block("purex", Purex.PurexBlock::new, steel());
    public static final DeferredBlock<WasteDrum.DrumBlock> WASTE_DRUM = block("waste_drum", WasteDrum.DrumBlock::new, steel());
    /** Drilled graphite: soft, black, and slow to burn through. */
    public static final DeferredBlock<Pile.ChannelBlock> PILE_CHANNEL = block("pile_channel", Pile.ChannelBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Rtg.RtgBlock> RTG = block("rtg", Rtg.RtgBlock::new, steel());

    /** What PUREX and the lab leave over: fission products in a can. Goes in a waste drum. */
    public static final DeferredItem<Item> NUCLEAR_WASTE = item(ITEMS.registerSimpleItem("nuclear_waste", new Item.Properties().stacksTo(16)));
    /** Natural uranium the pile has bred: about one atom in four hundred is plutonium-239 now. */
    public static final DeferredItem<Item> IRRADIATED_URANIUM = item(ITEMS.registerSimpleItem("irradiated_uranium", new Item.Properties().stacksTo(16)));
    /** Plutonium-238, irradiated out of neptunium-237 in the RBMK's outgasser: the RTG's heat source. */
    public static final DeferredItem<Item> PLUTONIUM_238 = item(ITEMS.registerSimpleItem("plutonium_238", new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Rtg.PelletItem> RTG_PELLET = item(ITEMS.registerItem("rtg_pellet", Rtg.PelletItem::new));
    /** A boron-steel rod that holds a pile's neutrons down. */
    public static final DeferredItem<Item> PILE_CONTROL_ROD = item(ITEMS.registerSimpleItem("pile_control_rod", new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> PELLET_MADE = COMPONENTS.registerComponentType("pellet_made",
            b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Purex.Entity>> PUREX_BE = BLOCK_ENTITIES.register("purex",
            () -> BlockEntityType.Builder.of(Purex.Entity::new, PUREX.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WasteDrum.Entity>> DRUM_BE = BLOCK_ENTITIES.register("waste_drum",
            () -> BlockEntityType.Builder.of(WasteDrum.Entity::new, WASTE_DRUM.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Pile.Entity>> PILE_BE = BLOCK_ENTITIES.register("pile_channel",
            () -> BlockEntityType.Builder.of(Pile.Entity::new, PILE_CHANNEL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Rtg.Entity>> RTG_BE = BLOCK_ENTITIES.register("rtg",
            () -> BlockEntityType.Builder.of(Rtg.Entity::new, RTG.get()).build(null));

    private CycleRegistry() {}

    private static <B extends Block> DeferredBlock<B> block(String id, Function<BlockBehaviour.Properties, B> make, BlockBehaviour.Properties props) {
        DeferredBlock<B> block = BLOCKS.registerBlock(id, make, props);
        TAB_ITEMS.add(ITEMS.registerSimpleBlockItem(id, block));
        return block;
    }

    private static <I extends Item> DeferredItem<I> item(DeferredItem<I> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(CycleRegistry::capabilities);
        modBus.addListener(CycleRegistry::tab);
    }

    /** PUREX and the drum take items through pipes and hoppers; PUREX draws FE and the RTG gives it. */
    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PUREX_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DRUM_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PUREX_BE.get(), (be, side) -> be.energy);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, RTG_BE.get(), (be, side) -> be.energy);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
