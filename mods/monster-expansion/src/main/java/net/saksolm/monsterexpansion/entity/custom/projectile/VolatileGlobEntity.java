package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.Mth;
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
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class VolatileGlobEntity extends ThrowableProjectile {
   public VolatileGlobEntity(EntityType<? extends VolatileGlobEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public VolatileGlobEntity(Level pLevel, LivingEntity pShooter) {
      super((EntityType)ModEntities.VOLATILE_GLOB.get(), pShooter, pLevel);
   }

   public void tick() {
      super.tick();
      if (this.level().isClientSide) {
         ColorParticleOptions options = new ColorParticleOptions(
            (ParticleType<ColorParticleOptions>)ModParticles.VOLATILE_GLOB.get(), 1.0F, 1.0F, 1.0F, 0.5F, -1
         );
         this.level().addParticle(options, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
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
         IceSpikeMarkerEntity marker = new IceSpikeMarkerEntity(this.level(), hitPos, yaw, (LivingEntity)this.getOwner());
         this.level().addFreshEntity(marker);
         this.discard();
      }
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
   }

   protected double getDefaultGravity() {
      return 0.03;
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
