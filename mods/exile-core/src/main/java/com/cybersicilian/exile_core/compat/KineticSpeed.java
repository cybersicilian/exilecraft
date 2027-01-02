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

    /** At the actual remote face. Read the unloaded speed to declare load, then settle with
     * the network speed. A neighbouring gear showing its rim is not a shaft. */
    public static float shaft(Level level, BlockPos pos, net.minecraft.core.Direction toward, boolean loaded) {
        return CREATE && level.isLoaded(pos) && level.shouldTickBlocksAt(pos) ? Create.shaft(level,pos,toward,loaded) : 0;
    }

    /** Replace only this receiver's contribution when quoting a new load.
     * Other receivers on the same network keep their existing claims. */
    public static int spareStress(Level level, BlockPos shaft, BlockPos source, int rpm) {
        if (!CREATE || rpm <= 0 || !level.isLoaded(shaft)) return 0;
        return Create.spareStress(level, shaft, source, rpm);
    }

    private static final class Create {
        static int spareStress(Level level, BlockPos shaft, BlockPos source, int rpm) {
            if (!(level.getBlockEntity(shaft) instanceof KineticBlockEntity k) || !k.hasNetwork()) return 0;
            var network = k.getOrCreateNetwork();
            float own = FormedStress.claim(level, shaft, source) * rpm;
            return Math.max(0, (int) Math.floor(network.calculateCapacity() - network.calculateStress() + own));
        }

        static float shaft(Level level, BlockPos pos, net.minecraft.core.Direction toward, boolean loaded) {
            var state=level.getBlockState(pos);
            if (!(state.getBlock() instanceof com.simibubi.create.content.kinetics.base.IRotate drive)
                    || !drive.hasShaftTowards(level,pos,state,toward)
                    || !(level.getBlockEntity(pos) instanceof KineticBlockEntity k) || !k.hasNetwork()) return 0;
            if (!loaded) return k.getTheoreticalSpeed();
            float bill=FormedStress.at(level,pos);
            if (bill<=0 || k.isOverStressed() || k.getOrCreateNetwork().members.getOrDefault(k,0f)<bill) return 0;
            return k.getSpeed();
        }

        static float speed(@Nullable BlockEntity be) {
            return be instanceof KineticBlockEntity k ? Math.abs(k.getSpeed()) : 0f;
        }
    }
}
