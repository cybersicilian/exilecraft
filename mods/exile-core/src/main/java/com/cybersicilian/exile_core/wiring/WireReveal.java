package com.cybersicilian.exile_core.wiring;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/**
 * Wires show behind facades while you hold a wrench ({@code #c:tools/wrench}) or wear a wiring lens
 * ({@link WornReveal}). Server and client agree on the shape this way (a revealed facade can be aimed through); the
 * client also keeps the facades it has loaded, so its model can redraw them when the reveal turns on or off.
 */
public final class WireReveal {
    private static final Set<BlockPos> FACADES = ConcurrentHashMap.newKeySet();
    private static volatile boolean shown;

    private WireReveal() {}

    /** Whether {@code player} sees and aims at the wires behind facades. */
    public static boolean reveals(Player player) {
        return player.getMainHandItem().is(Wiring.WRENCHES) || player.getOffhandItem().is(Wiring.WRENCHES)
                || WornReveal.wearing(player);
    }

    /** The client's current answer for its own player (kept by the client tick). */
    public static boolean shown() { return shown; }

    public static void setShown(boolean now) { shown = now; }

    static void track(BlockPos pos, boolean facade) {
        if (facade) FACADES.add(pos.immutable());
        else FACADES.remove(pos);
    }

    static void untrack(BlockPos pos) { FACADES.remove(pos); }

    public static Set<BlockPos> facades() { return FACADES; }
}
