package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class TarSlugMarkerEntity extends Entity {
   private static final EntityDataAccessor<Integer> LIFE_TICKS = SynchedEntityData.defineId(TarSlugMarkerEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Integer> LIFE_SPAN = SynchedEntityData.defineId(TarSlugMarkerEntity.class, EntityDataSerializers.INT);
   public static final int FADE_DURATION = 20;
   private int lifeTicks = 0;
   private int lifeSpan = 60;
   private LivingEntity owner;
   public AnimationState spawnAnimation = new AnimationState();
   private static final float SMOKE_R = 0.2F;
   private static final float SMOKE_G = 0.2F;
   private static final float SMOKE_B = 0.2F;
   private static final float SMOKE_RADIUS = 1.2F;
   private static final int SMOKE_PER_TICK = 2;

   public TarSlugMarkerEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.noPhysics = true;
   }

   protected void defineSynchedData() {
      this.entityData.define(LIFE_TICKS, 0);
      this.entityData.define(LIFE_SPAN, 60);
   }

   public int getLifeTicks() {
      return (Integer)this.entityData.get(LIFE_TICKS);
   }

   public int getLifeSpan() {
      return (Integer)this.entityData.get(LIFE_SPAN);
   }

   public TarSlugMarkerEntity(Level level, Vec3 position, float yaw, LivingEntity owner) {
      this((EntityType<?>)ModEntities.TAR_SLUG_MARKER.get(), level);
      this.setPos(position);
      this.setYRot(yaw);
      this.owner = owner;
      this.yRotO = yaw;
      this.lifeSpan = 60 + this.random.nextInt(10);
      this.entityData.set(LIFE_SPAN, this.lifeSpan);
   }

   public void tick() {
      super.tick();
      this.lifeTicks++;
      this.entityData.set(LIFE_TICKS, this.lifeTicks);
      if (this.lifeTicks == 6) {
         this.level().broadcastEntityEvent(this, (byte)2);
      }

      if (this.level().isClientSide) {
         this.spawnSmokeParticles();
      } else if (this.lifeTicks <= this.lifeSpan - 20 && this.owner instanceof AbstractLargeMonster<?, ?> largeMonster) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.0F)
            .knockback(AbstractLargeMonster.KnockbackType.NONE, 0.0)
            .ignoreShield()
            .withElement(DamageTypes.ElementType.FIRE)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.FLAREVEIN.get(), 400, 0, false, false, true), 0.5F)
            .build();
         largeMonster.dealDamageInOrientedBox(this.position(), new Vec3(0.0, 0.0, 0.0), 4.0, 4.0, 4.0, attackDefinition);
      }

      if (!this.level().isClientSide && this.lifeTicks > this.lifeSpan + 20) {
         this.discard();
      }
   }

   private void spawnSmokeParticles() {
      if (this.lifeTicks <= this.lifeSpan) {
         ColorParticleOptions options = new ColorParticleOptions((ParticleType<ColorParticleOptions>)ModParticles.SMOKE.get(), 0.2F, 0.2F, 0.2F, 0.5F, -1);

         for (int i = 0; i < 2; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double r = this.random.nextDouble() * 1.2F;
            double ox = Math.cos(angle) * r;
            double oz = Math.sin(angle) * r;
            double oy = this.random.nextDouble() * 0.3;
            this.level().addParticle(options, this.getX() + ox, this.getY() + oy, this.getZ() + oz, 0.0, 0.0, 0.0);
         }
      }
   }

   public void onAddedToWorld() {
      super.onAddedToWorld();
      if (!this.spawnAnimation.isStarted()) {
         this.spawnAnimation.start(this.tickCount);
      }
   }

   public void handleEntityEvent(byte pId) {
      if (pId == 2 && !this.spawnAnimation.isStarted()) {
         this.spawnAnimation.start(this.tickCount);
      }

      super.handleEntityEvent(pId);
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
