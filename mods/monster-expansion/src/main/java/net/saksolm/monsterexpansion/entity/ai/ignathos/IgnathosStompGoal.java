package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class IgnathosStompGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosStompGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.STOMP;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.STOMP;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
      this.ignathos.startTrackingEntity(this.ignathos.getTarget(), 20, 2.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.STOMP) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount <= 10) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.3F));
      }

      if (this.tickCount > 10 && this.tickCount <= 16) {
         this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount > 16 && this.tickCount <= 18) {
         this.ignathos.setDeltaMovement(this.ignathos.getLookAngle().normalize().scale(1.3F).add(new Vec3(0.0, 0.5, 0.0)));
      }

      if (this.tickCount > 22 && this.tickCount <= 25) {
         this.ignathos.setDeltaMovement(this.ignathos.getDeltaMovement().x, this.ignathos.getDeltaMovement().y - 0.1F, this.ignathos.getDeltaMovement().z);
      }

      if (this.tickCount == 26) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.0F
            );
         this.ignathos.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.0), 2.0F, 240);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
            .breakShield(100)
            .stun(45)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(0.0, 0.0, 0.0), 8.0, 10.0, 8.0, attackDefinition);
         this.ignathos.spawnGroundEffects(new Vec3(0.0, 0.0, 2.0), 4.0F, 20, 5, 1);
      }

      if (this.tickCount == 40) {
         this.isExecuting = false;
      }
   }
}
