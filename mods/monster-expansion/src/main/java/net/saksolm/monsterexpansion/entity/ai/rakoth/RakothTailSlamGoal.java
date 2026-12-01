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

public class RakothTailSlamGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothTailSlamGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 30, 10.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.TAIL_SLAM) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount >= 14 && this.tickCount <= 20) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(1.0));
      }

      if (this.tickCount >= 7 && this.tickCount <= 11) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().cross(new Vec3(0.0, -1.0, 0.0)).normalize().scale(0.8F));
      }

      if (this.tickCount >= 34 && this.tickCount <= 40) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount == 8) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.5F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
            .breakShield(100)
            .stun(25)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 8.0, 8.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 2.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 4.0F, 10, 20, 5);
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               1.0F
            );
      }

      if (this.tickCount == 13) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
            .breakShield(100)
            .stun(55)
            .build();

         for (LargeMonsterPartEntity<?> part : this.rakoth.getBodyParts()) {
            if (this.rakoth.isTailPart((RakothPartEntity)part)) {
               this.rakoth.spawnSmashedGroundEffect(part.position(), new Vec3(0.0, 1.0, 0.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(part.position(), new Vec3(0.0, 0.25, 0.0), 2.0F, 20, 5, 1);
               this.rakoth.dealDamageInOrientedBox(part.position(), new Vec3(0.0, 1.0, 0.0), 4.0, 10.0, 4.0, attackDefinition);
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

      if (this.tickCount == 15) {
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
      }

      if (this.tickCount == 22) {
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
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
            .ignoreShield()
            .build();
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.0), 2.0F, 240);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 2.0F, 240);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 10.0), 2.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 2.0), 2.0F, 5, 2, 2);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 2.0F, 5, 2, 2);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 10.0), 2.0F, 5, 2, 2);
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 10.0, 6.0, attackDefinition);
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 6.0, 10.0, 6.0, attackDefinition);
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 10.0), 6.0, 10.0, 6.0, attackDefinition);
         if (!this.rakoth.isTailCut()) {
            this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 14.0), 2.0F, 240);
            this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 14.0), 2.0F, 5, 2, 2);
            this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 14.0), 6.0, 10.0, 6.0, attackDefinition);
         }
      }

      if (this.tickCount == 50) {
         this.isExecuting = false;
      }
   }
}
