package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RakothRightFlinchGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothRightFlinchGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_FLINCH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_FLINCH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.setCurrentAbility(RakothEntity.Ability.STAGGER);
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.getNavigation().stop();
      this.rakoth
         .level()
         .playSound(
            null,
            this.rakoth.getX(),
            this.rakoth.getY(),
            this.rakoth.getZ(),
            (SoundEvent)ModSounds.GENERIC_PART_BREAK.get(),
            this.rakoth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_FLINCH) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.RIGHT_FLINCH) {
         this.rakoth.setCurrentStaggerState(RakothEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 5) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize().scale(0.3F));
      }

      if (this.tickCount >= 5 && this.tickCount < 7) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize().scale(0.1F));
      }

      if (this.tickCount > 15) {
         this.isExecuting = false;
      }
   }
}
