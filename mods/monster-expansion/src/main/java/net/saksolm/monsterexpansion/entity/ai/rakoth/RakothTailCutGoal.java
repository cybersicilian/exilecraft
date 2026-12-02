package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RakothTailCutGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private Vec3 moveVec;
   private boolean isExecuting = false;

   public RakothTailCutGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.TAIL_CUT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.TAIL_CUT;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.setCurrentAbility(RakothEntity.Ability.STAGGER);
      this.rakoth.setRotationManual(true);
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.getNavigation().stop();
      this.moveVec = this.rakoth.getLookAngle().normalize();
      this.rakoth
         .level()
         .playSound(
            null,
            this.rakoth.getX(),
            this.rakoth.getY(),
            this.rakoth.getZ(),
            (SoundEvent)ModSounds.RAKOTH_STAGGER.get(),
            this.rakoth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setRotationManual(false);
      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.TAIL_CUT) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.TAIL_CUT) {
         this.rakoth.setCurrentStaggerState(RakothEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 12) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.moveVec.scale(1.2F));
      }

      if (this.tickCount == 12) {
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.GENERIC_DRAG.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               1.0F
            );
         this.rakoth.setTargetRotation(this.rakoth.yBodyRot + 180.0F, 0.0F, 30, AbstractLargeMonster.TurnDirection.LEFT, true);
      }

      if (this.tickCount >= 12 && this.tickCount < 30) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.moveVec.scale(0.2F));
         this.rakoth.spawnGroundEffects(Vec3.ZERO, 4.0F, 2, 1, 0);
      }

      if (this.tickCount > 35) {
         this.isExecuting = false;
      }
   }
}
