package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

public class BigMobFlyingPathNavigation extends FlyingPathNavigation {
   public BigMobFlyingPathNavigation(Mob pMob, Level pLevel) {
      super(pMob, pLevel);
      this.setCanOpenDoors(true);
      this.setCanPassDoors(true);
      this.setCanFloat(true);
   }

   protected PathFinder createPathFinder(int pMaxVisitedNodes) {
      this.nodeEvaluator = new BigMobFlyNodeEvaluator();
      this.nodeEvaluator.setCanOpenDoors(true);
      this.nodeEvaluator.setCanPassDoors(true);
      return new PathFinder(this.nodeEvaluator, pMaxVisitedNodes);
   }

   public void tick() {
      if (this.nodeEvaluator instanceof BigMobFlyNodeEvaluator bigMobProcessor) {
         bigMobProcessor.setEntitySize(this.mob.getBbWidth(), this.mob.getBbHeight());
      }

      this.tick++;
      if (!this.isDone()) {
         if (this.canUpdatePath()) {
            this.followThePath();
         } else if (this.path != null && !this.path.isDone()) {
            Vec3 currentPos = this.getTempMobPos();
            Vec3 nextPos = this.path.getNextEntityPos(this.mob);
            double distToNode = currentPos.distanceToSqr(nextPos);
            double tolerance = Math.max(2.0, (double)this.mob.getBbWidth());
            if (distToNode < tolerance * tolerance) {
               this.path.advance();
            }
         }
      }
   }

   protected void followThePath() {
      Vec3 entityPos = this.getTempMobPos();
      this.maxDistanceToWaypoint = this.mob.getBbWidth() * 1.2F;
      if (this.path != null) {
         for (int i = this.path.getNextNodeIndex(); i < this.path.getNodeCount(); i++) {
            Vec3 nodePos = this.path.getEntityPosAtNode(this.mob, i);
            if (entityPos.distanceToSqr(nodePos) < (double)(this.maxDistanceToWaypoint * this.maxDistanceToWaypoint)) {
               this.path.setNextNodeIndex(i + 1);
            }
         }
      }

      if (!this.isDone()) {
         Vec3 nextPos = this.path.getNextEntityPos(this.mob);
         this.mob.getMoveControl().setWantedPosition(nextPos.x, nextPos.y, nextPos.z, this.speedModifier);
      }
   }

   public boolean isStableDestination(BlockPos pPos) {
      return true;
   }
}
