package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class RhyzaDashGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction;

   public RhyzaDashGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.DASH;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.DASH;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza
         .level()
         .playSound(
            null, this.rhyza.getX(), this.rhyza.getY(), this.rhyza.getZ(), (SoundEvent)ModSounds.RHYZA_DASH.get(), this.rhyza.getSoundSource(), 1.0F, 1.0F
         );
      int choice = this.rhyza.getRandom().nextInt(4);
      LivingEntity target = this.rhyza.getTarget();
      if (target != null) {
         if (this.rhyza.distanceToSqr(target) > 100.0) {
            choice = 0;
         }

         switch (choice) {
            case 0:
               this.direction = target.position().subtract(this.rhyza.position());
               break;
            case 1:
               this.direction = this.rhyza.position().subtract(target.position());
               break;
            case 2:
               this.direction = this.rhyza.getLookAngle().cross(new Vec3(0.0, 1.0, 0.0));
               break;
            default:
               this.direction = this.rhyza.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0));
         }

         this.direction = new Vec3(this.direction.x, this.rhyza.getDeltaMovement().y, this.direction.z).normalize();
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(5), 0.0F, 15, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.DASH) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.rhyza.setDeltaMovement(new Vec3(0.0, 0.25, 0.0));
      }

      if (this.tickCount != 1 && this.tickCount < 5) {
         this.rhyza.setDeltaMovement(this.direction.scale(1.5));
      }

      if (this.tickCount > 5) {
         this.rhyza.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount > 11) {
         this.isExecuting = false;
      }
   }
}
