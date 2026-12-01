package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.particles.ModParticles;

public class DistortionOrbProjectile extends ThrowableProjectile {
   public DistortionOrbProjectile(EntityType<? extends ThrowableProjectile> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.setNoGravity(true);
   }

   public DistortionOrbProjectile(Level pLevel, LivingEntity pShooter) {
      super((EntityType)ModEntities.DISTORTION_ORB.get(), pShooter, pLevel);
      this.setNoGravity(true);
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
   }

   public void tick() {
      super.tick();
      if (this.level().isClientSide && this.random.nextInt(2) == 0) {
         this.level().addParticle(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
      }

      if (!this.level().isClientSide && this.tickCount > 500) {
         this.level().broadcastEntityEvent(this, (byte)3);
         this.discard();
      }
   }

   protected void onHit(HitResult pResult) {
      super.onHit(pResult);
      if (!this.level().isClientSide) {
         double AOE_RADIUS = 6.0;
         float AOE_DAMAGE = 35.0F;
         if (pResult.getType() == Type.BLOCK) {
            LivingEntity owner = (LivingEntity)this.getOwner();
            this.spawnShockwave(this.position(), 180.0F, 180.0F, 15.0F, 10.0F, 40, owner);
         }

         AABB explosionArea = this.getBoundingBox().inflate(6.0);
         List<LivingEntity> nearbyEntities = this.level().getEntitiesOfClass(LivingEntity.class, explosionArea);
         LivingEntity owner = (LivingEntity)this.getOwner();
         if (owner instanceof Player) {
            AOE_DAMAGE *= 0.5F;
         }

         for (LivingEntity entity : nearbyEntities) {
            if (entity != owner && (owner == null || !entity.isAlliedTo(owner)) && entity.distanceToSqr(this) < 36.0) {
               entity.hurt(this.damageSources().mobProjectile(this, owner), AOE_DAMAGE);
            }
         }

         this.level().broadcastEntityEvent(this, (byte)3);
         this.discard();
      }
   }

   public void handleEntityEvent(byte pId) {
      if (pId == 3) {
         this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_EXPLODE.value(), this.getSoundSource(), 1.5F, 0.8F, false);
         this.level().addParticle((ParticleOptions)ModParticles.SHOCKWAVE.get(), this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
         this.level().addParticle(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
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

   public boolean canCollideWith(Entity pEntity) {
      if (pEntity == this.getOwner()) {
         return false;
      } else {
         if (pEntity instanceof LargeMonsterPartEntity<?> part && part.parent == this.getOwner()) {
            return false;
         }

         return super.canCollideWith(pEntity);
      }
   }
}
