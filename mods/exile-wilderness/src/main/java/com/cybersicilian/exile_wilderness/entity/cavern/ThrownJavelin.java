package com.cybersicilian.exile_wilderness.entity.cavern;

import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Bronze-tipped javelin hurled by a {@link Hoplite}. */
public class ThrownJavelin extends ThrowableProjectile {
    private float damage = 7.0F;

    public ThrownJavelin(EntityType<? extends ThrownJavelin> type, Level level) {
        super(type, level);
    }

    public ThrownJavelin(Level level, LivingEntity shooter, float damage) {
        super(WildEntities.THROWN_JAVELIN.get(), shooter, level);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 dm = getDeltaMovement();
        if (dm.lengthSqr() > 1.0E-4) {
            double horiz = Math.sqrt(dm.x * dm.x + dm.z * dm.z);
            setYRot((float) (Math.toDegrees(Math.atan2(dm.x, dm.z))));
            setXRot((float) (Math.toDegrees(Math.atan2(dm.y, horiz))));
        }
        if (level().isClientSide && tickCount % 2 == 0) {
            level().addParticle(ParticleTypes.CRIT, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0.035;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        Entity owner = getOwner();
        if (target != owner && !(target instanceof Hoplite)) {
            target.hurt(damageSources().thrown(this, owner != null ? owner : this), damage);
            playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.15F);
        }
        if (!level().isClientSide) {
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        playSound(SoundEvents.TRIDENT_HIT_GROUND, 0.9F, 1.2F);
        if (!level().isClientSide) {
            discard();
        }
    }
}
