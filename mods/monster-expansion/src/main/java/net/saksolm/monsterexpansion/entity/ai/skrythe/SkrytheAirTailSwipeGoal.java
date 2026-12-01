package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheAirTailSwipeGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private final AbstractLargeMonster.KnockbackType KNOCKBACK_TYPE = AbstractLargeMonster.KnockbackType.STANDARD;
   private final int STRENGTH = 4;
   private boolean isExecuting = false;

   public SkrytheAirTailSwipeGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAILSWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAILSWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_TAILSWIPE) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 5) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_AIR_TAILSWIPE.get(),
               this.skrythe.getSoundSource(),
               1.0F,
               1.0F
            );
      }

      if (this.tickCount == 9) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 3.0)
            .breakShield(100)
            .stun(40)
            .build();
         if (!this.skrythe.isTailCut()) {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 4.0, 20.0, 20.0, attackDefinition);
         } else {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 4.0, 20.0, 8.0, attackDefinition);
         }
      }

      if (this.tickCount >= 28) {
         this.isExecuting = false;
      }
   }
}
