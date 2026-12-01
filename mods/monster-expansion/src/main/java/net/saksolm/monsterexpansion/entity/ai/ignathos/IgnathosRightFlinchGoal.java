package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosRightFlinchGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosRightFlinchGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_FLINCH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_FLINCH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.setCurrentAbility(IgnathosEntity.Ability.STAGGER);
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.getNavigation().stop();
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
   }

   public void stop() {
      this.isExecuting = false;
      if (this.ignathos.getCurrentStaggerState() == IgnathosEntity.StaggerState.RIGHT_FLINCH) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
         this.ignathos.setCurrentStaggerState(IgnathosEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 5) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(-0.2F));
      }

      if (this.tickCount > 15) {
         this.isExecuting = false;
      }
   }
}
