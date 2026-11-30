package com.cybersicilian.exile_core.compat.enderio;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.player.Player;

/**
 * Wires show behind facades while you hold a wrench or wear a wiring lens (design document, Wiring). The lens is
 * whatever Create counts as goggles: its own goggles on the head or in an accessory slot (Create's Curios hook, #918),
 * a helmet with goggles smithed on (Create Goggles), and anything else that adds a predicate through
 * {@code GogglesItem.addIsWearingPredicate}. Create is a soft dependency, reached by reflection; without it nothing is worn.
 */
public final class WornReveal {
    private static final String GOGGLES = "com.simibubi.create.content.equipment.goggles.GogglesItem";
    private static MethodHandle isWearing;
    private static boolean resolved;

    private WornReveal() {}

    /** True when the player wears something that reveals wires. */
    public static boolean wearing(Player player) {
        MethodHandle h = resolve();
        if (h == null) return false;
        try {
            return (boolean) h.invokeExact(player);
        } catch (Throwable t) {
            ExileCore.LOGGER.warn("Create's goggles check failed; worn wire reveal is off", t);
            isWearing = null;
            return false;
        }
    }

    private static synchronized MethodHandle resolve() {
        if (resolved) return isWearing;
        resolved = true;
        try {
            isWearing = MethodHandles.publicLookup().findStatic(Class.forName(GOGGLES), "isWearingGoggles",
                    MethodType.methodType(boolean.class, Player.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.info("Create's goggles are not as the wire reveal expects ({}); only a held wrench reveals wires", e.toString());
        }
        return isWearing;
    }
}
