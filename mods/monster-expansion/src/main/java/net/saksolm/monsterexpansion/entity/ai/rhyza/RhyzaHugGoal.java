package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RhyzaHugGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaHugGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.HUG;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.HUG;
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
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.HUG) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(1), 0.0F, 7, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount == 7) {
         this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 10, 5.0F);
      }

      if (this.tickCount >= 4 && this.tickCount <= 12) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(-0.25));
      }

      if (this.tickCount == 18) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(3.0));
      }

      if (this.tickCount == 19) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.5F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 2.0)
            .ignoreShield()
            .stun(35)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.2F)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 10.0, 6.0, attackDefinition);
      }

      if (this.tickCount == 22) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(-0.5));
      }

      if (this.tickCount == 34) {
         this.isExecuting = false;
      }
   }
}
