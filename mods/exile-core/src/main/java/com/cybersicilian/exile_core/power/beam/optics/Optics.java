package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonanceFluidHandler;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

public final class Optics {
    private Optics() {}

    enum Kind {
        REFRACTOR("laser_refractor"), COMBINER("laser_combiner"), LENS("thaumatic_lens"),
        INJECTOR("resonance_injector"), PULSER("laser_pulser");
        final String id;
        Kind(String id) { this.id = id; }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final EnumMap<Kind, DeferredBlock<OpticBlock>> DEVICES = new EnumMap<>(Kind.class);
    public static final DeferredBlock<TransparentBlock> SILVERED_GLASS = BLOCKS.registerBlock("silvered_glass",
            TransparentBlock::new, Block.Properties.ofFullCopy(Blocks.GLASS).strength(2));
    public static final DeferredBlock<TransparentBlock> RUNEGLASS = BLOCKS.registerBlock("runeglass",
            TransparentBlock::new, Block.Properties.ofFullCopy(Blocks.GLASS).strength(3));
    static final Supplier<BlockEntityType<OpticEntity>> TYPE = TYPES.register("laser_optic",
            () -> BlockEntityType.Builder.of(OpticEntity::new,
                    DEVICES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static void init(IEventBus bus) {
        ITEMS.registerSimpleBlockItem(SILVERED_GLASS);
        ITEMS.registerSimpleBlockItem(RUNEGLASS);
        for (Kind kind : Kind.values()) {
            var block = BLOCKS.register(kind.id, () -> new OpticBlock(kind));
            DEVICES.put(kind, block);
            ITEMS.register(kind.id, () -> new net.minecraft.world.item.BlockItem(block.get(), new Item.Properties().stacksTo(1)));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER)
                DEVICES.values().forEach(b -> e.accept(b.get()));
            if (e.getTabKey() == CreativeModeTabs.COLORED_BLOCKS) {
                e.accept(SILVERED_GLASS.get());
                e.accept(RUNEGLASS.get());
            }
        });
        bus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                TYPE.get(), (be, side) -> be.kind == Kind.INJECTOR ? new ResonanceFluidHandler(be) : null));
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(BeamRelay::hook));
        NeoForge.EVENT_BUS.addListener(BeamRouter::finish);
        NeoForge.EVENT_BUS.addListener(BeamRouter::unload);
        LensBench.init();
    }
}
