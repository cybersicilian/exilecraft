package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A field that changes the ground round the boss (its heat, its frost, its rot): every {@code period} ticks it tries
 * {@code tries} cells within {@code radius} of its feet, from a block above them to two below, and turns each by
 * {@code turn} (null leaves it be). Each change goes through the boss's {@code BossWreck}, so it mends with the rest,
 * and puffs the boss's own {@code puff} so the change is seen as it happens.
 */
public final class Scorch implements Passive {
    private final double radius;
    private final int period;
    private final int tries;
    private final Function<BlockState, BlockState> turn;
    private final ParticleOptions puff;

    public Scorch(double radius, int period, int tries, Function<BlockState, BlockState> turn,
            ParticleOptions puff) {
        this.radius = radius;
        this.period = period;
        this.tries = tries;
        this.turn = turn;
        this.puff = puff;
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        if (boss.tickCount % period != 0 || !boss.wreck().griefs(level)) return;
        RandomSource random = boss.getRandom();
        BlockPos feet = boss.blockPosition();
        for (int i = 0; i < tries; i++) {
            double a = random.nextDouble() * Mth.TWO_PI, r = Math.sqrt(random.nextDouble()) * radius;
            BlockPos p = feet.offset(Mth.floor(Math.cos(a) * r), random.nextInt(4) - 2, Mth.floor(Math.sin(a) * r));
            BlockState to = turn.apply(level.getBlockState(p));
            if (to != null && boss.wreck().alter(level, p, to)) {
                level.sendParticles(puff, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
            }
        }
    }
}
