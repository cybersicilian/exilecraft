package com.cybersicilian.exile_core.compat.punchy;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Installs the Punchy! adapter behind {@code anim/Moves} at client setup, when Punchy! is loaded (docs/animation.md,
 * #2883). {@link PunchySink} is the only class that names {@code punchy.api}; it is not touched unless the mod is
 * present, so the jar runs without Punchy! and every {@code Moves} call stays a no-op. {@link MovesYield} reaches
 * Punchy! Moves by reflection, so it needs no check here.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PunchySetup {
    public static final String MODID = "punchy";

    private PunchySetup() {}

    @SubscribeEvent
    static void clientSetup(FMLClientSetupEvent e) {
        e.enqueueWork(MovesYield::install);   // Punchy! Moves steps aside for work beats (#2893); a no-op without it
        if (!ModList.get().isLoaded(MODID)) return;
        e.enqueueWork(PunchySink::install);
    }
}
