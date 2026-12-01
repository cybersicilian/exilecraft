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

public class SkrytheWalkBiteGoal extends Goal {
   private final SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isAbilityEnraged;
   private boolean isExecuting = false;
   private Vec3 direction;

   public SkrytheWalkBiteGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.isAbilityEnraged = this.skrythe.isAbilityEnraged();
      this.direction = Vec3.ZERO;
      this.skrythe.getNavigation().stop();
      this.skrythe.setRotationManual(true);
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.WALK_BITE) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount < 15) {
         Vec3 retreatVector = this.skrythe.getLookAngle().scale(0.25);
         this.skrythe.setDeltaMovement(retreatVector);
      }

      if (this.tickCount < 5) {
      }

      if (this.tickCount == 8) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_RIGHT_BITE.get(),
               this.skrythe.getSoundSource(),
               1.0F,
               1.0F
            );
      }

      if (this.tickCount == 12) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 1.0)
            .breakShield(100)
            .stun(35)
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 3.0), 6.0, 6.0, 6.0, attackDefinition);
      }

      if (this.tickCount > 13) {
         this.isExecuting = false;
      }
   }
}
