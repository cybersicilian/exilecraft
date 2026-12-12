package com.hbm.ntm.missile;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A strategic missile as players see it (#2528): it stands where its {@link Flight} is and trails smoke. It holds no
 * state of its own and is never saved; the flight goes on without it. Anything that hurts it shoots the flight down,
 * which is how Superb Warfare's CIWS meets it (the type is in {@code superbwarfare:destroyable_projectile}).
 */
public final class MissileEntity extends Entity implements ItemSupplier {
    private @Nullable UUID flight;

    public MissileEntity(EntityType<? extends MissileEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    void follow(UUID flight) { this.flight = flight; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {}

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            Flight f = flight == null ? null : Flights.of(level).byId(flight);
            if (f == null || f.intercepted) {
                discard();
                return;
            }
            long now = level.getGameTime();
            Vec3 at = f.at(now), heading = f.heading(now);
            setPos(at);
            setDeltaMovement(f.at(now + 1).subtract(at));
            setYRot((float) (Mth.atan2(heading.x, heading.z) * Mth.RAD_TO_DEG));
            setXRot((float) (Mth.atan2(heading.y, heading.horizontalDistance()) * Mth.RAD_TO_DEG));
        } else {
            Vec3 back = getDeltaMovement().normalize().scale(-1.5);
            level().addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, getX() + back.x, getY() + back.y, getZ() + back.z, 0, 0.02, 0);
            level().addParticle(ParticleTypes.FLAME, getX() + back.x * 0.6, getY() + back.y * 0.6, getZ() + back.z * 0.6, 0, 0, 0);
        }
    }

    @Override
    public boolean isPickable() { return true; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level() instanceof ServerLevel level && flight != null) {
            Flight f = Flights.of(level).byId(flight);
            if (f != null) Flights.of(level).intercept(level, f);
        }
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) { return d < Flights.DRAW_REACH * Flights.DRAW_REACH; }

    @Override
    public ItemStack getItem() { return new ItemStack(MissileRegistry.AIRFRAME.get()); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
