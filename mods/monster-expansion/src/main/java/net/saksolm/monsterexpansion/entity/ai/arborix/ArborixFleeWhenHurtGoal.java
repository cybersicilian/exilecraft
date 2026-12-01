package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixFleeWhenHurtGoal extends Goal {
   private final ArborixEntity arborix;
   private LivingEntity threat;
   private int fleeDuration;
   private int pathRecalcTicker;
   private static final int FLEE_TICKS = 200;

   public ArborixFleeWhenHurtGoal(ArborixEntity entity) {
      this.arborix = entity;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      if (!this.arborix.isTame() && !this.arborix.isVehicle()) {
         LivingEntity attacker = this.arborix.getLastHurtByMob();
         if (attacker != null && attacker.isAlive()) {
            this.threat = attacker;
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean canContinueToUse() {
      return !this.arborix.isTame() && !this.arborix.isVehicle() && this.fleeDuration > 0;
   }

   public void start() {
      this.fleeDuration = 200;
      this.pathRecalcTicker = 0;
      this.arborix.setMountState(2);
   }

   public void stop() {
      this.arborix.setMountState(0);
      this.arborix.getNavigation().stop();
      this.threat = null;
   }

   public void tick() {
      this.fleeDuration--;
      LivingEntity currentAttacker = this.arborix.getLastHurtByMob();
      if (currentAttacker != null && currentAttacker.isAlive()) {
         this.threat = currentAttacker;
         this.fleeDuration = 200;
      }

      if (this.threat != null) {
         this.arborix.getLookControl().setLookAt(this.threat, 30.0F, 30.0F);
         double distSqr = this.arborix.distanceToSqr(this.threat);
         int targetState = distSqr < 400.0 ? 2 : 1;
         if (this.arborix.getMountState() != targetState) {
            this.arborix.setMountState(targetState);
         }

         if (--this.pathRecalcTicker <= 0) {
            this.pathRecalcTicker = 4;
            this.updateFleePath();
         }
      }
   }

   private void updateFleePath() {
      Vec3 myPos = this.arborix.position();
      Vec3 away = new Vec3(myPos.x - this.threat.getX(), 0.0, myPos.z - this.threat.getZ());
      if (away.lengthSqr() < 0.01) {
         away = new Vec3(1.0, 0.0, 0.0);
      }

      away = away.normalize();
      double angle = (this.arborix.getRandom().nextDouble() - 0.5) * Math.toRadians(60.0);
      double cos = Math.cos(angle);
      double sin = Math.sin(angle);
      Vec3 dir = new Vec3(away.x * cos - away.z * sin, 0.0, away.x * sin + away.z * cos);
      Vec3 fleeTarget = myPos.add(dir.scale(24.0));
      Vec3 pos = this.findValidGround(fleeTarget);
      if (pos != null) {
         this.arborix.getNavigation().moveTo(pos.x, pos.y, pos.z, 1.0);
      }
   }

   private Vec3 findValidGround(Vec3 pos) {
      BlockPos center = BlockPos.containing(pos);

      for (int i = -3; i <= 3; i++) {
         BlockPos check = center.offset(0, i, 0);
         if (this.arborix.level().getBlockState(check).isAir() && !this.arborix.level().getBlockState(check.below()).isAir()) {
            return new Vec3((double)check.getX() + 0.5, (double)check.getY(), (double)check.getZ() + 0.5);
         }
      }

      Vec3 fallback = DefaultRandomPos.getPosTowards(this.arborix, 16, 4, pos, Math.PI / 2);
      return fallback != null ? fallback : pos;
   }
}
