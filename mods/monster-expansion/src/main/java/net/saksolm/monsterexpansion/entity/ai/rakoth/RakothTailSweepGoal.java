package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothPartEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothTailSweepGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothTailSweepGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SWEEP;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SWEEP;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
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
            0.9F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SWEEP) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
      this.rakoth.clearActiveDamageParts();
      this.rakoth.clearHitEntities();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 13) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
            .breakShield(200)
            .stun(45)
            .build();

         for (LargeMonsterPartEntity<?> part : this.rakoth.getBodyParts()) {
            if (this.rakoth.isTailPart((RakothPartEntity)part)) {
               this.rakoth.spawnSmashedGroundEffect(part.position(), new Vec3(0.0, 1.0, 0.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(part.position(), new Vec3(0.0, 0.25, 0.0), 2.0F, 20, 5, 1);
               this.rakoth.dealDamageInOrientedBox(part.position(), new Vec3(0.0, 1.0, 0.0), 6.0, 10.0, 6.0, attackDefinition);
            }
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

      if (this.tickCount > 18 && this.tickCount < 34) {
         for (LargeMonsterPartEntity<?> partx : this.rakoth.getBodyParts()) {
            if (this.rakoth.isTailPart((RakothPartEntity)partx)) {
               this.rakoth.spawnGroundEffects(partx.position(), new Vec3(0.0, 1.0, 0.0), 2.0F, 3, 1, 0);
            }
         }
      }

      if (this.tickCount == 18) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
            .breakShield(100)
            .stun(35)
            .build();
         this.rakoth.setActivePartAttack(attackDefinition);
         this.rakoth.activateTailParts();
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.GENERIC_DRAG.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount == 34) {
         this.rakoth.clearActiveDamageParts();
         this.rakoth.clearHitEntities();
      }

      if (this.tickCount == 39) {
         this.isExecuting = false;
      }
   }
}
