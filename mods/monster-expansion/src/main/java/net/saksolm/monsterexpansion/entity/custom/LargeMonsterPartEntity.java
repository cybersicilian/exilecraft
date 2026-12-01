package net.saksolm.monsterexpansion.entity.custom;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.NotNull;

public abstract class LargeMonsterPartEntity<T extends AbstractLargeMonster> extends LivingEntity {
   public T parent;
   private boolean pushes;
   private float baseWidth = 1.0F;
   private float baseHeight = 1.0F;
   private static final EntityDataAccessor<Optional<UUID>> PARENT_UUID = SynchedEntityData.defineId(
      LargeMonsterPartEntity.class, EntityDataSerializers.OPTIONAL_UUID
   );
   private static final EntityDataAccessor<Float> DATA_WIDTH = SynchedEntityData.defineId(LargeMonsterPartEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> DATA_HEIGHT = SynchedEntityData.defineId(LargeMonsterPartEntity.class, EntityDataSerializers.FLOAT);

   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
      this.parent = null;
   }

   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> type, T parent, float width, float height) {
      super(type, parent.level());
      this.parent = parent;
      this.baseWidth = width;
      this.baseHeight = height;
      this.entityData.set(DATA_WIDTH, width);
      this.entityData.set(DATA_HEIGHT, height);
      this.entityData.set(PARENT_UUID, Optional.of(parent.getUUID()));
      this.refreshDimensions();
      this.setNoGravity(true);
      this.noPhysics = true;
      this.pushes = true;
   }

   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> type, T parent, float width, float height, boolean pushes) {
      super(type, parent.level());
      this.parent = parent;
      this.baseWidth = width;
      this.baseHeight = height;
      this.entityData.set(DATA_WIDTH, width);
      this.entityData.set(DATA_HEIGHT, height);
      this.entityData.set(PARENT_UUID, Optional.of(parent.getUUID()));
      this.refreshDimensions();
      this.setNoGravity(true);
      this.noPhysics = true;
      this.pushes = pushes;
   }

   public boolean hurt(@NotNull DamageSource pSource, float pAmount) {
      return this.parent != null && !this.isInvulnerableTo(pSource) && this.parent.onPartAttacked(this, pSource, pAmount);
   }

   public boolean isInvulnerableTo(DamageSource pSource) {
      return pSource == this.damageSources().inWall() || pSource == this.damageSources().cramming() || super.isInvulnerableTo(pSource);
   }

   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(DATA_WIDTH, 1.0F);
      this.entityData.define(DATA_HEIGHT, 1.0F);
      this.entityData.define(PARENT_UUID, Optional.empty());
   }

   public void onSyncedDataUpdated(EntityDataAccessor<?> pKey) {
      if (DATA_WIDTH.equals(pKey) || DATA_HEIGHT.equals(pKey)) {
         this.refreshDimensions();
      }

      super.onSyncedDataUpdated(pKey);
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
   }

   public void tick() {
      super.tick();
      if (this.tickCount > 10) {
         if (this.parent == null) {
            ((Optional)this.entityData.get(PARENT_UUID)).ifPresent(uuid -> {
               Entity parentEntity = this.level().getPlayerByUUID(uuid);
               if (parentEntity instanceof AbstractLargeMonster) {
                  this.parent = (T)parentEntity;
               }
            });
         }

         if ((this.parent == null || !this.parent.isAlive()) && !this.level().isClientSide) {
            this.discard();
         }
      }

      if (!this.level().isClientSide && this.parent != null) {
         this.collideWithEntities();
      }
   }

   protected void collideWithEntities() {
      for (Entity entity : this.level().getEntities(this, this.getBoundingBox())) {
         if (entity != this && entity != this.parent && !(entity instanceof LargeMonsterPartEntity) && entity.isPushable() && !entity.noPhysics) {
            this.pushEntityAwayFromParent(entity);
         }
      }
   }

   private void pushEntityAwayFromParent(Entity entity) {
      if (this.pushes) {
         double dx = entity.getX() - this.getX();
         double dz = entity.getZ() - this.getZ();
         double toParentX = this.parent.getX() - this.getX();
         double toParentZ = this.parent.getZ() - this.getZ();
         double dotProduct = dx * toParentX + dz * toParentZ;
         if (dotProduct > 0.0) {
            dx = entity.getX() - this.parent.getX();
            dz = entity.getZ() - this.parent.getZ();
         }

         double distSqr = dx * dx + dz * dz;
         if (distSqr > 0.001) {
            double dist = Math.sqrt(distSqr);
            dx /= dist;
            dz /= dist;
            double strength = 0.4;
            Vec3 parentVel = this.parent.getDeltaMovement();
            double newX = parentVel.x * 0.2 + dx * strength;
            double newY = entity.getDeltaMovement().y;
            double newZ = parentVel.z * 0.2 + dz * strength;
            entity.setDeltaMovement(newX, newY, newZ);
            entity.hasImpulse = true;
            if (entity instanceof ServerPlayer serverPlayer) {
               serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(entity));
            }
         }
      }
   }

   @NotNull
   public EntityDimensions getDimensions(@NotNull Pose pPose) {
      return EntityDimensions.scalable((Float)this.entityData.get(DATA_WIDTH), (Float)this.entityData.get(DATA_HEIGHT));
   }

   public void rescale(float scale) {
      this.entityData.set(DATA_WIDTH, this.baseWidth * scale);
      this.entityData.set(DATA_HEIGHT, this.baseHeight * scale);
   }

   public void aiStep() {
      if (this.lerpSteps > 0) {
         double d0 = this.getX() + (this.lerpX - this.getX()) / (double)this.lerpSteps;
         double d2 = this.getY() + (this.lerpY - this.getY()) / (double)this.lerpSteps;
         double d4 = this.getZ() + (this.lerpZ - this.getZ()) / (double)this.lerpSteps;
         double d6 = Mth.wrapDegrees(this.lerpYRot - (double)this.getYRot());
         this.setYRot(this.getYRot() + (float)d6 / (float)this.lerpSteps);
         this.setXRot(this.getXRot() + (float)(this.lerpXRot - (double)this.getXRot()) / (float)this.lerpSteps);
         this.lerpSteps--;
         this.setPos(d0, d2, d4);
         this.setRot(this.getYRot(), this.getXRot());
      }

      if (this.lerpHeadSteps > 0) {
         this.yHeadRot = this.yHeadRot + (float)Mth.wrapDegrees(this.lyHeadRot - (double)this.yHeadRot) / (float)this.lerpHeadSteps;
         this.lerpHeadSteps--;
      }
   }

   public boolean isPushable() {
      return false;
   }

   @NotNull
   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }

   public boolean is(@NotNull Entity pEntity) {
      return this == pEntity || this.parent == pEntity;
   }

   public boolean shouldBeSaved() {
      return false;
   }

   public boolean isPickable() {
      return true;
   }

   public boolean isAffectedByPotions() {
      return false;
   }

   public boolean canBeAffected(MobEffectInstance pEffectInstance) {
      return false;
   }

   public Iterable<ItemStack> getArmorSlots() {
      return Collections.emptyList();
   }

   public ItemStack getItemBySlot(EquipmentSlot pSlot) {
      return ItemStack.EMPTY;
   }

   public void setItemSlot(EquipmentSlot pSlot, ItemStack pStack) {
   }

   public HumanoidArm getMainArm() {
      return HumanoidArm.RIGHT;
   }

   public boolean canBreatheUnderwater() {
      return true;
   }
}
