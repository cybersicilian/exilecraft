package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthAirTailswipeGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthAirTailswipeGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_TAILSWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_TAILSWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      this.leivekilth.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.leivekilth.setDeltaMovement(Vec3.ZERO);
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.AIR_TAILSWIPE) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
         this.leivekilth.setRotationManual(false);
      }

      this.leivekilth.stopTracking();
      this.leivekilth.clearActiveDamageParts();
      this.leivekilth.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 5) {
         this.leivekilth.startTrackingEntity(this.leivekilth.getTarget(), 100, 2.5F);
      }

      if (this.tickCount == 15) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.7F)
            .knockback(AbstractLargeMonster.KnockbackType.LATERAL, 2.0)
            .stun(35)
            .build();
         this.leivekilth.setActivePartAttack(attackDefinition);
         this.leivekilth.activateTailParts();
      }

      if (this.tickCount == 25) {
         this.leivekilth.clearActiveDamageParts();
         this.leivekilth.clearHitEntities();
      }

      if (this.tickCount == 43) {
         this.isExecuting = false;
      }
   }
}
