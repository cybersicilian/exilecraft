package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class SkrytheGroundOrbGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public SkrytheGroundOrbGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.GROUND_ORB;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.GROUND_ORB;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.resetPartOffsets();
      this.skrythe.setRotationManual(true);
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_AIR_ORB.get(),
            this.skrythe.getSoundSource(),
            3.0F,
            1.0F
         );
      this.skrythe.getNavigation().stop();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.GROUND_ORB) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 1 && this.tickCount <= 15) {
         this.skrythe.addPartOffset(this.skrythe.getHeadPart(), new Vec3(0.0, 0.3, -0.1));
      }

      if (this.skrythe.getTarget() != null) {
         float targetYaw = this.skrythe.getPredictedAngle(20);
         this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
      }

      if (this.tickCount == 15) {
         this.skrythe.resetPartOffsets();
         Vec3 spawnPos = this.skrythe.getEyePosition().add(this.skrythe.getLookAngle().scale(5.0));
         Vec3 direction = this.skrythe.getPredictedDirection(spawnPos, 5);
         Vec3 movementVector = direction.scale(1.2);
         float targetYaw = this.skrythe.getYawFromDirection(direction);
         this.skrythe.setTargetRotation(targetYaw, 0.0F, 20);
         this.skrythe.fireDistortionOrb(spawnPos, movementVector);
      }

      if (this.tickCount == 20) {
         this.isExecuting = false;
      }
   }
}
