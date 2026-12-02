package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RhyzaKickGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaKickGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.KICK;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.KICK;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.KICK) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 5 && this.tickCount <= 13) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(-1.0));
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, -3.0)
            .breakShield(100)
            .stun(25)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 0.0), 6.0, 6.0, 6.0, attackDefinition);
      }

      if (this.tickCount == 14) {
         this.isExecuting = false;
      }
   }
}
