package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.MoveControl.Operation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixMoveControl extends MoveControl {
   private final ArborixEntity arborix;
   private int lastClosestIndex = 0;
   private int stuckTimer = 0;
   private Vec3 lastStuckCheckPos = null;

   public ArborixMoveControl(ArborixEntity entity) {
      super(entity);
      this.arborix = entity;
   }

   public void tick() {
      if (this.operation != Operation.MOVE_TO) {
         this.arborix.resetAiInputs();
         if (!this.arborix.isVehicle()) {
            this.arborix.setHasMomentum(false);
         }
      } else {
         Path path = this.arborix.getNavigation().getPath();
         if (path != null && !path.isDone()) {
            if (this.lastStuckCheckPos == null) {
               this.lastStuckCheckPos = this.arborix.position();
            }

            if (this.arborix.tickCount % 5 == 0) {
               double distSq = this.arborix.position().distanceToSqr(this.lastStuckCheckPos);
               if (distSq < 0.04) {
                  this.stuckTimer += 5;
               } else {
                  this.stuckTimer = 0;
                  this.lastStuckCheckPos = this.arborix.position();
               }
            }

            if (this.stuckTimer > 80) {
               if (this.arborix.isInWater()) {
                  this.arborix.setAiInputs(0.0F, 0.0F, 1.0F);
               } else {
                  this.arborix.handleGlideInput();
               }

               if (this.stuckTimer > 120) {
                  this.arborix.getNavigation().stop();
                  this.stuckTimer = 0;
               }
            }

            boolean use3D = this.arborix.isInWater() || this.arborix.isClimbing();
            Vec3 steeringTarget = this.calculateCarrotFromPath(path, use3D);
            if (!this.arborix.getNavigation().isDone()) {
               if (this.arborix.isClimbing()) {
                  this.arborix.tickClimbMovement(steeringTarget);
               } else if (this.arborix.isInWater()) {
                  this.arborix.tickSwimMovement(steeringTarget);
               } else {
                  this.arborix.tickGroundMovement(steeringTarget);
               }
            }
         }
      }
   }

   private Vec3 calculateCarrotFromPath(Path path, boolean use3D) {
      Vec3 entityPos = this.arborix.position();
      int pathSize = path.getNodeCount();
      if (this.lastClosestIndex >= pathSize - 1) {
         this.lastClosestIndex = pathSize - 2;
      }

      if (this.lastClosestIndex < 0) {
         this.lastClosestIndex = 0;
      }

      ArborixMoveControl.SearchResult result = this.findClosestNode(
         path, entityPos, this.lastClosestIndex, Math.min(pathSize - 1, this.lastClosestIndex + 4), use3D
      );
      if (result.minDistSq > 9.0) {
         ArborixMoveControl.SearchResult rescueResult = this.findClosestNode(path, entityPos, 0, pathSize - 1, use3D);
         if (!(rescueResult.minDistSq < 9.0)) {
            this.arborix.getNavigation().stop();
            return entityPos;
         }

         this.lastClosestIndex = rescueResult.index;
         result = rescueResult;
      }

      this.lastClosestIndex = result.index;
      return this.getPointAlongPath(path, result.index, result.closestPoint, 2.0);
   }

   private ArborixMoveControl.SearchResult findClosestNode(Path path, Vec3 entityPos, int start, int end, boolean use3D) {
      int bestIndex = start;
      double minDstSq = Double.MAX_VALUE;
      Vec3 bestPoint = entityPos;

      for (int i = start; i < end; i++) {
         Node n1 = path.getNode(i);
         Node n2 = path.getNode(i + 1);
         Vec3 v1 = new Vec3((double)n1.x + 0.5, (double)n1.y, (double)n1.z + 0.5);
         Vec3 v2 = new Vec3((double)n2.x + 0.5, (double)n2.y, (double)n2.z + 0.5);
         Vec3 closest = this.getClosestPointOnSegment(v1, v2, entityPos);
         double dSq;
         if (use3D) {
            dSq = closest.distanceToSqr(entityPos);
         } else {
            double hDist = new Vec3(closest.x, 0.0, closest.z).distanceToSqr(new Vec3(entityPos.x, 0.0, entityPos.z));
            double vDist = Math.abs(closest.y - entityPos.y);
            dSq = hDist + vDist * vDist * 4.0;
         }

         if (i > this.lastClosestIndex) {
            dSq -= 0.1;
         }

         if (dSq < minDstSq) {
            minDstSq = dSq;
            bestIndex = i;
            bestPoint = closest;
         }
      }

      return new ArborixMoveControl.SearchResult(bestIndex, minDstSq, bestPoint);
   }

   private Vec3 getClosestPointOnSegment(Vec3 a, Vec3 b, Vec3 p) {
      Vec3 ab = b.subtract(a);
      double dot = ab.dot(ab);
      if (dot < 1.0E-5) {
         return a;
      } else {
         double t = p.subtract(a).dot(ab) / dot;
         t = Math.max(0.0, Math.min(1.0, t));
         return a.add(ab.scale(t));
      }
   }

   private Vec3 getPointAlongPath(Path path, int startIndex, Vec3 startPos, double distance) {
      double remaining = distance;
      Vec3 currentPos = startPos;

      for (int i = startIndex; i < path.getNodeCount() - 1; i++) {
         Node nNext = path.getNode(i + 1);
         Vec3 nextPos = new Vec3((double)nNext.x + 0.5, (double)nNext.y, (double)nNext.z + 0.5);
         double segLen = currentPos.distanceTo(nextPos);
         if (remaining <= segLen) {
            Vec3 dir = nextPos.subtract(currentPos).normalize();
            return currentPos.add(dir.scale(remaining));
         }

         remaining -= segLen;
         currentPos = nextPos;
      }

      Node last = path.getEndNode();
      return last == null ? currentPos : new Vec3((double)last.x + 0.5, (double)last.y, (double)last.z + 0.5);
   }

   private static record SearchResult(int index, double minDistSq, Vec3 closestPoint) {
   }
}
