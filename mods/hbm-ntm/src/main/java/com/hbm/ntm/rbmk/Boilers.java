package com.hbm.ntm.rbmk;

import com.hbm.ntm.compat.create.CreateBoilers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * The boiler column's side of Create's boiler, reached only when Create is loaded ({@link CreateBoilers} names its
 * classes). Without Create a boiler column only carries heat.
 */
public final class Boilers {
    private static final boolean CREATE = ModList.get().isLoaded("create");

    private Boilers() {}

    public static void register() { if (CREATE) CreateBoilers.register(); }

    /** The tank above a boiler column is a Create boiler with water. */
    public static boolean wet(Level level, BlockPos tank) { return CREATE && CreateBoilers.wet(level, tank); }

    /** The column under {@code tank} changed its heater level. */
    public static void changed(Level level, BlockPos tank) { if (CREATE) CreateBoilers.changed(level, tank); }
}
