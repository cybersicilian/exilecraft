package com.cybersicilian.exile_core.part;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * How a wait looks from a client (#3571). The server counts a firing, a melt or a cooling down and tells clients only
 * when something changes; {@link #share} runs the count on from there, so what is drawn moves every frame with no packet
 * a tick. A block entity that waits calls {@link #heard} whenever it loads what the server sent. Client thread only.
 *
 * <p>Also the two signs every waiting block gives alike, from its {@code animateTick}: the smoke of a fire by how far
 * along it is ({@link #smoke}), and the gold twinkle that says it is done, come and take it ({@link #ready}).
 */
public final class Waits {
    private static final class Count {
        /** NaN until first asked for since the server's word. */
        float share = Float.NaN;
        double at;

        Count(double at) { this.at = at; }
    }

    private static final Map<BlockEntity, Count> COUNTS = new WeakHashMap<>();

    private Waits() {}

    /** The server's word on {@code be} just came: count on from it. Does nothing on a server. */
    public static void heard(BlockEntity be) {
        Level level = be.getLevel();
        if (level != null && level.isClientSide()) COUNTS.put(be, new Count(level.getGameTime()));
    }

    /**
     * How far along the wait is at {@code now}, 0 to 1. {@code told} and {@code left}: the share done and the ticks left
     * by the server's last word. {@code running}: whether it counts just now (its fire is lit, its damper open).
     */
    public static float share(BlockEntity be, float told, float left, boolean running, double now) {
        Count c = COUNTS.computeIfAbsent(be, b -> new Count(now));
        if (Float.isNaN(c.share)) c.share = told;
        double since = Math.max(0, now - c.at);
        c.at = Math.max(now, c.at);
        if (running) c.share = left <= 0 ? 1 : Math.min(1, c.share + (float) (since * (1 - told) / left));
        return c.share;
    }

    /** A puff from a closed fire {@code share} along: thick and white while the water goes off, grey, then next to none. */
    public static void smoke(Level level, double x, double y, double z, float share, RandomSource random) {
        if (random.nextFloat() > 1.15f - share) return;
        double drift = (random.nextDouble() - 0.5) * 0.01;
        if (share < 0.3f) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, y, z, drift, 0.05, drift);
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, drift, 0.06, drift);
        } else if (share < 0.75f) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, drift, 0.05, drift);
        } else {
            level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.02, 0);
        }
    }

    /** One gold twinkle over a thing that is done, within {@code spread} blocks of (x, z). */
    public static void ready(Level level, double x, double y, double z, double spread, RandomSource random) {
        level.addParticle(ParticleTypes.WAX_ON, x + Mth.nextDouble(random, -spread, spread), y, z + Mth.nextDouble(random, -spread, spread),
                0, 1.5, 0);
    }
}
