package com.hbm.ntm.laser;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 8 (#2530): laser-grid machines ({@link Silex} and {@link Icf}) and the D-T fusion pellet. Both blocks sit in
 * {@code #oritech:laser_powered} and register sinks onto Oritech's {@code BeamSinks} during common setup.
 */
public final class LaserRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HbmNtm.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    private static BlockBehaviour.Properties chamber() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6f, 40f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final DeferredBlock<Silex.SilexBlock> SILEX = block("silex", Silex.SilexBlock::new, chamber());
    public static final DeferredBlock<Icf.IcfBlock> ICF = block("icf", Icf.IcfBlock::new, chamber());

    /** Deuterium-tritium target pellet crushed by the ICF's laser pulse. */
    public static final DeferredItem<Item> DT_PELLET = item(ITEMS.registerSimpleItem("dt_pellet", new Item.Properties().stacksTo(64)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Silex.Entity>> SILEX_BE = BLOCK_ENTITIES.register("silex",
            () -> BlockEntityType.Builder.of(Silex.Entity::new, SILEX.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Icf.Entity>> ICF_BE = BLOCK_ENTITIES.register("icf",
            () -> BlockEntityType.Builder.of(Icf.Entity::new, ICF.get()).build(null));

    private LaserRegistry() {}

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
        modBus.addListener(LaserRegistry::capabilities);
        modBus.addListener(LaserRegistry::setup);
        modBus.addListener(LaserRegistry::tab);
    }

    private static void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            LaserBridge.register(SILEX.get(), Silex.Entity::acceptBeam);
            LaserBridge.register(ICF.get(), Icf.Entity::acceptBeam);
        });
    }

    /**
     * SILEX exposes fluids and tails (no EnergyStorage so lasers hit BeamSinks); ICF exposes EnergyStorage on non-null
     * faces only (extract-only FE out to wires, null on side==null so Oritech's Enderic Laser hits BeamSinks).
     */
    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SILEX_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SILEX_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ICF_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ICF_BE.get(), (be, side) -> be.deuteriumHandler);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ICF_BE.get(), (be, side) -> side == null ? null : be.energy);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
