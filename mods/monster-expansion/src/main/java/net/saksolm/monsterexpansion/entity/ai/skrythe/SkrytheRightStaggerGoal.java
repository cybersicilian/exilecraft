package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheRightStaggerGoal extends Goal {
   private final SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public SkrytheRightStaggerGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_STAGGER;
   }

   public boolean canContinueToUse() {
      return this.canUse() && this.isExecuting;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_WING_BREAK.get(),
            this.skrythe.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentStaggerState() == SkrytheEntity.StaggerState.RIGHT_STAGGER) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
         this.skrythe.setCurrentStaggerState(SkrytheEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      this.skrythe.setCurrentAbility(SkrytheEntity.Ability.STAGGER);
      if (!this.skrythe.isAerial()) {
         Vec3 retreatVector = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(0.25);
         if (this.tickCount < 10) {
            this.skrythe.setDeltaMovement(retreatVector.add(retreatVector));
         }

         if (this.tickCount == 12) {
            this.skrythe
               .level()
               .playSound(
                  null,
                  this.skrythe.getX(),
                  this.skrythe.getY(),
                  this.skrythe.getZ(),
                  (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                  this.skrythe.getSoundSource(),
                  2.0F,
                  1.0F
               );
            this.skrythe.spawnGroundEffects(Vec3.ZERO, 7.0F, 40, 60, 10);
         }

         if (this.tickCount > 50) {
            this.isExecuting = false;
         }
      } else {
         Vec3 retreatVectorx = this.skrythe.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).scale(0.05F);
         if (this.tickCount < 10) {
            this.skrythe.setDeltaMovement(retreatVectorx.add(retreatVectorx));
         }

         if (this.tickCount > 15) {
            this.isExecuting = false;
         }
      }
   }
}
