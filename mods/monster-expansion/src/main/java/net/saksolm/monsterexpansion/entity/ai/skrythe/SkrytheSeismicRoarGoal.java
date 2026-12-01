package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheSeismicRoarGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount;
   private Vec3 mouthPos;
   private boolean isExecuting = false;

   public SkrytheSeismicRoarGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_SEISMIC_ROAR.get(),
            this.skrythe.getSoundSource(),
            5.0F,
            1.0F
         );
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.SEISMIC_ROAR) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      this.skrythe.setDeltaMovement(Vec3.ZERO);
      if (this.tickCount == 15) {
         this.mouthPos = this.skrythe.position().add(this.skrythe.getLookAngle().scale(2.0));
         this.skrythe.spawnShockwave(this.mouthPos, 180.0F, 180.0F, 5.0F, 0.0F, 20);
      }

      if (this.tickCount == 20) {
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(360, 1.0F), this.skrythe);
      }

      if (this.tickCount == 25) {
         this.mouthPos = this.skrythe.position().add(this.skrythe.getLookAngle().scale(2.0));
         this.skrythe.spawnShockwave(this.mouthPos, 180.0F, 180.0F, 10.0F, 0.0F, 20);
      }

      if (this.tickCount == 35) {
         this.mouthPos = this.skrythe.position().add(this.skrythe.getLookAngle().scale(2.0));
         this.skrythe.spawnShockwave(this.mouthPos, 180.0F, 180.0F, 15.0F, 0.0F, 20);
      }

      if (this.tickCount == 50) {
         this.mouthPos = this.skrythe.position().add(this.skrythe.getLookAngle().scale(2.0));
         this.skrythe.level().playSound(null, this.skrythe.blockPosition(), (SoundEvent)ModSounds.GENERIC_LARGE_EXPLOSION.get(), this.skrythe.getSoundSource(), 5.0F, 1.0F);
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(240, 5.0F), this.skrythe);
         this.skrythe.spawnGroundEffects(Vec3.ZERO, 30.0F, 300, 200, 200);
         this.skrythe.spawnSmashedGroundEffect(Vec3.ZERO, 5.0F, 240);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(10.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 10.0)
            .ignoreShield()
            .stun(75)
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 25.0, 25.0, 25.0, attackDefinition);
         AttackDefinition attackDefinition2 = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.STANDARD, 10.0)
            .stun(75)
            .ignoreShield()
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), Vec3.ZERO, 50.0, 50.0, 50.0, attackDefinition2);
         this.skrythe.spawnShockwave(this.mouthPos, 180.0F, 180.0F, 55.0F, 30.0F, 40);
      }

      if (this.tickCount >= 70) {
         this.isExecuting = false;
      }
   }
}
