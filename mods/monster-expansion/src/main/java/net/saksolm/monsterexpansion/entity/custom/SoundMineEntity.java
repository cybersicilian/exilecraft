package net.saksolm.monsterexpansion.entity.custom;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.ICombatData;

public class SoundMineEntity extends ThrowableProjectile {
   private static final float DETECT_RADIUS = 2.0F;
   private static final double FRICTION = 0.85;
   private static final int LIFETIME = 300;
   private static final float DETONATION_RADIUS = 5.0F;
   private static final float SMOKE_R = 0.8F;
   private static final float SMOKE_G = 0.8F;
   private static final float SMOKE_B = 0.8F;
   private static final float SMOKE_RADIUS = 0.4F;
   private static final int SMOKE_PER_TICK = 2;

   public SoundMineEntity(EntityType<? extends ThrowableProjectile> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.setNoGravity(true);
   }

   public SoundMineEntity(Level level, Vec3 position, LivingEntity owner) {
      this((EntityType<? extends ThrowableProjectile>)ModEntities.SOUND_MINE.get(), level);
      this.setPos(position.x, position.y, position.z);
      this.setOwner(owner);
   }

   @Nullable
   public LivingEntity getMineOwner() {
      return this.getOwner() instanceof LivingEntity le ? le : null;
   }

   protected void defineSynchedData() {
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
      super.readAdditionalSaveData(pCompound);
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
      super.addAdditionalSaveData(pCompound);
   }

   protected boolean canHitEntity(Entity pTarget) {
      return false;
   }

   protected void onHit(HitResult pResult) {
      if (!this.level().isClientSide && pResult.getType() == Type.BLOCK) {
         this.setDeltaMovement(Vec3.ZERO);
      }
   }

   public void tick() {
      Vec3 motionBeforeSuper = this.getDeltaMovement();
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount >= 300) {
            this.discard();
            return;
         }

         if (motionBeforeSuper.lengthSqr() > 1.0E-8) {
            this.setDeltaMovement(motionBeforeSuper.scale(0.85));
         }

         if (this.tickCount % 20 == 0) {
            this.level()
               .playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.SOUND_RIPPLE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
         }

         this.checkForDetonation();
      } else {
         if (this.tickCount % 80 == 1) {
            this.level()
               .addParticle(
                  (ParticleOptions)ModParticles.SOUND_MINE_SPHERE.get(), this.getX(), this.getY(), this.getZ(), (double)this.getId(), 0.0, 0.0
               );
         }

         if (this.tickCount % 20 == 0) {
            this.level().addParticle((ParticleOptions)ModParticles.SOUND_RIPPLE.get(), this.getX(), this.getY() + 0.25, this.getZ(), 0.0, 0.0, 0.0);
         }
      }
   }

   private void checkForDetonation() {
      if (this.tickCount >= 20) {
         LivingEntity mineOwner = this.getMineOwner();
         AABB detectionBox = this.getBoundingBox().inflate(2.0);
         List<LivingEntity> nearby = this.level().getEntitiesOfClass(LivingEntity.class, detectionBox, e -> e != mineOwner && !e.isRemoved());
         if (!nearby.isEmpty()) {
            this.detonate();
         }
      }
   }

   private void detonate() {
      LivingEntity mineOwner = this.getMineOwner();
      DamageSource source = mineOwner != null ? this.level().damageSources().mobAttack(mineOwner) : this.level().damageSources().magic();
      ((ICombatData)source).setCombatData(DamageTypes.WeaponType.BLUNT, DamageTypes.ElementType.NONE, 0.0F);
      AABB damageBox = this.getBoundingBox().inflate(5.0);
      this.level()
         .getEntitiesOfClass(LivingEntity.class, damageBox, e -> e != mineOwner && !e.isRemoved() && e.distanceToSqr(this) <= 25.0)
         .forEach(e -> e.hurt(source, 15.0F));
      ShockwaveEntity shockwave = new ShockwaveEntity(this.level(), this.position(), mineOwner, 5.0F, 0.0F, 10);
      shockwave.setYRot(0.0F);
      shockwave.setXRot(180.0F);
      this.level().addFreshEntity(shockwave);
      ModNetwork.sendToClientsTracking(new ScreenShakePacket(15, 5.0F, ShakeEasing.IMPACT), this);
      this.level().broadcastEntityEvent(this, (byte)1);
      this.discard();
   }

   public void handleEntityEvent(byte pId) {
      if (pId == 1 && this.level().isClientSide) {
         this.level().addParticle((ParticleOptions)ModParticles.SHOCKWAVE.get(), this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
         this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.NEUTRAL, 1.5F, 0.8F, false);
      }

      super.handleEntityEvent(pId);
   }

   private void spawnSmokeParticles() {
      ColorParticleOptions options = new ColorParticleOptions((ParticleType<ColorParticleOptions>)ModParticles.SMOKE.get(), 0.8F, 0.8F, 0.8F, 0.25F, -1);

      for (int i = 0; i < 2; i++) {
         double theta = this.random.nextDouble() * Math.PI * 2.0;
         double phi = Math.acos(1.0 - 2.0 * this.random.nextDouble());
         double ox = 0.4F * Math.sin(phi) * Math.cos(theta);
         double oy = 0.4F * Math.cos(phi);
         double oz = 0.4F * Math.sin(phi) * Math.sin(theta);
         this.level().addParticle(options, this.getX() + ox, this.getY() + oy, this.getZ() + oz, 0.0, 0.0, 0.0);
      }
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
