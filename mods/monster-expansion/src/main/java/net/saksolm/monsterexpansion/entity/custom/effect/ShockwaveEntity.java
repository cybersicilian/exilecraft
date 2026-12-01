package net.saksolm.monsterexpansion.entity.custom.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class ShockwaveEntity extends Entity {
   private static final EntityDataAccessor<Float> DATA_MAX_RADIUS = SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Integer> DATA_LIFETIME = SynchedEntityData.defineId(ShockwaveEntity.class, EntityDataSerializers.INT);
   private LivingEntity owner;
   private float damage;
   private final List<UUID> alreadyHitEntities = new ArrayList<>();

   public ShockwaveEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public ShockwaveEntity(Level pLevel, Vec3 position, LivingEntity owner, float maxRadius, float damage, int lifetime) {
      this((EntityType<?>)ModEntities.SHOCKWAVE.get(), pLevel);
      this.setPos(position);
      this.owner = owner;
      this.setMaxRadius(maxRadius);
      this.damage = damage;
      this.setLifetime(lifetime);
   }

   protected void defineSynchedData() {
      this.entityData.define(DATA_RADIUS, 0.0F);
      this.entityData.define(DATA_MAX_RADIUS, 15.0F);
      this.entityData.define(DATA_LIFETIME, 40);
   }

   public void tick() {
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount >= this.getLifetime()) {
            this.discard();
         } else {
            float oldRadius = this.getRadius();
            float newRadius = (float)this.tickCount / (float)this.getLifetime() * this.getMaxRadius();
            this.setRadius(newRadius);
            if (this.damage > 0.0F) {
               AABB searchBox = this.getBoundingBox().inflate((double)newRadius);

               for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, searchBox)) {
                  if (target != this.owner && !this.alreadyHitEntities.contains(target.getUUID())) {
                     LivingEntity var8 = this.owner;
                     if (var8 instanceof KobekoEntity) {
                        KobekoEntity kobeko = (KobekoEntity)var8;
                        if (target == kobeko.getOwner()) {
                           continue;
                        }
                     }

                     double distanceToTarget = (double)this.distanceTo(target);
                     if (distanceToTarget <= (double)newRadius && distanceToTarget > (double)oldRadius) {
                        target.hurt(this.damageSources().mobAttack(this.owner), this.damage);
                        Vec3 knockback = target.position().subtract(this.position()).normalize().add(0.0, 0.5, 0.0).normalize().scale(1.2);
                        target.setDeltaMovement(target.getDeltaMovement().add(knockback));
                        this.alreadyHitEntities.add(target.getUUID());
                     }
                  }
               }
            }
         }
      }
   }

   public float getMaxRadius() {
      return (Float)this.entityData.get(DATA_MAX_RADIUS);
   }

   public void setMaxRadius(float radius) {
      this.entityData.set(DATA_MAX_RADIUS, radius);
   }

   public float getRadius() {
      return (Float)this.entityData.get(DATA_RADIUS);
   }

   public void setRadius(float radius) {
      this.entityData.set(DATA_RADIUS, radius);
   }

   public int getLifetime() {
      return (Integer)this.entityData.get(DATA_LIFETIME);
   }

   public void setLifetime(int lifetime) {
      this.entityData.set(DATA_LIFETIME, lifetime);
   }

   public AABB getBoundingBoxForCulling() {
      return this.getBoundingBox().inflate((double)this.getMaxRadius() + 2.0);
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
      this.damage = pCompound.getFloat("Damage");
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
      pCompound.putFloat("Damage", this.damage);
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
