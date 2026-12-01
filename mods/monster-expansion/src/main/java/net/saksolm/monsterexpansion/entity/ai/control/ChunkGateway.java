package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.Objects;
import net.minecraft.core.BlockPos;

public class ChunkGateway {
   public final BlockPos worldPos;
   public final int chunkX;
   public final int chunkZ;
   public final int targetChunkX;
   public final int targetChunkZ;

   public ChunkGateway(BlockPos worldPos, int cx, int cz, int tcx, int tcz) {
      this.worldPos = worldPos;
      this.chunkX = cx;
      this.chunkZ = cz;
      this.targetChunkX = tcx;
      this.targetChunkZ = tcz;
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         ChunkGateway that = (ChunkGateway)o;
         return Objects.equals(this.worldPos, that.worldPos) && this.targetChunkX == that.targetChunkX && this.targetChunkZ == that.targetChunkZ;
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.worldPos, this.targetChunkX, this.targetChunkZ);
   }
}
