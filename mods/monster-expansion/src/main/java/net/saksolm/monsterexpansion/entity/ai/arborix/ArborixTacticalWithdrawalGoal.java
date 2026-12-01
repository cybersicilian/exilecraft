package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixTacticalWithdrawalGoal extends Goal {
   private final ArborixEntity arborix;
   private final double speedModifier;
   private LivingEntity owner;
   private LivingEntity threat;
   private int pathRecalcTicker;
   private boolean clockwise;
   private int directionChangeCooldown;
   private static final double IDEAL_COMBAT_DIST = 15.0;
   private static final double MAX_OWNER_DIST = 35.0;
   private static final double CRITICAL_OWNER_DIST = 50.0;

   public ArborixTacticalWithdrawalGoal(ArborixEntity entity, double speed) {
      this.arborix = entity;
      this.speedModifier = speed;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
      this.clockwise = entity.getRandom().nextBoolean();
   }

   public boolean canUse() {
      if (this.arborix.isTame()
         && !this.arborix.isVehicle()
         && this.arborix.getBehaviorState() != ArborixEntity.BehaviorState.SIT
         && !this.arborix.isOwnerCalling()) {
         this.owner = this.arborix.getOwner();
         if (this.owner == null) {
            return false;
         } else {
            if (this.arborix.detectedThreat == null) {
               this.threat = this.owner.getLastHurtByMob();
               if (this.threat == null) {
                  this.threat = this.owner.getLastHurtMob();
               }
            } else {
               this.threat = this.arborix.detectedThreat;
            }

            if (this.threat != null && this.threat.isAlive()) {
               if (this.threat instanceof Mob mob && mob.getTarget() == this.owner) {
                  return this.arborix.distanceToSqr(this.threat) < 16384.0;
               }

               return false;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public boolean canContinueToUse() {
      return this.canUse() && !this.arborix.getNavigation().isDone() || this.arborix.isOwnerCalling();
   }

   public void start() {
      this.pathRecalcTicker = 0;
      this.directionChangeCooldown = 0;
   }

   public void stop() {
      if (!this.arborix.isPivoting()) {
         this.arborix.setMountState(0);
      }

      this.arborix.getNavigation().stop();
   }

   public void tick() {
      if (this.owner != null && this.threat != null) {
         this.arborix.getLookControl().setLookAt(this.threat, 30.0F, 30.0F);
         double distToOwnerSqr = this.arborix.distanceToSqr(this.owner);
         if (distToOwnerSqr > 2500.0) {
            if (this.arborix.getMountState() != 2) {
               this.arborix.setMountState(2);
            }
         } else if (this.arborix.getMountState() != 1) {
            this.arborix.setMountState(1);
         }

         if (this.arborix.getNavigation().isStuck() && this.directionChangeCooldown <= 0) {
            this.clockwise = !this.clockwise;
            this.directionChangeCooldown = 40;
         }

         boolean wallImminent = this.isWallImminent();
         if (wallImminent && this.directionChangeCooldown <= 0) {
            this.clockwise = !this.clockwise;
            this.directionChangeCooldown = 40;
         }

         if (this.directionChangeCooldown > 0) {
            this.directionChangeCooldown--;
         }

         boolean dueForRecalc = --this.pathRecalcTicker <= 0;
         if (dueForRecalc || wallImminent) {
            if (dueForRecalc) {
               this.pathRecalcTicker = 4;
            }

            Vec3 targetPos = this.calculateOrbitPos();
            if (targetPos != null) {
               this.arborix.getNavigation().moveTo(targetPos.x, targetPos.y, targetPos.z, this.speedModifier);
            }
         }
      }
   }

   private boolean isWallImminent() {
      Vec3 vel = this.arborix.getDeltaMovement();
      Vec3 horizontal = new Vec3(vel.x, 0.0, vel.z);
      if (horizontal.lengthSqr() < 0.01) {
         return false;
      } else {
         Vec3 dir = horizontal.normalize();
         Vec3 start = this.arborix.position().add(0.0, 0.5, 0.0);
         Vec3 end = start.add(dir.scale(1.5));
         BlockHitResult hit = this.arborix.level().clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, this.arborix));
         return hit.getType() != Type.MISS;
      }
   }

   private Vec3 calculateOrbitPos() {
      Vec3 myPos = this.arborix.position();
      Vec3 threatPos = this.threat.position();
      Vec3 ownerPos = this.owner.position();
      Vec3 toThreat = threatPos.subtract(myPos);
      double distToThreat = toThreat.length();
      if (distToThreat < 0.1) {
         return this.findValidGround(myPos.add(1.0, 0.0, 0.0));
      } else {
         Vec3 toThreatDir = toThreat.normalize();
         Vec3 tangent = new Vec3(-toThreatDir.z, 0.0, toThreatDir.x);
         if (!this.clockwise) {
            tangent = tangent.scale(-1.0);
         }

         double radialBias = 0.0;
         if (distToThreat < 10.0) {
            radialBias = -1.5;
         } else if (distToThreat < 15.0) {
            radialBias = -0.5;
         } else if (distToThreat > 20.0) {
            radialBias = 0.5;
         }

         Vec3 toOwner = ownerPos.subtract(myPos);
         double distToOwner = toOwner.length();
         Vec3 leashDir = Vec3.ZERO;
         double leashWeight = 0.0;
         if (distToOwner > 50.0) {
            return this.findValidGround(ownerPos);
         } else {
            if (distToOwner > 35.0) {
               leashDir = toOwner.normalize();
               leashWeight = 1.2;
            }

            Vec3 moveDir = tangent.scale(1.5).add(toThreatDir.scale(radialBias)).add(leashDir.scale(leashWeight)).normalize();
            double lookAheadDistance = 8.0;
            Vec3 startRay = myPos.add(0.0, 0.5, 0.0);
            Vec3 endRay = startRay.add(moveDir.scale(lookAheadDistance));
            BlockHitResult hitResult = this.arborix.level().clip(new ClipContext(startRay, endRay, Block.COLLIDER, Fluid.NONE, this.arborix));
            Vec3 finalTarget;
            if (hitResult.getType() != Type.MISS) {
               Vec3 hitLoc = hitResult.getLocation();
               double distToWall = hitLoc.distanceTo(startRay);
               if (distToWall < 2.0 && this.directionChangeCooldown <= 0) {
                  this.clockwise = !this.clockwise;
                  this.directionChangeCooldown = 60;
               }

               finalTarget = hitLoc.subtract(moveDir.scale(0.5));
            } else {
               finalTarget = endRay;
            }

            return this.findValidGround(finalTarget);
         }
      }
   }

   private Vec3 findValidGround(Vec3 pos) {
      BlockPos center = new BlockPos((int)pos.x, (int)pos.y, (int)pos.z);

      for (int i = -3; i <= 3; i++) {
         BlockPos check = center.offset(0, i, 0);
         if (this.arborix.level().getBlockState(check).isAir() && !this.arborix.level().getBlockState(check.below()).isAir()) {
            return new Vec3((double)check.getX() + 0.5, (double)check.getY(), (double)check.getZ() + 0.5);
         }
      }

      Vec3 randomPos = DefaultRandomPos.getPosTowards(this.arborix, 8, 4, pos, 1.57);
      return randomPos != null ? randomPos : pos;
   }
}
