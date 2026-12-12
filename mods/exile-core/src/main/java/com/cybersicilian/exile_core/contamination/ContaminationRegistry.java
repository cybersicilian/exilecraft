package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Land contamination as a world system (#2524, docs/plans/hbm-port.md § 2.2), beside pollution: the chunk field
 * ({@link ContaminationData}), the verbs ({@link LandContamination}) and their events. {@code PollutionRegistry} calls
 * {@link #init} once. When the nuclear port (mod id {@code hbm}) is loaded, its {@code ContaminationSink} is answered
 * from here, so meltdowns, spills and fallout land in this field (the licence boundary: the port never imports Core).
 */
public final class ContaminationRegistry {
    private ContaminationRegistry() {}

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** What one item carries off a contaminated chunk, in contamination units: scraped soil, or food grown or grazed there (#2767). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> LOAD =
            COMPONENTS.registerComponentType("contamination", b -> b.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE));

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        HotHarvest.LOOT_MODIFIERS.register(modBus);
        IodineGuard.init();
        GrazeDose.TYPES.register(modBus);
        NeoForge.EVENT_BUS.register(new ContaminationEvents());
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ContaminationGameTest.class));
        if (ModList.get().isLoaded("hbm")) com.cybersicilian.exile_core.compat.hbm.HbmContamination.install();
    }
}
