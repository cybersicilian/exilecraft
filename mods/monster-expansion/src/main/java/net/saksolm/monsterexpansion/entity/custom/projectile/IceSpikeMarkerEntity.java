package net.saksolm.monsterexpansion.entity.custom.projectile;

import java.util.List;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class IceSpikeMarkerEntity extends Entity {
   private int lifeTicks = 0;
   private LivingEntity owner;
   public AnimationState spawnAnimation = new AnimationState();

   public IceSpikeMarkerEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.noPhysics = true;
   }

   protected void defineSynchedData() {
   }

   public IceSpikeMarkerEntity(Level level, Vec3 position, float yaw, LivingEntity owner) {
      this((EntityType<?>)ModEntities.ICE_SPIKE_MARKER.get(), level);
      this.setPos(position);
      this.setYRot(yaw);
      this.owner = owner;
      this.yRotO = yaw;
   }

   public void tick() {
      super.tick();
      this.lifeTicks++;
      if (this.lifeTicks == 6) {
         this.level().broadcastEntityEvent(this, (byte)2);
      }

      if (!this.level().isClientSide && this.lifeTicks == 5) {
         this.dealDamage();
      }

      if (!this.level().isClientSide && this.lifeTicks > 40 + this.random.nextInt(10)) {
         this.level().broadcastEntityEvent(this, (byte)3);
         this.discard();
      }
   }

   public void onAddedToWorld() {
      super.onAddedToWorld();
      if (!this.spawnAnimation.isStarted()) {
         this.spawnAnimation.start(this.tickCount);
      }
   }

   public void dealDamage() {
      if (!this.level().isClientSide) {
         Vec3 center = this.position();
         AABB damageArea = new AABB(center.subtract(2.0, 0.0, 2.0), center.add(2.0, 2.5, 2.0));
         List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, damageArea);
         DamageSource damageSource = this.owner != null ? this.damageSources().mobAttack(this.owner) : this.damageSources().magic();

         for (LivingEntity target : targets) {
            if (target != this.owner) {
               if (this.owner instanceof AbstractLargeMonster<?, ?> largeMonster) {
                  AttackDefinition attackDefinition = new AttackDefinition.Builder()
                     .damage(1.5F)
                     .indirect()
                     .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
                     .addEffect(new MobEffectInstance((MobEffect)ModEffects.FROSTVEIN.get(), 400, 0, false, false, true), 0.5F)
                     .withElement(DamageTypes.ElementType.ICE)
                     .build();
                  largeMonster.applyDamageToTarget(target, attackDefinition);
               } else if (this.owner instanceof ServerPlayer player) {
                  target.hurt(damageSource, 30.0F);
               }
            }
         }
      }
   }

   public void handleEntityEvent(byte pId) {
      if (pId == 3) {
         int particleCount = 30;

         for (int i = 0; i < 30; i++) {
            double motionX = (this.random.nextDouble() - 0.5) * 0.3;
            double motionY = this.random.nextDouble() * 0.5;
            double motionZ = (this.random.nextDouble() - 0.5) * 0.3;
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1
            );
            this.level().addParticle(options, this.getX(), this.getY() + 0.5, this.getZ(), motionX, motionY, motionZ);
         }

         this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.GLASS_BREAK, this.getSoundSource(), 1.0F, 1.0F, false);
      } else if (pId == 2) {
         this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.GLASS_BREAK, this.getSoundSource(), 1.0F, 1.0F, false);
      } else {
         super.handleEntityEvent(pId);
      }
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
