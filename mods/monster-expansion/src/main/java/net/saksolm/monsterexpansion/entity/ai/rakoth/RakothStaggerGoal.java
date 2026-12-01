package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RakothStaggerGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothStaggerGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER;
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
            (SoundEvent)ModSounds.RAKOTH_STAGGER.get(),
            this.rakoth.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      if (this.rakoth.getCurrentStaggerState() == RakothEntity.StaggerState.STAGGER) {
         this.rakoth.setCurrentStaggerState(RakothEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 15) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(-0.5));
      }

      if (this.tickCount >= 22 && this.tickCount < 28) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.1F));
      }

      if (this.tickCount > 30) {
         this.isExecuting = false;
      }
   }
}
