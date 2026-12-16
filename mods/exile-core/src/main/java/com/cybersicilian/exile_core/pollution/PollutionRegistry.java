package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Pollution and garbage as world systems (design bible: Finite world, Pollution and garbage; #16). Burning and
 * smelting add air pollution to the chunk, scrubbers take it out, polluted air slows crops, and Exile Commons reads
 * {@link ExileServices#pollution()} for village mood. Garbage and landfills are in {@code garbage}. ExileCore calls
 * {@link #init} once.
 */
public final class PollutionRegistry {
    private PollutionRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<ScrubberBlock> SCRUBBER = BLOCKS.registerBlock("scrubber", ScrubberBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> SCRUBBER_ITEM = ITEMS.registerSimpleBlockItem(SCRUBBER);
    public static final Supplier<BlockEntityType<ScrubberBlockEntity>> SCRUBBER_BE = BLOCK_ENTITIES.register("scrubber",
            () -> BlockEntityType.Builder.of(ScrubberBlockEntity::new, SCRUBBER.get()).build(null));

    public static void init(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, PollutionConfig.SPEC, "exile_core-pollution.toml");
        GarbageRegistry.init(modBus);
        AirMap.init(modBus); // air and charted nests for the atlas (#2105)
        com.cybersicilian.exile_core.contamination.ContaminationRegistry.init(modBus); // land contamination (#2524)

        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(SCRUBBER_ITEM);
        });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(PollutionGameTest.class);
            e.register(com.cybersicilian.exile_core.garbage.GarbageGameTest.class);
        });

        NeoForge.EVENT_BUS.register(new PollutionEvents());
        // The pack's one radar (Create Things and Misc's) also finds the nests (NestRadar, 2026-11-30).
        if (net.neoforged.fml.ModList.get().isLoaded(NestRadar.MODID)) NeoForge.EVENT_BUS.register(new NestRadar());
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(PollutionTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(AirMixes.INSTANCE));   // smoke's makeup (#977)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(GasAir.INSTANCE));   // vented and flared gas (#954)
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, SCRUBBER_BE.get(), (be, side) -> be.output());
            // a roast's sulphur dioxide piped in becomes acid (#795)
            e.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, SCRUBBER_BE.get(), (be, side) -> be.intake());
        });
        ExileServices.installPollution(PollutionService.INSTANCE);
    }
}
