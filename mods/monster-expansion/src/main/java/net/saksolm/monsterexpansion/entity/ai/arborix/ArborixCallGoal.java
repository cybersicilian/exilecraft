package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.network.ArborixOneShotAnimationPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class ArborixCallGoal extends Goal {
   private final ArborixEntity arborix;
   private int tickCount;
   private final double speedModifier;
   private LivingEntity owner;
   private int timeToRecalcPath;
   private boolean isExecuting;

   public ArborixCallGoal(ArborixEntity arborix, double speedModifier) {
      this.arborix = arborix;
      this.speedModifier = speedModifier;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      LivingEntity foundOwner = this.arborix.getOwner();
      return this.arborix.isOwnerCalling() && foundOwner != null && !foundOwner.isPassenger() && !this.arborix.isStaggered() && foundOwner.isAlive();
   }

   public boolean canContinueToUse() {
      return this.owner != null
         && this.owner.isAlive()
         && !this.owner.isPassenger()
         && this.arborix.isOwnerCalling()
         && !this.arborix.isStaggered()
         && this.isExecuting;
   }

   public void start() {
      this.owner = this.arborix.getOwner();
      this.timeToRecalcPath = 0;
      this.tickCount = 0;
      this.isExecuting = true;
      if (this.owner != null) {
         float distanceWalked = this.owner.walkDist - this.owner.walkDistO;
         if (this.owner.isSprinting()) {
            this.arborix.setMountState(2);
         } else if (Math.abs(distanceWalked) > 0.001F) {
            this.arborix.setMountState(1);
         } else {
            this.arborix.setMountState(0);
         }

         this.arborix.level().playSound(null, this.arborix.blockPosition(), (SoundEvent)ModSounds.ARBORIX_CALL_ANSWER.get(), this.arborix.getSoundSource(), 3.0F, 1.0F);
         ModNetwork.sendToClientsTracking(new ArborixOneShotAnimationPacket(this.arborix.getId(), ArborixEntity.OneShotAnimation.CALL_ANSWER), this.arborix);
      }
   }

   public void stop() {
      this.owner = null;
      this.arborix.getNavigation().stop();
   }

   public void tick() {
      this.tickCount++;
      if (this.owner != null) {
         Vec3 ownerPos = new Vec3(this.owner.getX(), this.owner.getY(), this.owner.getZ());
         Vec3 arborixPos = new Vec3(this.arborix.getX(), this.arborix.getY(), this.arborix.getZ());
         Vec3 dir = ownerPos.subtract(arborixPos);
         double len = dir.length();
         double offset = 2.0;
         Vec3 target;
         if (len > 1.0E-6) {
            Vec3 norm = dir.scale(1.0 / len);
            target = ownerPos.add(norm.scale(offset));
         } else {
            target = ownerPos;
         }

         if (--this.timeToRecalcPath <= 0) {
            if (this.arborix.getMountState() == 0) {
               this.timeToRecalcPath = 10;
            } else {
               this.timeToRecalcPath = 5;
            }

            this.arborix.getNavigation().moveTo(target.x, target.y, target.z, this.speedModifier);
         }

         double dx = this.arborix.getX() - ownerPos.x;
         double dy = this.arborix.getY() - ownerPos.y;
         double dz = this.arborix.getZ() - ownerPos.z;
         double distToTargetSq = dx * dx + dy * dy + dz * dz;
         if (distToTargetSq < 4.0 && this.tickCount > 5) {
            this.arborix.setOwnerCalling(false);
            this.arborix.setCallRideTicks(20);
            if (this.arborix.getMountState() > 0 && this.arborix.isSaddled()) {
               ModNetwork.sendToClientsTracking(
                  new ArborixOneShotAnimationPacket(this.arborix.getId(), ArborixEntity.OneShotAnimation.CALL_RIDE_MOUNT2), this.arborix
               );
            }

            if (this.arborix.getMountState() != 0 && this.arborix.isSaddled()) {
               this.owner.startRiding(this.arborix);
               this.arborix.setMountStateCooldown(10);
               double scanRadius = 16.0;
               AABB searchBox = this.arborix.getBoundingBox().inflate(scanRadius);
               List<Mob> targetingMobs = this.arborix.level().getEntitiesOfClass(Mob.class, searchBox, mob -> mob.getTarget() != null && mob.getTarget().equals(this.owner));
               if (!targetingMobs.isEmpty()) {
                  this.arborix.setBattleTarget((Entity)targetingMobs.get(0));
               }
            } else {
               this.isExecuting = false;
            }
         }
      }
   }
}
