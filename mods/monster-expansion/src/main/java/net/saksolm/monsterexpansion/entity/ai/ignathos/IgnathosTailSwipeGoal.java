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

public class IgnathosTailSwipeGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosTailSwipeGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TAIL_SWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TAIL_SWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.TAIL_SWIPE) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
      this.ignathos.clearActiveDamageParts();
      this.ignathos.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 6) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.IGNATHOS_GROWL2.get(),
               this.ignathos.getSoundSource(),
               3.0F,
               0.8F
            );
      }

      if (this.tickCount == 8) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.setActivePartAttack(attackDefinition);
         this.ignathos.activateTailParts();
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.GENERIC_SHORT_WHOOSH.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.1F
            );
      }

      if (this.tickCount == 12) {
         this.ignathos.clearActiveDamageParts();
         this.ignathos.clearHitEntities();
         this.ignathos.activateTailParts();
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.GENERIC_SHORT_WHOOSH.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.3F
            );
      }

      if (this.tickCount == 18) {
         this.ignathos.clearActiveDamageParts();
         this.ignathos.clearHitEntities();
      }

      if (this.tickCount == 24) {
         this.isExecuting = false;
      }
   }
}
