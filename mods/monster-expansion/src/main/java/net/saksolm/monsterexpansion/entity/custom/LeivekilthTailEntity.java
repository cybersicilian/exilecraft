package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.item.ModItems;

public class LeivekilthTailEntity extends AbstractTailEntity {
   public AnimationState fallAnimation = new AnimationState();
   public AnimationState flingAnimation = new AnimationState();

   public LeivekilthTailEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public LeivekilthTailEntity(Level pLevel, double x, double y, double z, float yRot) {
      super((EntityType<?>)ModEntities.LEIVEKILTH_TAIL.get(), pLevel, x, y, z, yRot);
   }

   @Override
   public void tick() {
      super.tick();
      if (this.onGround()) {
         this.flingAnimation.stop();
         if (!this.fallAnimation.isStarted()) {
            this.fallAnimation.start(this.tickCount);
         }
      }
   }

   @Override
   protected void dropLoot() {
      ItemStack tailLoot = new ItemStack((ItemLike)ModItems.LEIVEKILTH_TAIL.get());
      ItemEntity itemEntity = new ItemEntity(this.level(), this.getX(), this.getY(), this.getZ(), tailLoot);
      this.level().addFreshEntity(itemEntity);
   }

   public void onAddedToWorld() {
      super.onAddedToWorld();
      if (!this.onGround() && !this.flingAnimation.isStarted() && !this.fallAnimation.isStarted()) {
         this.flingAnimation.start(this.tickCount);
      }
   }
}
