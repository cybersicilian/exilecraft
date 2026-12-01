package net.saksolm.monsterexpansion.entity.ai.leivekilth;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class LeivekilthEnrageGoal extends Goal {
   private LeivekilthEntity leivekilth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public LeivekilthEnrageGoal(LeivekilthEntity leivekilth) {
      this.leivekilth = leivekilth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.leivekilth.getTarget() != null && this.leivekilth.wantsToEnrage();
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.ENRAGE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.ENRAGE);
      this.leivekilth.getNavigation().stop();
      this.leivekilth.setEnraged(true);
      this.leivekilth.resetPartOffsets();
      this.leivekilth.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      if (this.leivekilth.getCurrentAbility() == LeivekilthEntity.Ability.ENRAGE) {
         this.leivekilth.setCurrentAbility(LeivekilthEntity.Ability.NONE);
      }

      this.leivekilth.setWantsToEnrage(false);
      this.leivekilth.resetPartOffsets();
      this.leivekilth.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 30) {
         this.leivekilth.enableFly();
      }

      if (this.tickCount == 32) {
         this.leivekilth.spawnRingParticles(this.leivekilth.position(), new Vec3(0.0, -5.0, 0.0), 5.0F, 0, 25, 20, 1.0F);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 5.0)
            .breakShield(100)
            .stun(45)
            .build();
         this.leivekilth.dealDamageInOrientedBox(this.leivekilth.position(), new Vec3(0.0, -5.0, 0.0), 15.0, 15.0, 15.0, attackDefinition);
      }

      if (this.tickCount == 35) {
         this.leivekilth.setBlowHoleActive(true);
      }

      if (this.tickCount > 29 && this.tickCount < 33) {
         this.leivekilth.setDeltaMovement(new Vec3(0.0, 1.5, 0.0));
      }

      if (this.tickCount > 32 && this.tickCount < 40) {
         this.leivekilth.setDeltaMovement(new Vec3(0.0, 0.6, 0.0));
      }

      if (this.tickCount == 40) {
         this.leivekilth.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount > 52) {
         this.isExecuting = false;
      }
   }
}
