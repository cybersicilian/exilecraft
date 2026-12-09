package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import java.lang.reflect.Field;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * An Endoflame burning fuel smokes like a kiln (#382, #2506): it is a finite-world fuel sink, so its burn adds air to
 * the chunk the way the kiln's hatch does. Its rows (pollution/emitters_botania.json, generated from
 * tools/pollution/emitters.csv) are {@code "working": true}, and this probe says an Endoflame is at work only while
 * its private {@code burnTime} is above zero; the flower has no block state that says so. Registered only when
 * Botania is loaded, so its classes load only then. If a later Botania renames the field, the probe stands down and
 * the rows count whenever the flower stands, as any working row with no probe does.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class EndoflameSmoke {
    private EndoflameSmoke() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (ModList.get().isLoaded(com.cybersicilian.exile_core.compat.ExileCompat.BOTANIA)) Probe.register();
    }

    /** Names Botania's classes; loaded only when Botania is. */
    private static final class Probe {
        static void register() {
            Field burnTime;
            try {
                burnTime = vazkii.botania.common.block.block_entity.flower.generating.EndoflameBlockEntity.class
                        .getDeclaredField("burnTime");
                burnTime.setAccessible(true);
            } catch (NoSuchFieldException | RuntimeException absent) {
                return;   // another Botania build: the rows count whenever the flower stands
            }
            Field field = burnTime;
            PollutionTable.workProbe(
                    be -> be instanceof vazkii.botania.common.block.block_entity.flower.generating.EndoflameBlockEntity,
                    be -> {
                        try {
                            return field.getInt(be) > 0;
                        } catch (IllegalAccessException broken) {
                            return true;
                        }
                    });
        }
    }
}
