package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class PathPostProcessor {
   private static final int MAX_SEGMENT_LENGTH = 12;

   public static List<BlockPos> smoothPath(List<BlockPos> rawPath, PathfindingCore core, Level level) {
      if (rawPath.size() < 3) {
         return rawPath;
      } else {
         List<BlockPos> smoothed = new ArrayList<>();
         smoothed.add(rawPath.get(0));
         int currentIdx = 0;

         while (currentIdx < rawPath.size() - 1) {
            boolean foundShortcut = false;

            for (int lookAhead = rawPath.size() - 1; lookAhead > currentIdx; lookAhead--) {
               BlockPos start = rawPath.get(currentIdx);
               BlockPos end = rawPath.get(lookAhead);
               if (lookAhead == currentIdx + 1) {
                  smoothed.add(end);
                  currentIdx = lookAhead;
                  foundShortcut = true;
                  break;
               }

               if (!(Math.sqrt(start.distSqr(end)) > 12.0) && Math.abs(start.getY() - end.getY()) <= 1 && hasSafeLineOfSight(start, end, core)) {
                  smoothed.add(end);
                  currentIdx = lookAhead;
                  foundShortcut = true;
                  break;
               }
            }

            if (!foundShortcut) {
               if (++currentIdx < rawPath.size()) {
                  smoothed.add(rawPath.get(currentIdx));
               }
            }
         }

         return smoothed;
      }
   }

   private static boolean hasSafeLineOfSight(BlockPos start, BlockPos end, PathfindingCore core) {
      if (!castRay(start, end, 0.0, 0.0, core)) {
         return false;
      } else {
         double offset = 0.3;
         if (!castRay(start, end, offset, offset, core)) {
            return false;
         } else if (!castRay(start, end, -offset, -offset, core)) {
            return false;
         } else {
            return !castRay(start, end, offset, -offset, core) ? false : castRay(start, end, -offset, offset, core);
         }
      }
   }

   private static boolean castRay(BlockPos start, BlockPos end, double offX, double offZ, PathfindingCore core) {
      double x = (double)start.getX() + 0.5 + offX;
      double y = (double)start.getY() + 0.5;
      double z = (double)start.getZ() + 0.5 + offZ;
      double dx = (double)end.getX() + 0.5 + offX - x;
      double dy = (double)end.getY() + 0.5 - y;
      double dz = (double)end.getZ() + 0.5 + offZ - z;
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      double steps = distance * 2.0;
      double stepX = dx / steps;
      double stepY = dy / steps;
      double stepZ = dz / steps;

      for (int i = 0; (double)i < steps; i++) {
         int checkX = (int)Math.floor(x);
         int checkY = (int)Math.floor(y);
         int checkZ = (int)Math.floor(z);
         int checkHead = checkY + 1;
         if (core.getBlockTypeSafe(checkX, checkY, checkZ) == 1
            || core.getBlockTypeSafe(checkX, checkY, checkZ) == 3
            || core.getBlockTypeSafe(checkX, checkHead, checkZ) == 1) {
            return false;
         }

         if (core.getBlockTypeSafe(checkX, checkY - 1, checkZ) != 1) {
            return false;
         }

         x += stepX;
         y += stepY;
         z += stepZ;
      }

      return true;
   }
}
