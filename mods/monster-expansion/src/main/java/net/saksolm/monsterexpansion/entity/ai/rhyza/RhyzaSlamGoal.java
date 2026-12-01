package net.saksolm.monsterexpansion.entity.ai.rhyza;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RhyzaSlamGoal extends Goal {
   private RhyzaEntity rhyza;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public RhyzaSlamGoal(RhyzaEntity rhyza) {
      this.rhyza = rhyza;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rhyza.getTarget() != null && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLAM;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLAM;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rhyza.getNavigation().stop();
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      this.rhyza.setRotationManual(true);
      this.rhyza.resetPartOffsets();
      this.rhyza
         .level()
         .playSound(
            null, this.rhyza.getX(), this.rhyza.getY(), this.rhyza.getZ(), (SoundEvent)ModSounds.RHYZA_SLAM.get(), this.rhyza.getSoundSource(), 1.0F, 1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      this.rhyza.setDeltaMovement(Vec3.ZERO);
      if (this.rhyza.getCurrentAbility() == RhyzaEntity.Ability.SLAM) {
         this.rhyza.setCurrentAbility(RhyzaEntity.Ability.NONE);
      }

      this.rhyza.setRotationManual(false);
      this.rhyza.resetPartOffsets();
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.rhyza.startTrackingEntity(this.rhyza.getTarget(), 30, 5.0F);
      }

      if (this.tickCount > 1 && this.tickCount <= 10) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(0.35);
         this.rhyza.setDeltaMovement(retreatVector);
         this.rhyza.addPartOffset(this.rhyza.getHeadPart(), new Vec3(-0.05, 0.18, -0.1));
      }

      if (this.tickCount >= 10 && this.tickCount <= 12) {
         this.rhyza.setDeltaMovement(Vec3.ZERO);
      }

      if (this.tickCount == 14) {
         this.rhyza.setPartOffset(this.rhyza.getHeadPart(), new Vec3(0.5, -1.0, 0.15));
      }

      if (this.tickCount >= 14 && this.tickCount <= 15) {
         Vec3 retreatVector = this.rhyza.getLookAngle().scale(1.0);
         this.rhyza.setDeltaMovement(retreatVector);
      }

      if (this.tickCount == 17) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(3.0F)
            .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
            .breakShield(200)
            .stun(45)
            .build();
         this.rhyza.dealDamageInOrientedBox(this.rhyza.position(), new Vec3(0.0, 0.0, 3.0), 7.0, 7.0, 7.0, attackDefinition);
         this.rhyza.spawnGroundEffects(new Vec3(0.0, 0.0, 3.0), 3.0F, 10, 20, 5);
         this.rhyza.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 3.0), 2.0F, 240);
         this.rhyza
            .level()
            .playSound(
               null,
               this.rhyza.getX(),
               this.rhyza.getY(),
               this.rhyza.getZ(),
               (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
               this.rhyza.getSoundSource(),
               1.0F,
               1.0F
            );
      }

      if (this.tickCount == 20) {
         this.rhyza.resetPartOffsets();
      }

      if (this.tickCount == 25) {
         this.isExecuting = false;
      }
   }
}
