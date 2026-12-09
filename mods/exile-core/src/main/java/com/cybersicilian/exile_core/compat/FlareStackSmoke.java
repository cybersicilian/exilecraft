package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import java.lang.reflect.Method;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * A flare stack burning off gas puts its smoke in the region's air (#2502, #16): Create: Advanced Electricity's flare
 * stack has a {@code "working": true} row in pollution/emitters_light_bulb_addon_create_crafts_and__addions.json
 * (generated from tools/pollution/emitters.csv), and this probe says it is at work only while its public
 * {@code getBurnRate()} is above zero; its block state doesn't say. Reached by name, so nothing loads without the mod
 * (checked against create_advanced_electricity-neoforge-1.21.1_1.0.10, {@code FlareStackBlockEntity}). If a later
 * build renames the method, the probe stands down and the row counts whenever the stack stands, as any working row
 * with no probe does.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class FlareStackSmoke {
    static final String MOD = "light_bulb_addon_create_crafts_and__addions";
    private static final String STACK = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.FlareStackBlockEntity";

    private FlareStackSmoke() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (!ModList.get().isLoaded(MOD)) return;
        try {
            Class<?> stack = Class.forName(STACK);
            Method rate = stack.getMethod("getBurnRate");
            PollutionTable.workProbe(stack::isInstance, be -> {
                try {
                    return rate.invoke(be) instanceof Float f && f > 0f;
                } catch (ReflectiveOperationException | RuntimeException broken) {
                    return true;
                }
            });
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            // another build: the row counts whenever the stack stands
        }
    }
}
