package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Reads Create's working boilers for gear that draws their steam (the Steampunk prefab's gadgets, #3020): the heat of
 * the hottest boiler with a tank block within {@code reach} of a place, or 0. A boiler gives steam only while it has
 * heat and water ({@code BoilerData.activeHeat}, which Create caps by both). Other mods call this, never Create's
 * classes, so they need no Create on their compile classpath; without Create it reads 0.
 */
public final class BoilerSteam {
    private BoilerSteam() {
    }

    /** The active heat (Create's levels, 0 to 18) of the hottest working boiler within {@code reach} of {@code at}. */
    public static int heatNear(Level level, BlockPos at, int reach) {
        return ModList.get().isLoaded("create") ? Create.heatNear(level, at, reach) : 0;
    }

    /** Holds the Create class references, so they load only when Create is present. */
    private static final class Create {
        static int heatNear(Level level, BlockPos at, int reach) {
            int best = 0;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -reach, -reach), at.offset(reach, reach, reach))) {
                if (!(level.getBlockEntity(p) instanceof FluidTankBlockEntity tank)) continue;
                FluidTankBlockEntity controller = tank.getControllerBE();
                if (controller != null) best = Math.max(best, controller.boiler.activeHeat);
            }
            return best;
        }
    }
}
