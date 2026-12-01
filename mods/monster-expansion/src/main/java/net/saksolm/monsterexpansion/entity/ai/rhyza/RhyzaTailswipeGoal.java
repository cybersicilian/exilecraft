package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaTailswipeGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private Vec3 direction;
   private float firstBodyYaw;
   private boolean isExecuting = false;

   public RhyzaTailswipeGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.TAILSWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.TAILSWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount > 1 && this.tickCount < 10) {
      }

      if (this.tickCount == 1) {
         this.direction = this.rhyza.getLookAngle().scale(-1.0);
         this.firstBodyYaw = this.rhyza.yBodyRot;
         this.rhyza.setTargetRotation(this.rhyza.yBodyRot + 245.0F, 0.0F, 15, AbstractLargeMonster.TurnDirection.RIGHT, true);
      }

      if (this.tickCount == 8) {
         this.rhyza.setTargetRotation(this.firstBodyYaw + 180.0F, 0.0F, 10, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount == 10) {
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
      }

      if (this.tickCount >= 10 && this.tickCount <= 13) {
         this.rhyza.setDeltaMovement(this.direction.scale(1.7F));
      }

      if (this.tickCount == 15) {
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.RHYZA_DRAG.get(),
               this.rhyza.getSoundSource(),
               2.0F,
               1.0F
            );
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(1), 0.0F, 20, AbstractLargeMonster.TurnDirection.LEFT, true);
         this.rhyza.setPartOffset(this.rhyza.getHeadPart(), new Vec3(0.0, -1.5, 0.0));
      }

      if (this.tickCount >= 15 && this.tickCount <= 30) {
         double slideSpeed = Mth.lerp((double)((float)(this.tickCount - 15) / 13.0F), 1.5, 0.0);
         this.rhyza.setDeltaMovement(this.direction.scale(slideSpeed));
      }

      if (this.tickCount == 25) {
         this.rhyza.resetPartOffsets();
         this.rhyza.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount == 30) {
         this.isExecuting = false;
      }
   }
}
