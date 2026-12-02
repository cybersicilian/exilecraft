package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheAirRoarGoal extends Goal {
   private final SkrytheEntity skrythe;
   private int tickCount = 0;
   private final AbstractLargeMonster.KnockbackType KNOCKBACK_TYPE = AbstractLargeMonster.KnockbackType.STANDARD;
   private final int STRENGTH = 5;
   private boolean isExecuting = false;

   public SkrytheAirRoarGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.LOOK, Flag.JUMP));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ROAR;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe.getLookControl().setLookAt(this.skrythe.getX(), this.skrythe.getY(), this.skrythe.getZ());
      this.skrythe.resetPartOffsets();
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ROAR) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }

      this.skrythe.resetPartOffsets();
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_ROAR;
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 10) {
         this.skrythe
            .level()
            .playSound(
               null,
               this.skrythe.getX(),
               this.skrythe.getY(),
               this.skrythe.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_ROAR.get(),
               this.skrythe.getSoundSource(),
               5.0F,
               1.0F
            );
         ModNetwork.sendToClientsTracking(new ScreenShakePacket(80, 1.0F, ShakeEasing.EASE_OUT_QUAD), this.skrythe);
         this.skrythe.inflictRoar(30.0, 40);
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
            .breakShield(200)
            .stun(55)
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, 0.0, 0.0), 15.0, 30.0, 15.0, attackDefinition);
      }

      if (this.tickCount > 10 && this.tickCount <= 27) {
         ModNetwork.sendToClientsTracking(
            new GenericParticlePacket(ParticleTypes.FLASH, this.skrythe.getHeadPart().position(), Vec3.ZERO, true), this.skrythe
         );
      }

      if (this.tickCount > 31) {
         this.isExecuting = false;
      }
   }
}
