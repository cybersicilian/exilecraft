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

public class RhyzaRightPunctureGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private Vec3 direction = Vec3.ZERO;

   public RhyzaRightPunctureGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RIGHT_PUNCTURE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RIGHT_PUNCTURE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.direction = this.rhyza.getLookAngle().normalize();
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.RIGHT_PUNCTURE) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
         this.rhyza.setRotationManual(false);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.rhyza.setTargetRotation(this.rhyza.getPredictedAngle(5) - 40.0F, 0.0F, 16, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount == 1) {
         this.rhyza.setDeltaMovement(this.direction.scale(0.75).add(new Vec3(0.0, 0.35, 0.0)));
      }

      if (this.tickCount == 9) {
         this.rhyza.setDeltaMovement(this.rhyza.getLookAngle().normalize().scale(1.0));
      }

      if (this.tickCount == 11) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
            .ignoreShield()
            .stun(25)
            .addEffect(new MobEffectInstance((MobEffect)ModEffects.BLEEDING.get(), 200), 0.5F)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 3.0), 3.0, 6.0, 6.0, attackDefinition);
      }

      if (this.tickCount == 17) {
         this.isExecuting = false;
      }
   }
}
