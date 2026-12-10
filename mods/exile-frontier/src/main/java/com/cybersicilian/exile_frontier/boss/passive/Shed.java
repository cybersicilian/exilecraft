package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * A look-only passive: every {@code period} ticks the boss sheds {@code count} of its own particles (moss sloughing off
 * its back, wax off the hive, regolith dust, honey from the dome), from its body, its feet, the top of it, or as a ring
 * on the ground round it, with a sound if it has one. It changes nothing and hurts nobody: it is how a boss is seen
 * going about its life (docs/bosses/wreck-and-passives.md, rule 1). Built with {@link #of} and narrowed with
 * {@link #from}, {@link #moving} and {@link #sound}, each a copy.
 */
public final class Shed implements Passive {
    /** Where the particles come from. */
    public enum From {
        /** Round its body, at half its height. */
        BODY,
        /** Low round its feet. */
        FEET,
        /** Off its top, falling (drips). */
        TOP,
        /** A ring on the ground, {@code radius} out (a toll's shiver). */
        RING
    }

    private final ParticleOptions particle;
    private final int period;
    private final int count;
    private final From from;
    private final double radius;
    private final boolean moving;
    private final @Nullable SoundEvent sound;
    private final float volume;

    private Shed(ParticleOptions particle, int period, int count, From from, double radius, boolean moving,
            @Nullable SoundEvent sound, float volume) {
        this.particle = particle;
        this.period = Math.max(1, period);
        this.count = count;
        this.from = from;
        this.radius = radius;
        this.moving = moving;
        this.sound = sound;
        this.volume = volume;
    }

    /** {@code count} of {@code particle} round its body every {@code period} ticks. */
    public static Shed of(ParticleOptions particle, int period, int count) {
        return new Shed(particle, period, count, From.BODY, 0.0, false, null, 1.0F);
    }

    /** From {@code from} instead; {@code radius} is the ring's (ignored by the others). */
    public Shed from(From where, double ringRadius) {
        return new Shed(particle, period, count, where, ringRadius, moving, sound, volume);
    }

    /** Only while it walks. */
    public Shed moving() {
        return new Shed(particle, period, count, from, radius, true, sound, volume);
    }

    /** With {@code event} at {@code loudness} each time it sheds. */
    public Shed sound(SoundEvent event, float loudness) {
        return new Shed(particle, period, count, from, radius, moving, event, loudness);
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        if (boss.tickCount % period != 0) return;
        if (moving && boss.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4) return;
        double x = boss.getX(), y = boss.getY(), z = boss.getZ();
        double w = boss.getBbWidth(), h = boss.getBbHeight();
        switch (from) {
            case BODY -> level.sendParticles(particle, x, y + h * 0.5, z, count, w * 0.4, h * 0.3, w * 0.4, 0.02);
            case FEET -> level.sendParticles(particle, x, y + 0.1, z, count, w * 0.5, 0.05, w * 0.5, 0.01);
            case TOP -> level.sendParticles(particle, x, y + h, z, count, w * 0.4, 0.05, w * 0.4, 0.0);
            case RING -> {
                for (int i = 0; i < count; i++) {
                    double a = Mth.TWO_PI * i / count;
                    level.sendParticles(particle, x + Math.cos(a) * radius, y + 0.1, z + Math.sin(a) * radius,
                            1, 0.05, 0.0, 0.05, 0.01);
                }
            }
        }
        if (sound != null) boss.playSound(sound, volume, 0.9F + boss.getRandom().nextFloat() * 0.2F);
    }

    /** A puff of {@code count} {@code particle}s on the cell {@code at} (a footfall's dust): for {@link Wake} steps. */
    public static void puff(ServerLevel level, ParticleOptions particle, BlockPos at, int count) {
        level.sendParticles(particle, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, count, 0.3, 0.05, 0.3, 0.01);
    }
}
