package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;

public class SoundSphereProjectile extends ThrowableProjectile {
   public SoundSphereProjectile(EntityType<? extends ThrowableProjectile> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.setNoGravity(true);
   }

   public SoundSphereProjectile(Level pLevel, LivingEntity pShooter) {
      super((EntityType)ModEntities.SOUND_SPHERE.get(), pShooter, pLevel);
      this.setNoGravity(true);
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
   }

   public void tick() {
      super.tick();
      if (this.level().isClientSide) {
         this.level().addParticle(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
      }

      if (!this.level().isClientSide && this.tickCount > 200) {
         this.level().broadcastEntityEvent(this, (byte)3);
         this.discard();
      }
   }

   protected void onHit(HitResult pResult) {
      super.onHit(pResult);
      if (!this.level().isClientSide) {
         double AOE_RADIUS = 5.0;
         float AOE_DAMAGE = 5.0F;
         if (pResult.getType() == Type.BLOCK) {
            LivingEntity explosionArea = (LivingEntity)this.getOwner();
         }

         AABB explosionArea = this.getBoundingBox().inflate(5.0);
         List<LivingEntity> nearbyEntities = this.level().getEntitiesOfClass(LivingEntity.class, explosionArea);
         LivingEntity owner = (LivingEntity)this.getOwner();

         for (LivingEntity entity : nearbyEntities) {
            if (entity != owner && (owner == null || !entity.isAlliedTo(owner)) && entity.distanceToSqr(this) < 25.0) {
               entity.hurt(this.damageSources().mobProjectile(this, owner), 5.0F);
            }
         }

         this.level().broadcastEntityEvent(this, (byte)3);
         this.discard();
      }
   }

   public void handleEntityEvent(byte pId) {
      if (pId == 3) {
         this.level().addParticle(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
         this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.SHULKER_BULLET_HIT, this.getSoundSource(), 1.0F, 1.0F, false);

         for (int i = 0; i < 5; i++) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
         }
      }
   }

   public void spawnShockwave(Vec3 spawnPos, float yaw, float pitch, float maxRadius, float damage, int lifetime, LivingEntity owner) {
      if (!this.level().isClientSide) {
         ShockwaveEntity shockwave = new ShockwaveEntity(this.level(), spawnPos, owner, maxRadius, damage, lifetime);
         shockwave.setYRot(yaw);
         shockwave.setXRot(pitch);
         this.level().addFreshEntity(shockwave);
      }
   }
}
