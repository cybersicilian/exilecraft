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

public class IgnathosLegSwipesGoal extends Goal {
   private IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public IgnathosLegSwipesGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.LEG_SWIPES;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.LEG_SWIPES;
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
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.LEG_SWIPES) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setRotationManual(false);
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
               (SoundEvent)ModSounds.GENERIC_TINY_DRAG.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.2F
            );
      }

      if (this.tickCount == 17) {
         this.ignathos
            .level()
            .playSound(
               null,
               this.ignathos.getX(),
               this.ignathos.getY(),
               this.ignathos.getZ(),
               (SoundEvent)ModSounds.GENERIC_TINY_DRAG.get(),
               this.ignathos.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount == 8) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(2.0, 0.0, 1.5), 3.0, 6.0, 3.0, attackDefinition);
         this.ignathos.spawnGroundEffects(this.ignathos.position(), new Vec3(-2.0, 0.0, 0.0), 1.0F, 20, 5, 0, new Vec3(0.0, 0.0, -0.5), 1.0F, 1.0F);
      }

      if (this.tickCount == 10) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(2.0, 0.0, -1.5), 3.0, 6.0, 3.0, attackDefinition);
      }

      if (this.tickCount == 18) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(-2.0, 0.0, 1.5), 3.0, 6.0, 3.0, attackDefinition);
         this.ignathos.spawnGroundEffects(this.ignathos.position(), new Vec3(2.0, 0.0, 0.0), 1.0F, 20, 5, 0, new Vec3(0.0, 0.0, -0.5), 1.0F, 1.0F);
      }

      if (this.tickCount == 20) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.ignathos.dealDamageInOrientedBox(this.ignathos.position(), new Vec3(-2.0, 0.0, -1.5), 3.0, 6.0, 3.0, attackDefinition);
      }

      if (this.tickCount == 26) {
         this.isExecuting = false;
      }
   }
}
