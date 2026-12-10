package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.GasAir;
import java.lang.reflect.Method;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A flare stack burning off gas puts its smoke in the region's air by what it burns (#954, #2502): Create: Advanced
 * Electricity's flare stack is metered for {@link GasAir}, its public {@code getBurnRate()} (mB a tick, averaged over
 * half a second) and {@code currentFuel()} read each pollution step, so a stack's smoke follows the gas's {@code flared}
 * row and the flow, always less air than venting the same gas raw ({@code gases} in air_mixes.json). It replaced the
 * flat three-a-minute emitter row, which counted the same whether the stack burnt a trickle or a river. Reached by
 * name, so nothing loads without the mod (checked against create_advanced_electricity-neoforge-1.21.1_1.0.10,
 * {@code FlareStackBlockEntity}). If a later build renames either method, the meter stands down and says so in the log.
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
            Method fuel = stack.getMethod("currentFuel");
            GasAir.meter(stack::isInstance, be -> {
                try {
                    return fuel.invoke(be) instanceof FluidStack f ? f : FluidStack.EMPTY;
                } catch (ReflectiveOperationException | RuntimeException broken) {
                    return FluidStack.EMPTY;
                }
            }, be -> {
                try {
                    return rate.invoke(be) instanceof Float f ? f : 0;
                } catch (ReflectiveOperationException | RuntimeException broken) {
                    return 0;
                }
            });
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            ExileCore.LOGGER.warn("Exile Core: the flare stack has no burn rate to read ({}); its smoke is not counted", absent.getMessage());
        }
    }
}
