package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * How fast Create rotation turns a block, for any mod that reads a drive without compiling against Create (the formed
 * machines' shaft inputs, #2299). Zero without Create, off a kinetic block, or in an unloaded chunk. Create's classes
 * are named only in {@link Create}, which loads only when Create does.
 */
public final class KineticSpeed {
    private static final boolean CREATE = ModList.get().isLoaded(ExileCompat.CREATE);

    private KineticSpeed() {}

    /** The rotation speed at {@code pos} in RPM, unsigned. */
    public static float at(Level level, BlockPos pos) {
        return CREATE && level.isLoaded(pos) ? Create.speed(level.getBlockEntity(pos)) : 0f;
    }

    /** The fastest of several positions (a drive may reach a machine through any of them). */
    public static float fastest(Level level, BlockPos... at) {
        float best = 0f;
        for (BlockPos pos : at) best = Math.max(best, at(level, pos));
        return best;
    }

    private static final class Create {
        static float speed(@Nullable BlockEntity be) {
            return be instanceof KineticBlockEntity k ? Math.abs(k.getSpeed()) : 0f;
        }
    }
}
