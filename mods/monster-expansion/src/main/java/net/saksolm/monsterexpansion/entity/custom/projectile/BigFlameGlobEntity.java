package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class BigFlameGlobEntity extends ThrowableProjectile {
   public BigFlameGlobEntity(EntityType<? extends BigFlameGlobEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public BigFlameGlobEntity(Level pLevel, LivingEntity pShooter) {
      super((EntityType)ModEntities.BIG_FLAME_GLOB.get(), pShooter, pLevel);
   }

   public void tick() {
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount == 2) {
            double smuggledId = (double)this.getId();
            double smuggledLifetime = 100.0;
            GenericParticlePacket packet = new GenericParticlePacket(
               (ParticleOptions)ModParticles.BIG_FLAME_BALL.get(), this.position(), new Vec3(smuggledId, smuggledLifetime, 1.0), false
            );
            ModNetwork.sendToClientsTracking(packet, this);
         } else {
            float radius = 0.8F;
            GenericParticlePacket packet = null;

            for (int i = 0; i < 6; i++) {
               double offsetX = (this.random.nextDouble() - 0.5) * 2.0 * (double)radius;
               double offsetY = (this.random.nextDouble() - 0.5) * 2.0 * (double)radius;
               double offsetZ = (this.random.nextDouble() - 0.5) * 2.0 * (double)radius;
               packet = new GenericParticlePacket(
                  (ParticleOptions)ModParticles.FLAME_GLOB.get(), this.position().add(offsetX, 0.2 + offsetY, offsetZ), new Vec3(0.0, 0.0, 0.0), false
               );
               ModNetwork.sendToClientsTracking(packet, this);
            }
         }
      }
   }

   protected void onHit(HitResult pResult) {
      super.onHit(pResult);
      if (!this.level().isClientSide) {
         Vec3 hitPos = pResult.getLocation();
         if (pResult.getType() != Type.BLOCK) {
            Vec3 end = hitPos.add(0.0, -10.0, 0.0);
            BlockHitResult groundHit = this.level().clip(new ClipContext(hitPos, end, Block.COLLIDER, Fluid.NONE, this));
            if (groundHit.getType() != Type.BLOCK) {
               this.discard();
               return;
            }

            hitPos = groundHit.getLocation();
         }

         Vec3 direction = this.getDeltaMovement();
         float yaw = (float)(Mth.atan2(direction.x, direction.z) * 180.0F / (float)Math.PI);
         TarSlugMarkerEntity marker = new TarSlugMarkerEntity(this.level(), hitPos, yaw, (LivingEntity)this.getOwner());
         this.level().addFreshEntity(marker);
         this.level()
            .playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.IGNATHOS_FIREBALL_IMPACT.get(), this.getSoundSource(), 3.0F, 0.8F);
         if (this.getOwner() instanceof AbstractLargeMonster<?, ?> largeMonster) {
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(3.0F)
               .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
               .ignoreShield()
               .withElement(DamageTypes.ElementType.FIRE)
               .indirect()
               .addEffect(new MobEffectInstance(ModEffects.FLAREVEIN, 400, 0, false, false, true), 0.5F)
               .stun(35)
               .build();
            largeMonster.dealDamageInOrientedBox(hitPos, new Vec3(0.0, 0.0, 0.0), 8.0, 8.0, 8.0, attackDefinition);
         }

         double impactRadius = 2.5;

         for (int i = 0; i < 200; i++) {
            double spawnAngle = this.random.nextDouble() * Math.PI * 2.0;
            double spawnDist = this.random.nextDouble() * impactRadius;
            double spawnOffsetX = Math.cos(spawnAngle) * spawnDist;
            double spawnOffsetZ = Math.sin(spawnAngle) * spawnDist;
            Vec3 spawnPos = hitPos.add(spawnOffsetX, 0.1, spawnOffsetZ);
            double outwardSpeed = 0.15 + spawnDist / impactRadius * 0.4 + this.random.nextDouble() * 0.15;
            double velX = Math.cos(spawnAngle) * outwardSpeed;
            double velZ = Math.sin(spawnAngle) * outwardSpeed;
            double velY = 0.15 + this.random.nextDouble() * 0.35;
            GenericParticlePacket impactPacket = new GenericParticlePacket(
               (ParticleOptions)ModParticles.FLAME_GLOB.get(), spawnPos, new Vec3(velX, velY * 2.5, velZ), false
            );
            ModNetwork.sendToClientsTracking(impactPacket, this);
         }

         this.discard();
      }
   }

   protected boolean canHitEntity(Entity pTarget) {
      if (pTarget instanceof AbstractLargeMonster<?, ?> largeMonster && this.getOwner() == largeMonster) {
         return false;
      }

      if (pTarget instanceof LargeMonsterPartEntity<?> part && part.parent == this.getOwner()) {
         return false;
      }

      return super.canHitEntity(pTarget);
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
   }

   protected double getDefaultGravity() {
      return 0.05;
   }

   public boolean canCollideWith(Entity pEntity) {
      if (pEntity instanceof AbstractLargeMonster<?, ?> largeMonster && this.getOwner() == largeMonster) {
         return false;
      }

      if (pEntity instanceof LargeMonsterPartEntity<?> part && part.parent == this.getOwner()) {
         return false;
      }

      return super.canCollideWith(pEntity);
   }
}
