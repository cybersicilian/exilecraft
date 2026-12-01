package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.NotNull;

public abstract class AbstractTailEntity extends Entity {
   protected int health = 25;
   protected int invulnerabilityTicks = 20;

   public AbstractTailEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public AbstractTailEntity(EntityType<?> pEntityType, Level pLevel, double x, double y, double z, float yRot) {
      this(pEntityType, pLevel);
      this.setPos(x, y, z);
      this.setYRot(yRot);
      this.yRotO = yRot;
   }

   public void tick() {
      super.tick();
      if (this.invulnerabilityTicks > 0) {
         this.invulnerabilityTicks--;
      }

      this.xRotO = this.getXRot();
      this.yRotO = this.getYRot();
      if (!this.onGround()) {
         this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.08, 0.0));
      }

      this.move(MoverType.SELF, this.getDeltaMovement());
      if (this.onGround()) {
         this.setDeltaMovement(this.getDeltaMovement().multiply(0.8, 1.0, 0.8));
      }
   }

   public boolean hurt(DamageSource pSource, float pAmount) {
      if (!this.level().isClientSide && !this.isRemoved() && this.invulnerabilityTicks <= 0) {
         this.health = (int)((float)this.health - pAmount);
         if (this.health <= 0) {
            this.dropLoot();
            this.discard();
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean isPickable() {
      return true;
   }

   protected abstract void dropLoot();

   protected void defineSynchedData() {
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
      this.health = pCompound.getInt("Health");
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
      pCompound.putInt("Health", this.health);
   }

   @NotNull
   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
