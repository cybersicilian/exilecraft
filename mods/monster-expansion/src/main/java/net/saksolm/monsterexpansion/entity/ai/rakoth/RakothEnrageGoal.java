package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothEnrageGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RakothEnrageGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.wantsToEnrage() && this.rakoth.getCurrentStaggerState() == this.rakoth.getNoneStagger();
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.ENRAGE;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.setCurrentAbility(RakothEntity.Ability.ENRAGE);
      this.rakoth.setWantsToEnrage(false);
      this.rakoth.setEnraged(true);
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 30, 10.0F);
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.ENRAGE) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 8 || this.tickCount == 13) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(1.5F)
            .knockback(AbstractLargeMonster.KnockbackType.FORWARD, 1.0)
            .breakShield(100)
            .stun(5)
            .build();
         this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 4.0), 8.0, 8.0, 8.0, attackDefinition);
         this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 4.0), 2.0F, 240);
         this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 4.0), 4.0F, 10, 20, 0);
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
         this.rakoth
            .level()
            .playSound(
               null,
               this.rakoth.getX(),
               this.rakoth.getY(),
               this.rakoth.getZ(),
               (SoundEvent)ModSounds.RAKOTH_ENRAGE.get(),
               this.rakoth.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 2.0F, ShakeEasing.EASE_OUT_QUAD), this.rakoth);
         this.rakoth.inflictRoar(30.0, 50);
      }

      if (this.tickCount >= 13 && this.tickCount <= 33) {
         ModNetwork.sendToClientsTracking(new GenericParticlePacket(ParticleTypes.FLASH, this.rakoth.getHeadPos(), Vec3.ZERO, true), this.rakoth);
      }

      if (this.tickCount == 40) {
         this.isExecuting = false;
      }
   }
}
