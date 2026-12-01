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

public class SkrytheTailSlamGoal extends Goal {
   private final SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isAbilityEnraged = false;
   private boolean isExecuting = false;

   public SkrytheTailSlamGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TAIL_SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TAIL_SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.isAbilityEnraged = this.skrythe.isAbilityEnraged();
      this.skrythe.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.TAIL_SLAM) {
         this.skrythe.setRotationManual(false);
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 4) {
         this.skrythe.setTargetRotation(this.skrythe.getPredictedAngle(20) + 180.0F, 0.0F, 25, AbstractLargeMonster.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount == 1) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_TAIL_SLAM.get(),
               this.skrythe.getSoundSource(),
               1.0F,
               1.0F
            );
      }

      if (this.tickCount == 15) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.skrythe.getSoundSource(),
               2.0F,
               1.0F
            );
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 4.0)
            .breakShield(100)
            .stun(35)
            .build();
         if (!this.skrythe.isTailCut()) {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, -5.0), 6.0, 10.0, 10.0, attackDefinition);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -1.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -4.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -7.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -10.0), 3.0F, 240);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -1.0), 2.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -4.0), 2.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -7.0), 2.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -10.0), 2.0F, 10, 10, 1);
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, -10.0), 8.0, 10.0, 8.0, attackDefinition);
         } else {
            this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, -3.0), 6.0, 10.0, 6.0, attackDefinition);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -1.0), 1.0F, 240);
            this.skrythe.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, -4.0), 1.0F, 240);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -1.0), 2.0F, 10, 10, 1);
            this.skrythe.spawnGroundEffects(new Vec3(0.0, 0.0, -4.0), 2.0F, 10, 10, 1);
         }
      }

      if (this.tickCount > 25) {
         this.isExecuting = false;
      }
   }
}
