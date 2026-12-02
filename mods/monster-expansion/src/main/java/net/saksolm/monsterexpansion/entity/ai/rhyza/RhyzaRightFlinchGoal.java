package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaRightFlinchGoal extends Goal {
   private final RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaRightFlinchGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.RIGHT_FLINCH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.RIGHT_FLINCH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.setCurrentAbility(RhyzaEntity.Ability.STAGGER);
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.getNavigation().stop();
      this.rhyza
         .level()
         .playSound(
            null,
            this.rhyza.getX(),
            this.rhyza.getY(),
            this.rhyza.getZ(),
            (SoundEvent)ModSounds.GENERIC_PART_BREAK.get(),
            this.rhyza.getSoundSource(),
            2.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.rhyza.getCurrentStaggerState() == RhyzaEntity.StaggerState.RIGHT_FLINCH) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setCurrentStaggerState(RhyzaEntity.StaggerState.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 5) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize().scale(0.3F));
      }

      if (this.tickCount >= 5 && this.tickCount < 7) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize().scale(0.1F));
      }

      if (this.tickCount > 15) {
         this.isExecuting = false;
      }
   }
}
