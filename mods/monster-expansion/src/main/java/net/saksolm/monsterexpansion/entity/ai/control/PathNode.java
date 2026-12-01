package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PathNode implements Comparable<PathNode> {
   public final long packedPos;
   public final int x;
   public final int y;
   public final int z;
   @Nullable
   public final Direction climbFace;
   public double gCost = Double.MAX_VALUE;
   public double hCost = 0.0;
   public double fCost = 0.0;
   public PathNode parent = null;
   public boolean isJump = false;
   public boolean isDrop = false;

   public PathNode(int x, int y, int z) {
      this(x, y, z, null);
   }

   public PathNode(int x, int y, int z, @Nullable Direction climbFace) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.climbFace = climbFace;
      this.packedPos = BlockPos.asLong(x, y, z);
   }

   public void calculateFCost() {
      this.fCost = this.gCost + this.hCost;
   }

   public int compareTo(@NotNull PathNode other) {
      if (this.fCost < other.fCost) {
         return -1;
      } else {
         return this.fCost > other.fCost ? 1 : 0;
      }
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         PathNode pathNode = (PathNode)o;
         return this.packedPos == pathNode.packedPos && this.climbFace == pathNode.climbFace;
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      int faceHash = this.climbFace == null ? -1 : this.climbFace.ordinal();
      int posHash = (int)(this.packedPos ^ this.packedPos >>> 32);
      return 31 * posHash + faceHash;
   }

   public BlockPos toPos() {
      return BlockPos.of(this.packedPos);
   }
}
