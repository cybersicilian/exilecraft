package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import tictim.paraglider.wind.Wind;

/**
 * An encased fan lifts a glider only while it spins (DESIGN-CALLS updrafts point 3, #970). Paraglider's wind sources
 * match block states, and a fan's state is the same stopped or running, so {@code mixin/compat/paraglider} asks here
 * before a wind source raises an updraft: a kinetic block (any Create machine, the fans of Create Encased among them)
 * that is not turning raises none. Create is reached by reflection ({@code getSpeed()}), so Core needs no build
 * dependency on it; sources that are not kinetic (fire, heaters) are untouched. Paraglider only; loaded with it.
 */
public final class FanUpdrafts {
    /** Each block-entity class's {@code float getSpeed()}, or empty when it has none (not a kinetic block). */
    private static final ClassValue<Optional<Method>> SPEED = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method m = type.getMethod("getSpeed");
                return m.getReturnType() == float.class ? Optional.of(m) : Optional.empty();
            } catch (NoSuchMethodException e) {
                return Optional.empty();
            }
        }
    };

    private FanUpdrafts() {}

    /** True when the block at {@code pos} is a kinetic machine standing still: a stopped fan blows no wind. */
    public static boolean stilled(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        Optional<Method> speed = SPEED.get(be.getClass());
        if (speed.isEmpty()) return false;
        try {
            return (float) speed.get().invoke(be) == 0F;
        } catch (ReflectiveOperationException | ClassCastException e) {
            ExileCore.LOGGER.debug("No speed from {}: {}", be.getClass().getName(), e.toString());
            return false;
        }
    }

    /** Paraglider's own wind, apart so that {@link FanUpdrafts} loads without Paraglider (the GameTest asks it). */
    public static final class Probe {
        private Probe() {}

        /** Places Paraglider's wind round {@code near} now and reads the updraft over the block above {@code pos}. */
        public static double updraftAbove(Level level, BlockPos pos, Player near) {
            Wind wind = Wind.of(level);
            if (wind == null) return 0;
            wind.placeAround(near);
            return Wind.getWindAbove(level, new AABB(pos.above()).inflate(0.3, 0, 0.3));
        }
    }
}
