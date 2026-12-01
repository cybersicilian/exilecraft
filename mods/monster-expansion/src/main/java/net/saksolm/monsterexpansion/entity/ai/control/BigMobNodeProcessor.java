package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.Target;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

public class BigMobNodeProcessor extends WalkNodeEvaluator {
   private static final float LINE_BIAS_STRENGTH = 0.02F;
   private double lineStartX;
   private double lineStartZ;
   private double lineGoalX;
   private double lineGoalZ;
   private boolean hasLine = false;

   public void setEntitySize(float width, float height) {
      this.entityWidth = Mth.floor(width);
      this.entityHeight = Mth.floor(height);
      this.entityDepth = Mth.floor(width);
   }

   public Target getTarget(double x, double y, double z) {
      this.lineGoalX = x;
      this.lineGoalZ = z;
      this.hasLine = true;
      return super.getTarget(x, y, z);
   }

   private void applyLineBias(Node node) {
      if (node != null && this.hasLine) {
         double dirX = this.lineGoalX - this.lineStartX;
         double dirZ = this.lineGoalZ - this.lineStartZ;
         double lineLengthSqr = dirX * dirX + dirZ * dirZ;
         if (!(lineLengthSqr < 1.0E-4)) {
            double toNodeX = (double)node.x + 0.5 - this.lineStartX;
            double toNodeZ = (double)node.z + 0.5 - this.lineStartZ;
            double cross = dirX * toNodeZ - dirZ * toNodeX;
            double perpDistance = Math.abs(cross) / Math.sqrt(lineLengthSqr);
            node.costMalus += (float)(perpDistance * 0.02F);
         }
      }
   }

   public int getNeighbors(Node[] neighbors, Node node) {
      int i = 0;
      int stepUp = 0;
      PathType typeAbove = this.getCachedPathType(node.x, node.y + 1, node.z);
      PathType typeHere = this.getCachedPathType(node.x, node.y, node.z);
      if (this.mob.getPathfindingMalus(typeAbove) >= 0.0F && typeHere != PathType.STICKY_HONEY) {
         stepUp = Mth.floor(Math.max(1.0F, this.mob.maxUpStep()));
      }

      double floorLevel = this.getFloorLevel(new BlockPos(node.x, node.y, node.z));
      Node south = this.findAcceptedNode(node.x, node.y, node.z + 1, stepUp, floorLevel, Direction.SOUTH, typeHere);
      this.applyLineBias(south);
      if (this.isNeighborValid(south, node)) {
         neighbors[i++] = south;
      }

      Node west = this.findAcceptedNode(node.x - 1, node.y, node.z, stepUp, floorLevel, Direction.WEST, typeHere);
      this.applyLineBias(west);
      if (this.isNeighborValid(west, node)) {
         neighbors[i++] = west;
      }

      Node east = this.findAcceptedNode(node.x + 1, node.y, node.z, stepUp, floorLevel, Direction.EAST, typeHere);
      this.applyLineBias(east);
      if (this.isNeighborValid(east, node)) {
         neighbors[i++] = east;
      }

      Node north = this.findAcceptedNode(node.x, node.y, node.z - 1, stepUp, floorLevel, Direction.NORTH, typeHere);
      this.applyLineBias(north);
      if (this.isNeighborValid(north, node)) {
         neighbors[i++] = north;
      }

      Node northWest = this.findAcceptedNode(node.x - 1, node.y, node.z - 1, stepUp, floorLevel, Direction.NORTH, typeHere);
      this.applyLineBias(northWest);
      if (this.isDiagonalValid(node, west, north, northWest)) {
         neighbors[i++] = northWest;
      }

      Node northEast = this.findAcceptedNode(node.x + 1, node.y, node.z - 1, stepUp, floorLevel, Direction.NORTH, typeHere);
      this.applyLineBias(northEast);
      if (this.isDiagonalValid(node, east, north, northEast)) {
         neighbors[i++] = northEast;
      }

      Node southWest = this.findAcceptedNode(node.x - 1, node.y, node.z + 1, stepUp, floorLevel, Direction.SOUTH, typeHere);
      this.applyLineBias(southWest);
      if (this.isDiagonalValid(node, west, south, southWest)) {
         neighbors[i++] = southWest;
      }

      Node southEast = this.findAcceptedNode(node.x + 1, node.y, node.z + 1, stepUp, floorLevel, Direction.SOUTH, typeHere);
      this.applyLineBias(southEast);
      if (this.isDiagonalValid(node, east, south, southEast)) {
         neighbors[i++] = southEast;
      }

      return i;
   }

   /** 1.20.1's four-node diagonal check, which 1.21 split into the corner check and the diagonal node's own check. */
   private boolean isDiagonalValid(Node root, Node xNode, Node zNode, Node diagonal) {
      return this.isDiagonalValid(root, xNode, zNode) && this.isDiagonalValid(diagonal);
   }

   public Node getStart() {
      this.lineStartX = this.mob.getX();
      this.lineStartZ = this.mob.getZ();
      MutableBlockPos mutablePos = new MutableBlockPos();
      int i = this.mob.getBlockY();
      BlockState blockstate = this.currentContext.getBlockState(mutablePos.set(this.mob.getX(), (double)i, this.mob.getZ()));
      if (!this.mob.canStandOnFluid(blockstate.getFluidState())) {
         if (this.canFloat() && this.mob.isInWater()) {
            while (true) {
               if (!blockstate.is(Blocks.WATER) && blockstate.getFluidState() != Fluids.WATER.getSource(false)) {
                  i--;
                  break;
               }

               blockstate = this.currentContext.getBlockState(mutablePos.set(this.mob.getX(), (double)(++i), this.mob.getZ()));
            }
         } else if (this.mob.onGround()) {
            i = Mth.floor(this.mob.getY() + 0.5);
         } else {
            BlockPos blockpos = this.mob.blockPosition();

            while (
               (this.currentContext.getBlockState(blockpos).isAir() || this.currentContext.getBlockState(blockpos).isPathfindable(PathComputationType.LAND))
                  && blockpos.getY() > this.mob.level().getMinBuildHeight()
            ) {
               blockpos = blockpos.below();
            }

            i = blockpos.above().getY();
         }
      } else {
         while (this.mob.canStandOnFluid(blockstate.getFluidState())) {
            blockstate = this.currentContext.getBlockState(mutablePos.set(this.mob.getX(), (double)(++i), this.mob.getZ()));
         }

         i--;
      }

      BlockPos centerPos = this.mob.blockPosition();
      if (!this.canStartAt(mutablePos.set(centerPos.getX(), i, centerPos.getZ()))) {
         AABB aabb = this.mob.getBoundingBox();
         double[][] corners = new double[][]{
            {aabb.minX, aabb.minZ}, {aabb.minX, aabb.maxZ}, {aabb.maxX, aabb.minZ}, {aabb.maxX, aabb.maxZ}
         };
         MutableBlockPos bestCorner = null;
         double bestDistSqr = Double.MAX_VALUE;

         for (double[] corner : corners) {
            MutableBlockPos candidate = new MutableBlockPos();
            candidate.set(corner[0], (double)i, corner[1]);
            if (this.canStartAt(candidate)) {
               double dx = corner[0] - this.mob.getX();
               double dz = corner[1] - this.mob.getZ();
               double distSqr = dx * dx + dz * dz;
               if (distSqr < bestDistSqr) {
                  bestDistSqr = distSqr;
                  bestCorner = candidate;
               }
            }
         }

         if (bestCorner != null) {
            return this.getStartNode(bestCorner);
         }
      }

      return this.getStartNode(new BlockPos(centerPos.getX(), i, centerPos.getZ()));
   }
}
