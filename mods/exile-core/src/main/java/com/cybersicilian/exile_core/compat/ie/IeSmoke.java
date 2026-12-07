package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Immersive Engineering's furnaces smoke once per multiblock, not once per part (#945, #2490 M19). Every part of a
 * formed coke oven or blast furnace has a block entity (a coke oven has 27), and every part carries the same
 * {@code active} state, so a row on the block would count 27 times. Their rows (pollution/emitters_immersiveengineering.json,
 * generated from tools/pollution/emitters.csv) are {@code "working": true}, and this probe says only the master is at
 * work: the dummies count as idle. Registered only when IE is loaded, so its classes load only then.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class IeSmoke {
    private IeSmoke() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (ModList.get().isLoaded("immersiveengineering")) Probe.register();
    }

    /** Names IE's classes; loaded only when IE is. */
    private static final class Probe {
        static void register() {
            PollutionTable.workProbe(be -> be instanceof IMultiblockBE<?>, be -> be instanceof MultiblockBlockEntityMaster<?>);
        }
    }
}
