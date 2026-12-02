package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothTemperGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothTemperGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TEMPER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.TEMPER;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 20, 2.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.TEMPER) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 2) {
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.RAKOTH_GROWL_SHORT.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               0.9F
            );
      }

      if (this.tickCount >= 10 && this.tickCount <= 12) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount == 13) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 0.5)
            .breakShield(100)
            .stun(55)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 8.0, 8.0, 8.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 2.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 4.0F, 10, 20, 5);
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
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(30, 1.0F, ShakeEasing.IMPACT), this.rakoth);
      }

      if (this.tickCount == 22) {
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.RAKOTH_GROWL.get(),
               this.rakoth.getSoundSource(),
               2.0F,
               0.9F
            );
      }

      if (this.tickCount >= 30 && this.tickCount <= 32) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.7F));
      }

      if (this.tickCount == 25) {
         this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 17, 5.0F);
      }

      if (this.tickCount == 33) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
            .breakShield(100)
            .stun(55)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 15.0, 15.0, 15.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 3.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 7.0F, 50, 50, 10);
         this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 3.0F, 50, 0, 0, Vec3.ZERO, 0.1F, 1.5F);
         this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 4.0F, 0, 25, 0, Vec3.ZERO, 0.1F, 4.0F);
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
               1.2F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(30, 3.0F, ShakeEasing.IMPACT), this.rakoth);
      }

      if (this.tickCount == 55) {
         this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 17, 5.0F);
      }

      if (this.tickCount == 40) {
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.RAKOTH_GROWL_LONG.get(),
               this.rakoth.getSoundSource(),
               3.0F,
               0.9F
            );
      }

      if (this.tickCount >= 60 && this.tickCount <= 62) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.8F));
      }

      if (this.tickCount == 63) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(4.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 2.0)
            .breakShield(100)
            .stun(75)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 30.0, 30.0, 30.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 5.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 15.0F, 100, 50, 20);
         this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 4.0F, 100, 0, 0, Vec3.ZERO, 0.1F, 2.0F);
         this.rakoth.spawnGroundEffects(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 4.0F, 0, 50, 0, Vec3.ZERO, 0.1F, 5.0F);
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
               this.rakoth.getSoundSource(),
               3.0F,
               0.8F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(60, 5.0F, ShakeEasing.IMPACT), this.rakoth);
      }

      if (this.tickCount >= 67 && this.tickCount <= 69) {
         this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
      }

      if (this.tickCount == 84) {
         this.isExecuting = false;
      }
   }
}
