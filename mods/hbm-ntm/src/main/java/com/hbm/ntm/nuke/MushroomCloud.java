package com.hbm.ntm.nuke;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The mushroom cloud (#3400; NTM's {@code EntityNukeTorex} idea, plan § 2.2 "Clients"): one entity, no model, drawn
 * by the client as particles on a budget. A stem rises to two crater radii over the first quarter of its life, a cap
 * rolls out at the top, and a ground ring spreads at the base. The budget falls with the viewer's distance (a level of
 * detail), and past the entity's tracking range a client sees the flash and the sky tint the device sent ({@link NukeDevice}, {@link StrikeGlow}).
 * Not saved: a restart ends the cloud, not the crater.
 */
public final class MushroomCloud extends Entity {
    /** Ticks the cloud lasts: 40 s. */
    static final int LIFETIME = 800;
    /** Particles a tick at most, close up. */
    static final int BUDGET = 48;
    private static final EntityDataAccessor<Integer> RADIUS = SynchedEntityData.defineId(MushroomCloud.class, EntityDataSerializers.INT);

    public MushroomCloud(EntityType<? extends MushroomCloud> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    void setRadius(int r) { entityData.set(RADIUS, r); }

    int radius() { return Math.max(1, entityData.get(RADIUS)); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(RADIUS, 40); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (tickCount > LIFETIME) discard();
            return;
        }
        int n = budget();
        if (n > 0) puff(n);
    }

    /** Particles this tick: the full budget near, none past eight radii, thinning as the cloud fades. */
    private int budget() {
        Player viewer = level().getNearestPlayer(this, -1);
        if (viewer == null) return 0;
        double far = radius() * 8.0;
        double near = 1 - Math.sqrt(viewer.distanceToSqr(this)) / far;
        double fade = 1 - (double) tickCount / LIFETIME;
        return (int) (BUDGET * Mth.clamp(near, 0, 1) * Mth.clamp(fade * 1.5, 0, 1));
    }

    private void puff(int n) {
        RandomSource rnd = random;
        int r = radius();
        double grow = Mth.clamp(tickCount / (LIFETIME * 0.25), 0, 1);
        double top = 2 * r * grow;
        double cap = r * 0.8 * (0.4 + 0.6 * grow);
        for (int i = 0; i < n; i++) {
            double roll = rnd.nextDouble();
            double x, y, z;
            ParticleOptions kind;
            if (roll < 0.35) {   // stem
                double a = rnd.nextDouble() * Mth.TWO_PI, d = rnd.nextDouble() * r * 0.2;
                x = Math.cos(a) * d;
                z = Math.sin(a) * d;
                y = rnd.nextDouble() * top;
                kind = ParticleTypes.CAMPFIRE_SIGNAL_SMOKE;
            } else if (roll < 0.85) {   // cap: a flattened ball at the top
                double a = rnd.nextDouble() * Mth.TWO_PI, b = (rnd.nextDouble() - 0.5) * Math.PI;
                x = Math.cos(a) * Math.cos(b) * cap;
                z = Math.sin(a) * Math.cos(b) * cap;
                y = top + Math.sin(b) * cap * 0.5;
                kind = tickCount < 100 && rnd.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE;
            } else {   // ground ring
                double a = rnd.nextDouble() * Mth.TWO_PI, d = r * (0.5 + grow);
                x = Math.cos(a) * d;
                z = Math.sin(a) * d;
                y = 1;
                kind = ParticleTypes.CLOUD;
            }
            level().addAlwaysVisibleParticle(kind, true, getX() + x, getY() + y, getZ() + z, 0, 0.02, 0);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) { setRadius(tag.getInt("radius")); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) { tag.putInt("radius", radius()); }
}
