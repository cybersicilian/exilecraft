package com.cybersicilian.exile_core.compat.voltaic;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Puts Voltaic machines on the pack's FE grid (#2889; Ian, 2026-12-08: "bring it into FE"). Nuclear Science's kept
 * machines run on Voltaic power (joules at a voltage) and register no FE capability, and Voltaic's own FE component is
 * opt-in, never added by them. {@link VoltaicFe} registers {@code Capabilities.EnergyStorage.BLOCK} for the blocks in
 * {@code #exile_core:fe_bridged}; {@link VoltaicActivity} lets a Voltaic washer (the fallout scrubber) wash land
 * contamination only while it runs. Names no Voltaic class itself, so it loads without the mod.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class VoltaicCompat {
    private VoltaicCompat() {}

    /** Lowest, so the owning mods have registered their own capabilities first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void capabilities(RegisterCapabilitiesEvent e) {
        if (!ModList.get().isLoaded("voltaic")) return;
        VoltaicFe.register(e);
    }

    /** A Voltaic washer machine washes its chunk only while running (#2889). */
    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (!ModList.get().isLoaded("voltaic")) return;
        e.enqueueWork(VoltaicActivity::register);
    }
}
