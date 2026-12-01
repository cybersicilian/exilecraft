package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlashArrowEntity;

public class KobekoFlashGoal extends Goal {
   private final KobekoEntity kobeko;
   private LivingEntity target;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public KobekoFlashGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.FLASH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.FLASH;
   }

   public void start() {
      this.target = this.kobeko.getTarget();
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.setHoldingWeapon(false);
      this.kobeko.setRotationManual(true);
      this.kobeko
         .setTargetRotation(
            this.kobeko.getYawFromDirection(this.target.position().subtract(this.kobeko.position())), 0.0F, 15, KobekoEntity.TurnDirection.SHORTEST, true
         );
   }

   public void stop() {
      this.target = null;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.FLASH) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      if (this.kobeko.getTamedBehavior() != KobekoEntity.TamedBehavior.PASSIVE) {
         this.kobeko.setHoldingWeapon(true);
      }

      this.kobeko.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 7) {
         this.throwFlashArrow();
         this.kobeko.setDeltaMovement(this.kobeko.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount > 10) {
         this.isExecuting = false;
      }
   }

   private void throwFlashArrow() {
      if (this.target != null && !this.kobeko.level().isClientSide()) {
         FlashArrowEntity flashArrow = new FlashArrowEntity(this.kobeko.level(), this.kobeko);
         Vec3 direction = this.target.getEyePosition().subtract(this.kobeko.getEyePosition()).normalize().scale(0.8F);
         flashArrow.shoot(direction.x, direction.y + 5.0, direction.z, 1.2F, 2.0F);
         this.kobeko.level().addFreshEntity(flashArrow);
      }
   }
}
