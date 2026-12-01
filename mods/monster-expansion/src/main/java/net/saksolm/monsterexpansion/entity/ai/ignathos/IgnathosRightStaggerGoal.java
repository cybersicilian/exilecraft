package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosRightStaggerGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   Vec3 retreatVector = Vec3.ZERO;

   public IgnathosRightStaggerGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_STAGGER;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.setCurrentAbility(IgnathosEntity.Ability.STAGGER);
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.resetPartOffsets();
      this.retreatVector = this.ignathos.getLookAngle().cross(new Vec3(0.0, 1.0, 0.0)).scale(-0.5);
      this.ignathos.setTargetRotation(this.ignathos.yBodyRot + 90.0F, 0.0F, 20, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      this.ignathos
         .level()
         .playSound(
            null,
            this.ignathos.getX(),
            this.ignathos.getY(),
            this.ignathos.getZ(),
            (SoundEvent)ModSounds.GENERIC_PART_BREAK.get(),
            this.ignathos.getSoundSource(),
            2.0F,
            1.0F
         );
      this.ignathos
         .level()
         .playSound(
            null,
            this.ignathos.getX(),
            this.ignathos.getY(),
            this.ignathos.getZ(),
            (SoundEvent)ModSounds.IGNATHOS_STAGGER.get(),
            this.ignathos.getSoundSource(),
            3.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_STAGGER) {
         this.ignathos.setCurrentStaggerState(IgnathosEntity.StaggerState.NONE);
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 10) {
         this.ignathos.setDeltaMovement(this.retreatVector.x, 0.0, this.retreatVector.z);
      }

      if (this.tickCount == 10) {
         this.ignathos.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount >= 25) {
         this.isExecuting = false;
      }
   }
}
