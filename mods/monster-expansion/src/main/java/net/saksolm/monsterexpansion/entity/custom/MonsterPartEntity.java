package net.saksolm.monsterexpansion.entity.custom;

import java.util.Collections;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.NotNull;

/**
 * One hitbox of a large mob's body: a weightless, unsaved living entity its parent moves every tick to a bone of its
 * posed model. A hit on it goes to the parent ({@link MonsterPartHost#hurtPart}); it pushes other entities out of
 * the body and is the parent for {@link #is}. Upstream's {@link LargeMonsterPartEntity}, lifted out so any
 * {@link Mob} that is a {@link MonsterPartHost} can own parts (added for the pack, {@code FORK.md}); the parent is
 * synced by entity id, so clients know it too.
 */
public abstract class MonsterPartEntity<T extends Mob & MonsterPartHost> extends LivingEntity {
   private static final EntityDataAccessor<Integer> PARENT_ID = SynchedEntityData.defineId(MonsterPartEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Float> DATA_WIDTH = SynchedEntityData.defineId(MonsterPartEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Float> DATA_HEIGHT = SynchedEntityData.defineId(MonsterPartEntity.class, EntityDataSerializers.FLOAT);
   public T parent;
   private boolean pushes;
   private float baseWidth = 1.0F;
   private float baseHeight = 1.0F;

   protected MonsterPartEntity(EntityType<? extends LivingEntity> type, Level level) {
      super(type, level);
      this.parent = null;
   }

   protected MonsterPartEntity(EntityType<? extends LivingEntity> type, T parent, float width, float height, boolean pushes) {
      super(type, parent.level());
      this.parent = parent;
      this.baseWidth = width;
      this.baseHeight = height;
      this.entityData.set(DATA_WIDTH, width);
      this.entityData.set(DATA_HEIGHT, height);
      this.entityData.set(PARENT_ID, parent.getId());
      this.refreshDimensions();
      this.setNoGravity(true);
      this.noPhysics = true;
      this.pushes = pushes;
   }

   /** Damage is the server's, as for any living entity: a client's own swing lands nothing here. */
   @Override
   public boolean hurt(@NotNull DamageSource source, float amount) {
      return !this.level().isClientSide && this.parent != null && !this.isInvulnerableTo(source) && this.parent.hurtPart(this, source, amount);
   }

   @Override
   public boolean isInvulnerableTo(DamageSource source) {
      return source == this.damageSources().inWall() || source == this.damageSources().cramming() || super.isInvulnerableTo(source);
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_WIDTH, 1.0F);
      builder.define(DATA_HEIGHT, 1.0F);
      builder.define(PARENT_ID, -1);
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
      if (DATA_WIDTH.equals(key) || DATA_HEIGHT.equals(key)) {
         this.refreshDimensions();
      }

      super.onSyncedDataUpdated(key);
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
   }

   @Override
   @SuppressWarnings("unchecked")
   public void tick() {
      super.tick();
      if (this.parent == null && this.level().getEntity(this.entityData.get(PARENT_ID)) instanceof MonsterPartHost host && host instanceof Mob) {
         this.parent = (T)host;
      }

      if (this.tickCount > 10 && (this.parent == null || !this.parent.isAlive()) && !this.level().isClientSide) {
         this.discard();
      }

      if (!this.level().isClientSide && this.parent != null) {
         this.collideWithEntities();
      }
   }

   protected void collideWithEntities() {
      for (Entity entity : this.level().getEntities(this, this.getBoundingBox())) {
         if (entity != this.parent && !(entity instanceof MonsterPartEntity) && entity.isPushable() && !entity.noPhysics) {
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
         if (dx * toParentX + dz * toParentZ > 0.0) {
            dx = entity.getX() - this.parent.getX();
            dz = entity.getZ() - this.parent.getZ();
         }

         double distSqr = dx * dx + dz * dz;
         if (distSqr > 0.001) {
            double dist = Math.sqrt(distSqr);
            Vec3 parentVel = this.parent.getDeltaMovement();
            entity.setDeltaMovement(parentVel.x * 0.2 + dx / dist * 0.4, entity.getDeltaMovement().y, parentVel.z * 0.2 + dz / dist * 0.4);
            entity.hasImpulse = true;
            if (entity instanceof ServerPlayer serverPlayer) {
               serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(entity));
            }
         }
      }
   }

   @NotNull
   @Override
   protected EntityDimensions getDefaultDimensions(@NotNull Pose pose) {
      return EntityDimensions.scalable(this.entityData.get(DATA_WIDTH), this.entityData.get(DATA_HEIGHT));
   }

   /** Sizes the hitbox: {@code scale} times the size it was made with. */
   public void rescale(float scale) {
      this.resize(this.baseWidth * scale, this.baseHeight * scale);
   }

   /** Sizes the hitbox outright, in blocks. */
   public void resize(float width, float height) {
      if (this.entityData.get(DATA_WIDTH) != width) {
         this.entityData.set(DATA_WIDTH, width);
      }

      if (this.entityData.get(DATA_HEIGHT) != height) {
         this.entityData.set(DATA_HEIGHT, height);
      }
   }

   @Override
   public void aiStep() {
      if (this.lerpSteps > 0) {
         double x = this.getX() + (this.lerpX - this.getX()) / (double)this.lerpSteps;
         double y = this.getY() + (this.lerpY - this.getY()) / (double)this.lerpSteps;
         double z = this.getZ() + (this.lerpZ - this.getZ()) / (double)this.lerpSteps;
         this.setYRot(this.getYRot() + (float)Mth.wrapDegrees(this.lerpYRot - (double)this.getYRot()) / (float)this.lerpSteps);
         this.setXRot(this.getXRot() + (float)(this.lerpXRot - (double)this.getXRot()) / (float)this.lerpSteps);
         this.lerpSteps--;
         this.setPos(x, y, z);
         this.setRot(this.getYRot(), this.getXRot());
      }

      if (this.lerpHeadSteps > 0) {
         this.yHeadRot = this.yHeadRot + (float)Mth.wrapDegrees(this.lerpYHeadRot - (double)this.yHeadRot) / (float)this.lerpHeadSteps;
         this.lerpHeadSteps--;
      }
   }

   @Override
   public boolean isPushable() {
      return false;
   }

   @Override
   public boolean is(@NotNull Entity entity) {
      return this == entity || this.parent == entity;
   }

   @Override
   public boolean shouldBeSaved() {
      return false;
   }

   @Override
   public boolean isPickable() {
      return true;
   }

   @Override
   public boolean isAffectedByPotions() {
      return false;
   }

   @Override
   public boolean canBeAffected(MobEffectInstance effect) {
      return false;
   }

   @Override
   public Iterable<ItemStack> getArmorSlots() {
      return Collections.emptyList();
   }

   @Override
   public ItemStack getItemBySlot(EquipmentSlot slot) {
      return ItemStack.EMPTY;
   }

   @Override
   public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
   }

   @Override
   public HumanoidArm getMainArm() {
      return HumanoidArm.RIGHT;
   }

   @Override
   public boolean canDrownInFluidType(FluidType type) {
      return false;
   }
}
