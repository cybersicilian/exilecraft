package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaRightSlashGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction;

   public RhyzaRightSlashGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RIGHT_SLASH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RIGHT_SLASH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      this.rhyza.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount > 1 && this.tickCount < 9) {
      }

      if (this.tickCount == 4) {
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(5), 0.0F, 6, AbstractLargeMonster.TurnDirection.RIGHT, true);
      }

      if (this.tickCount == 8) {
      }

      if (this.tickCount == 9) {
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.RHYZA_DASH.get(),
               this.rhyza.getSoundSource(),
               1.0F,
               1.0F
            );
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().scale(-3.0).add(new Vec3(0.0, 0.35, 0.0)));
      }

      if (this.tickCount > 16) {
         this.isExecuting = false;
      }
   }
}
