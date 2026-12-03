package com.cybersicilian.exile_wilderness.world.sky;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/**
 * The foot of a fall in the Welkin's air ({@link Falls} in the world): whether it ends here, on the server
 * ({@code mixin/FallEndMixin}), and the mist it breathes, on the client ({@code mixin/FallMistMixin}).
 */
public final class FallFoot {
    private FallFoot() {
    }

    /** Server side: whether the falling fluid at {@code pos}, open air beneath it, ends here (spreads no further). */
    public static boolean ends(Level level, BlockPos pos, FluidState state) {
        if (level.isClientSide() || !at(level, pos, state)) {
            return false;
        }
        Falls f = SkyWiring.config().falls();
        if (pos.getY() <= f.floor()) {
            return true;
        }
        int above = 0;
        BlockPos.MutableBlockPos m = pos.mutable();
        while (above < f.maxDrop() && level.getFluidState(m.move(Direction.UP)).getType().isSame(state.getType())) {
            above++;
        }
        return f.ends(pos.getY(), above);
    }

    /** Client side: mist off the foot of a fall that ends in the air (from water's display tick). */
    public static void mist(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (!at(level, pos, state)) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble() * 0.5,
                    pos.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * 0.08, -0.01 - random.nextDouble() * 0.03,
                    (random.nextDouble() - 0.5) * 0.08);
        }
    }

    /** Falling fluid in the Welkin with nothing under it: the foot of a fall in the air. */
    private static boolean at(Level level, BlockPos pos, FluidState state) {
        return Welkin.is(level) && !state.isSource() && state.hasProperty(FlowingFluid.FALLING)
                && state.getValue(FlowingFluid.FALLING) && level.getBlockState(pos.below()).isAir();
    }
}
