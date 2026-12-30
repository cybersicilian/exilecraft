package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.cue.Cue;
import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The keg's temperature as a glance (#2561): the one thing Brewin' and Chewin's keg screen showed that the keg used by
 * hand did not. The keg reads its warmth from the blocks around it, 1 (frigid) to 5 (hot), through its public
 * {@code getTemperature}; that is looked up by name, so Exile Core needs no compile dependency, and a keg that has no
 * such method shows nothing. The dial's share runs frigid (empty) to hot (full).
 */
public final class KegTemperature {
    private static final int COLDEST = 1, HOTTEST = 5;
    private static volatile @Nullable Method getter;
    private static volatile @Nullable Class<?> owner;

    private KegTemperature() {}

    /** Shows {@code player} the keg's warmth over it, when {@code keg} has one. */
    public static void glance(ServerPlayer player, @Nullable BlockEntity keg) {
        int t = of(keg);
        if (t < COLDEST) return;
        Cue.glance(player, keg.getBlockPos(), Cue.Gauge.HEAT, (t - COLDEST) / (double) (HOTTEST - COLDEST));
    }

    /** The keg's temperature step, or -1 when it can't be read. */
    public static int of(@Nullable BlockEntity keg) {
        if (keg == null) return -1;
        try {
            Method m = getter;
            if (m == null || owner != keg.getClass()) {
                m = keg.getClass().getMethod("getTemperature");
                if (m.getReturnType() != int.class) return -1;
                getter = m;
                owner = keg.getClass();
            }
            return (int) m.invoke(keg);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }
}
