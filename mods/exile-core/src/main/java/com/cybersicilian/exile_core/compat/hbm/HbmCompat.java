package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Wires the nuclear port's RBMK into the pack when mod {@code hbm} is loaded (#2525): the formed-machine behaviour for
 * its sized definitions ({@link HbmRbmk}), its upgrades ({@link HbmReactorUpgrades}) and its crew ({@link
 * HbmReactorCrew}), and a carried rod's dose by its burnup ({@link HbmRodDose}, #2821). Names no port class itself, so it loads without the port. Land contamination's sink is installed
 * with the field ({@code ContaminationRegistry}, #2524).
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class HbmCompat {
    private HbmCompat() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (!ModList.get().isLoaded("hbm")) return;
        e.enqueueWork(HbmCompat::install);
    }

    private static void install() {
        HbmRbmk.register();
        HbmReactorUpgrades.install();
        HbmReactorCrew.install();
        HbmRodDose.install();
        HbmStrikeGuard.install();   // claims stand in a crater (#3401)
        HbmWind.install();   // a crater's fallout plume runs downwind (#3401)
        HbmFlightPath.install();   // a strategic missile flies the globe's great circle (#2528)
    }
}
