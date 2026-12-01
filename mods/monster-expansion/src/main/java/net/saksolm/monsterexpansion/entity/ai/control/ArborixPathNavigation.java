package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixPathNavigation extends GroundPathNavigation {
   private final ArborixEntity arborix;

   public ArborixPathNavigation(ArborixEntity mob, Level level) {
      super(mob, level);
      this.arborix = mob;
   }

   public Path createPath(BlockPos targetPos, int accuracy) {
      this.requestAsyncPath(targetPos);
      List<Node> nodes = new ArrayList<>();
      BlockPos current = this.mob.blockPosition();
      nodes.add(new Node(current.getX(), current.getY(), current.getZ()));
      nodes.add(new Node(targetPos.getX(), targetPos.getY(), targetPos.getZ()));
      return new Path(nodes, targetPos, true);
   }

   private void requestAsyncPath(BlockPos target) {
      PathfindingCore.getInstance().requestPath(this.mob.blockPosition(), target, result -> {
         if (this.level instanceof ServerLevel sl) {
            sl.getServer().execute(() -> {
               if (this.mob.isAlive() && result.path != null && !result.path.isEmpty()) {
                  List<BlockPos> cleanPath = new ArrayList<>();
                  cleanPath.add(result.path.get(0));

                  for (int i = 1; i < result.path.size(); i++) {
                     if (!result.path.get(i).equals(cleanPath.get(cleanPath.size() - 1))) {
                        cleanPath.add(result.path.get(i));
                     }
                  }

                  Path smartPath = this.convertToVanillaPath(cleanPath, target);
                  this.moveTo(smartPath, this.speedModifier);
                  this.arborix.setHasMomentum(true);
               }
            });
         }
      });
   }

   private Path convertToVanillaPath(List<BlockPos> positions, BlockPos target) {
      List<Node> nodes = new ArrayList<>();

      for (BlockPos pos : positions) {
         Node node = new Node(pos.getX(), pos.getY(), pos.getZ());
         node.type = BlockPathTypes.WALKABLE;
         nodes.add(node);
      }

      return new Path(nodes, target, true);
   }

   protected void followThePath() {
      Vec3 mobPos;
      float var10001;
      label22: {
         mobPos = this.getTempMobPos();
         if (this.mob instanceof ArborixEntity arborix && (arborix.isClimbing() || arborix.isSwim())) {
            var10001 = 0.5F;
            break label22;
         }

         var10001 = 1.0F;
      }

      this.maxDistanceToWaypoint = var10001;
      int nextNodeIndex = this.path.getNextNodeIndex();
      int pathSize = this.path.getNodeCount();
      if (nextNodeIndex < pathSize) {
         Node nextNode = this.path.getNode(nextNodeIndex);
         double distSq = mobPos.distanceToSqr((double)nextNode.x + 0.5, (double)nextNode.y + 0.5, (double)nextNode.z + 0.5);
         if (distSq < (double)(this.maxDistanceToWaypoint * this.maxDistanceToWaypoint)) {
            this.path.advance();
         }
      }
   }

   public boolean canCutCorner(BlockPathTypes type) {
      return false;
   }

   public void stop() {
      this.arborix.resetAiInputs();
      if (!this.arborix.isVehicle()) {
         this.arborix.setHasMomentum(false);
      }

      super.stop();
   }
}
