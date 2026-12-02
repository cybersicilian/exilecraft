package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothTailswipeGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothTailswipeGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAILSWIPE;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAILSWIPE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAILSWIPE) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
      this.rakoth.clearActiveDamageParts();
      this.rakoth.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 5 && this.tickCount <= 12) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount >= 15 && this.tickCount <= 25) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.3F));
      }

      if (this.tickCount == 12) {
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_WHOOSH.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               1.0F
            );
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.3F)
            .breakShield(100)
            .stun(35)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(2.0, 0.0, 0.0), 4.0, 8.0, 4.0, attackDefinition);
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(6.0, 0.0, 0.0), 4.0, 8.0, 4.0, attackDefinition);
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(10.0, 0.0, 0.0), 4.0, 8.0, 4.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(-2.0, 0.0, 0.0), 2.0F, 240);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(-6.0, 0.0, 0.0), 2.0F, 240);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(-10.0, 0.0, 0.0), 2.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(-2.0, 0.0, 0.0), 2.0F, 10, 5, 1);
         this.rakoth.spawnGroundEffects(new Vec3(-6.0, 0.0, 0.0), 2.0F, 10, 5, 1);
         this.rakoth.spawnGroundEffects(new Vec3(-10.0, 0.0, 0.0), 2.0F, 10, 5, 1);
         if (!this.rakoth.isTailCut()) {
            this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(14.0, 0.0, 0.0), 4.0, 8.0, 4.0, attackDefinition);
            this.rakoth.spawnGroundEffects(new Vec3(-14.0, 0.0, 0.0), 2.0F, 10, 5, 1);
            this.rakoth.spawnSmashedGroundEffect(new Vec3(-14.0, 0.0, 0.0), 2.0F, 240);
         }

         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount == 17) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.3F)
            .breakShield(100)
            .stun(35)
            .build();
         this.rakoth.setActivePartAttack(attackDefinition);
         this.rakoth.activateTailParts();
      }

      if (this.tickCount == 35) {
         this.rakoth.clearHitEntities();
         this.rakoth.clearActiveDamageParts();
      }

      if (this.tickCount == 42) {
         this.isExecuting = false;
      }
   }
}
