package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;

public class AdvancedPathGoal extends Goal {
   private final Mob mob;
   private final double speedModifier;
   private final float stopDistanceSq;
   private BlockPos targetPos;
   private List<BlockPos> currentPath;
   private int pathIndex;
   private boolean isCalculating;
   private boolean hasPath;
   private final HierarchicalPathfinder solver;

   public AdvancedPathGoal(Mob mob, double speed, float stopDist) {
      this.mob = mob;
      this.speedModifier = speed;
      this.stopDistanceSq = stopDist * stopDist;
      this.solver = new HierarchicalPathfinder();
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public void setTarget(BlockPos pos) {
      this.targetPos = pos;
      this.hasPath = false;
      this.isCalculating = false;
      this.currentPath = null;
   }

   public boolean canUse() {
      return this.targetPos != null && !this.hasPath && !this.isCalculating;
   }

   public void start() {
      this.isCalculating = true;
      BlockPos startPos = this.mob.blockPosition();
      PathfindingCore.getInstance().requestPath(startPos, this.targetPos, result -> {
         if (this.mob.level() instanceof ServerLevel serverLevel) {
            serverLevel.getServer().execute(() -> {
               if (result.success) {
                  List<BlockPos> calculatedPath = this.solver.findPath(startPos, this.targetPos);
                  if (calculatedPath != null && !calculatedPath.isEmpty()) {
                     this.currentPath = calculatedPath;
                     this.pathIndex = 0;
                     this.hasPath = true;
                  }
               }

               this.isCalculating = false;
            });
         }
      });
   }

   public boolean canContinueToUse() {
      return this.hasPath && this.currentPath != null && this.pathIndex < this.currentPath.size();
   }

   public void tick() {
      if (!this.isCalculating && this.currentPath != null) {
         if (this.pathIndex >= this.currentPath.size()) {
            this.hasPath = false;
         } else {
            BlockPos nextNode = this.currentPath.get(this.pathIndex);
            if (this.mob.tickCount % 5 == 0 && this.mob.level() instanceof ServerLevel sl) {
               sl.sendParticles(
                  ParticleTypes.ELECTRIC_SPARK,
                  (double)nextNode.getX() + 0.5,
                  (double)nextNode.getY() + 0.5,
                  (double)nextNode.getZ() + 0.5,
                  1,
                  0.0,
                  0.0,
                  0.0,
                  0.0
               );
            }

            double distSq = this.mob.distanceToSqr((double)nextNode.getX() + 0.5, (double)nextNode.getY(), (double)nextNode.getZ() + 0.5);
            if (distSq < 1.0) {
               this.pathIndex++;
            } else {
               this.mob
                  .getMoveControl()
                  .setWantedPosition((double)nextNode.getX() + 0.5, (double)nextNode.getY(), (double)nextNode.getZ() + 0.5, this.speedModifier);
               if ((double)nextNode.getY() > this.mob.getY() + 0.6) {
                  this.mob.getJumpControl().jump();
               }
            }
         }
      } else {
         this.mob.getNavigation().stop();
      }
   }
}
