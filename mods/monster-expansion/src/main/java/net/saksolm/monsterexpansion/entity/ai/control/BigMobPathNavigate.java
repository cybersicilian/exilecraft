package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

public class BigMobPathNavigate extends GroundPathNavigation {
   private final float mobWidth;
   private final float mobHeight;
   private static final int RECOMPUTE_COOLDOWN_TICKS = 4;
   private static final double RECOMPUTE_MIN_DELTA_SQR = 1.0;
   private double lastRequestedX;
   private double lastRequestedY;
   private double lastRequestedZ;
   private int lastRequestTick = Integer.MIN_VALUE;
   private boolean hasLastRequest = false;
   private static final double MIN_STEERING_LOOKAHEAD_DISTANCE = 1.5;

   public BigMobPathNavigate(Mob pMob, Level pLevel) {
      super(pMob, pLevel);
      this.mobWidth = pMob.getBbWidth();
      this.mobHeight = pMob.getBbHeight();
   }

   public boolean moveTo(double pX, double pY, double pZ, double pSpeed) {
      if (this.hasLastRequest && this.path != null && !this.path.isDone()) {
         double dx = pX - this.lastRequestedX;
         double dy = pY - this.lastRequestedY;
         double dz = pZ - this.lastRequestedZ;
         boolean movedFar = dx * dx + dy * dy + dz * dz > 1.0;
         boolean cooldownElapsed = this.tick - this.lastRequestTick >= 4;
         if (!movedFar && !cooldownElapsed) {
            return true;
         }
      }

      this.lastRequestedX = pX;
      this.lastRequestedY = pY;
      this.lastRequestedZ = pZ;
      this.lastRequestTick = this.tick;
      this.hasLastRequest = true;
      return super.moveTo(pX, pY, pZ, pSpeed);
   }

   protected PathFinder createPathFinder(int pMaxVisitedNodes) {
      this.nodeEvaluator = new BigMobNodeProcessor();
      this.nodeEvaluator.setCanWalkOverFences(true);
      return new PathFinder(this.nodeEvaluator, pMaxVisitedNodes);
   }

   public void tick() {
      if (this.nodeEvaluator instanceof BigMobNodeProcessor bigMobProcessor) {
         bigMobProcessor.setEntitySize(this.mobWidth, this.mobHeight);
      }

      this.tick++;
      if (!this.isDone()) {
         if (this.canUpdatePath()) {
            this.followThePath();
         } else if (this.path != null && !this.path.isDone()) {
            Vec3 currentPos = this.getTempMobPos();
            Vec3 nextPos = this.path.getNextEntityPos(this.mob);
            if (currentPos.y > nextPos.y
               && !this.mob.onGround()
               && Mth.floor(currentPos.x) == Mth.floor(nextPos.x)
               && Mth.floor(currentPos.z) == Mth.floor(nextPos.z)) {
               this.path.advance();
            }
         }
      }
   }

   protected void followThePath() {
      Vec3 entityPos = this.getTempMobPos();
      this.maxDistanceToWaypoint = this.mob.getBbWidth() * 0.8F;
      if (this.path.getNextNodeIndex() < this.path.getNodeCount()) {
         Vec3 nodePos = this.path.getEntityPosAtNode(this.mob, this.path.getNextNodeIndex());
         double dx = entityPos.x - nodePos.x;
         double dz = entityPos.z - nodePos.z;
         if (dx * dx + dz * dz < (double)(this.maxDistanceToWaypoint * this.maxDistanceToWaypoint)) {
            this.path.setNextNodeIndex(this.path.getNextNodeIndex() + 1);
         }
      }

      if (!this.isDone()) {
         Vec3 nextPos = this.path.getNextEntityPos(this.mob);
         this.mob.getMoveControl().setWantedPosition(nextPos.x, nextPos.y, nextPos.z, this.speedModifier);
      }

      this.doStuckDetection(entityPos);
   }

   public Vec3 getSteeringPoint() {
      if (this.path != null && !this.path.isDone()) {
         int index = this.path.getNextNodeIndex();
         Vec3 anchor = this.path.getEntityPosAtNode(this.mob, index);
         double minLookahead = Math.max((double)this.mobWidth, 1.5);
         double minLookaheadSqr = minLookahead * minLookahead;
         Vec3 candidate = anchor;
         int floorY = Mth.floor(anchor.y);

         while (true) {
            double dx = candidate.x - anchor.x;
            double dz = candidate.z - anchor.z;
            int nextIndex = index + 1;
            if (dx * dx + dz * dz >= minLookaheadSqr || nextIndex >= this.path.getNodeCount()) {
               break;
            }

            Vec3 nextCandidate = this.path.getEntityPosAtNode(this.mob, nextIndex);
            if (Mth.floor(nextCandidate.y) != floorY) {
               break;
            }

            index = nextIndex;
            candidate = nextCandidate;
         }

         return this.getTempMobPos().add(candidate.subtract(anchor));
      } else {
         return null;
      }
   }
}
