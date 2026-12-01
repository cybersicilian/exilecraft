package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public class AStarPathfinder {
   private static final int MAX_SEARCH_NODES = 45000;
   public boolean debugVerbose = false;
   private static final double HEURISTIC_WEIGHT = 1.0;
   private static final int MAX_DROP_HEIGHT = 10;
   private static final double WALL_HUG_PENALTY = 3.0;
   private static final double HAZARD_PROXIMITY_PENALTY = 8.0;
   private static final double CLIMB_COST_MULTIPLIER = 3.0;
   private static final double CLIMB_TRANSITION_COST = 2.0;
   private static final double DIRECTION_CHANGE_PENALTY = 0.05;
   private static final double ELEVATION_CHANGE_PENALTY = 0.1;
   private static final double ELEVATION_REVERSAL_PENALTY = 0.3;
   private final PathfindingCore core = PathfindingCore.getInstance();

   public List<BlockPos> findPath(BlockPos start, BlockPos target) {
      PriorityQueue<PathNode> openSet = new PriorityQueue<>(
         Comparator.<PathNode>comparingDouble(n -> n.fCost).thenComparingDouble(n -> n.hCost).thenComparingInt(n -> n.x).thenComparingInt(n -> n.z)
      );
      Map<Long, List<PathNode>> nodeCache = new HashMap<>();
      Set<PathNode> closedSet = new HashSet<>();
      PathNode startNode = new PathNode(start.getX(), start.getY(), start.getZ(), null);
      PathNode targetNode = new PathNode(target.getX(), target.getY(), target.getZ(), null);
      startNode.gCost = 0.0;
      startNode.hCost = this.calculateHeuristic(startNode, targetNode, startNode);
      startNode.calculateFCost();
      openSet.add(startNode);
      this.addNodeToCache(nodeCache, startNode);
      if (this.debugVerbose) {
         System.out.println("[ASTAR-DBG] findPath " + start.toShortString() + " -> " + target.toShortString());
         this.dumpBlockContext("[ASTAR-DBG]   START", start.getX(), start.getY(), start.getZ());
         this.dumpBlockContext("[ASTAR-DBG]   END  ", target.getX(), target.getY(), target.getZ());
         boolean startChunkCached = this.core.isChunkCached(start.getX() >> 4, start.getZ() >> 4);
         boolean endChunkCached = this.core.isChunkCached(target.getX() >> 4, target.getZ() >> 4);
         System.out.println("[ASTAR-DBG]   start-chunk cached=" + startChunkCached + "  end-chunk cached=" + endChunkCached);
      }

      int iterations = 0;
      int zeroNeighborCount = 0;
      PathNode closestNode = startNode;
      double closestDist = this.getDistanceSquared(startNode, targetNode);

      while (!openSet.isEmpty()) {
         if (iterations++ > 45000) {
            if (this.debugVerbose) {
               System.out
                  .println(
                     "[ASTAR-DBG] FAIL(node-limit): exhausted 45000 iterations. Closest: "
                        + closestNode.x
                        + ","
                        + closestNode.y
                        + ","
                        + closestNode.z
                        + " distSq="
                        + String.format("%.2f", closestDist)
                        + "  zeroNeighborNodes="
                        + zeroNeighborCount
                        + "  closedSet="
                        + closedSet.size()
                  );
            }

            return null;
         }

         PathNode current = openSet.poll();
         if (!closedSet.contains(current)) {
            closedSet.add(current);
            double distSq = this.getDistanceSquared(current, targetNode);
            if (distSq < closestDist) {
               closestDist = distSq;
               closestNode = current;
            }

            if (distSq < 2.0) {
               if (this.debugVerbose) {
                  System.out.println("[ASTAR-DBG] SUCCESS after " + iterations + " iterations, closedSet=" + closedSet.size());
               }

               List<BlockPos> rawPath = this.retracePath(startNode, current);
               return this.smoothPath(rawPath);
            }

            List<PathNode> neighbors = this.getAdvancedNeighbors(current, nodeCache);
            if (this.debugVerbose && neighbors.isEmpty()) {
               if (++zeroNeighborCount <= 10) {
                  System.out.println("[ASTAR-DBG]   zero-neighbor node: " + current.x + "," + current.y + "," + current.z + " climb=" + current.climbFace);
                  this.dumpBlockContext("[ASTAR-DBG]     ctx", current.x, current.y, current.z);
               }
            }

            for (PathNode neighbor : neighbors) {
               if (!closedSet.contains(neighbor)) {
                  double distCost = current.x != neighbor.x && current.z != neighbor.z ? 1.414 : 1.0;
                  if (current.y != neighbor.y) {
                     distCost = 1.0;
                  }

                  if (neighbor.isJump) {
                     distCost += 0.8;
                  }

                  if (neighbor.isDrop) {
                     distCost += 0.5;
                  }

                  if (this.isWater(neighbor.x, neighbor.y, neighbor.z)) {
                     distCost += 0.2;
                     if (this.hasHorizontalWall(neighbor.x, neighbor.y, neighbor.z)) {
                        distCost += 3.0;
                     }
                  }

                  if (this.isNearHazard(neighbor.x, neighbor.y, neighbor.z)) {
                     distCost += 8.0;
                  }

                  int enclosedSpaces = 0;
                  if (this.isSolid(neighbor.x + 1, neighbor.y, neighbor.z)) {
                     enclosedSpaces++;
                  }

                  if (this.isSolid(neighbor.x - 1, neighbor.y, neighbor.z)) {
                     enclosedSpaces++;
                  }

                  if (this.isSolid(neighbor.x, neighbor.y, neighbor.z + 1)) {
                     enclosedSpaces++;
                  }

                  if (this.isSolid(neighbor.x, neighbor.y, neighbor.z - 1)) {
                     enclosedSpaces++;
                  }

                  if (enclosedSpaces >= 3) {
                     distCost += 6.0;
                  }

                  int terrainY = this.core.getTerrainSurfaceY(neighbor.x, neighbor.z);
                  int surfaceY = this.core.getSurfaceY(neighbor.x, neighbor.z);
                  if (neighbor.y < terrainY - 8) {
                     distCost += 2.0;
                  }

                  if (surfaceY > terrainY && neighbor.y > terrainY + 2) {
                     distCost++;
                  }

                  if (neighbor.climbFace != null) {
                     distCost *= 3.0;
                     if (current.climbFace == null) {
                        distCost += 2.0;
                     }
                  }

                  if (current.parent != null) {
                     int prevDx = current.x - current.parent.x;
                     int prevDz = current.z - current.parent.z;
                     int currDx = neighbor.x - current.x;
                     int currDz = neighbor.z - current.z;
                     if ((prevDx != 0 || prevDz != 0)
                        && (currDx != 0 || currDz != 0)
                        && (prevDx != currDx || prevDz != currDz)
                        && prevDx != 0
                        && currDx != 0
                        && prevDz != 0
                        && currDz != 0) {
                        distCost += 0.05;
                     }

                     int prevDy = current.y - current.parent.y;
                     int currDy = neighbor.y - current.y;
                     if (currDy != 0 && neighbor.climbFace == null && !neighbor.isJump && !neighbor.isDrop) {
                        distCost += 0.1;
                        if (prevDy > 0 && currDy < 0 || prevDy < 0 && currDy > 0) {
                           distCost += 0.3;
                        }
                     }
                  }

                  double newGCost = current.gCost + distCost;
                  if (newGCost < neighbor.gCost) {
                     neighbor.gCost = newGCost;
                     neighbor.hCost = this.calculateHeuristic(neighbor, targetNode, startNode) * 1.0;
                     neighbor.calculateFCost();
                     neighbor.parent = current;
                     openSet.remove(neighbor);
                     openSet.add(neighbor);
                  }
               }
            }
         }
      }

      if (this.debugVerbose) {
         System.out
            .println(
               "[ASTAR-DBG] FAIL(open-exhausted): queue emptied after "
                  + iterations
                  + " iterations. Closest: "
                  + closestNode.x
                  + ","
                  + closestNode.y
                  + ","
                  + closestNode.z
                  + " distSq="
                  + String.format("%.2f", closestDist)
                  + "  zeroNeighborNodes="
                  + zeroNeighborCount
                  + "  closedSet="
                  + closedSet.size()
            );
         System.out.println("[ASTAR-DBG]   closest-node context:");
         this.dumpBlockContext("[ASTAR-DBG]     ", closestNode.x, closestNode.y, closestNode.z);
      }

      return null;
   }

   private void dumpBlockContext(String prefix, int x, int y, int z) {
      String[] dirs = new String[]{"here", "N", "S", "E", "W", "above", "below"};
      int[][] offsets = new int[][]{{0, 0, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
      StringBuilder sb = new StringBuilder(prefix + " [");

      for (int i = 0; i < dirs.length; i++) {
         int bx = x + offsets[i][0];
         int by = y + offsets[i][1];
         int bz = z + offsets[i][2];
         int t = this.core.getBlockTypeSafe(bx, by, bz);

         String name = switch (t) {
            case 0 -> "AIR";
            case 1 -> "SOL";
            case 2 -> "FLD";
            case 3 -> "AVD";
            default -> "UNK";
         };
         sb.append(dirs[i]).append("=").append(name);
         if (i < dirs.length - 1) {
            sb.append(", ");
         }
      }

      sb.append("]  surfaceY=").append(this.core.getSurfaceY(x, z)).append("  terrainY=").append(this.core.getTerrainSurfaceY(x, z));
      System.out.println(sb);
   }

   private List<BlockPos> smoothPath(List<BlockPos> path) {
      if (path != null && path.size() >= 3) {
         List<BlockPos> smoothed = new ArrayList<>();
         smoothed.add(path.get(0));
         int currentIdx = 0;

         while (currentIdx < path.size() - 1) {
            int checkIdx = Math.min(currentIdx + 4, path.size() - 1);

            boolean foundShortcut;
            for (foundShortcut = false; checkIdx > currentIdx + 1; checkIdx--) {
               if (this.canWalkDirectly(path.get(currentIdx), path.get(checkIdx))) {
                  smoothed.add(path.get(checkIdx));
                  currentIdx = checkIdx;
                  foundShortcut = true;
                  break;
               }
            }

            if (!foundShortcut) {
               smoothed.add(path.get(currentIdx + 1));
               currentIdx++;
            }
         }

         return smoothed;
      } else {
         return path;
      }
   }

   private boolean canWalkDirectly(BlockPos start, BlockPos end) {
      if (Math.abs(start.getY() - end.getY()) > 1) {
         return false;
      } else {
         double dx = (double)(end.getX() - start.getX());
         double dz = (double)(end.getZ() - start.getZ());
         double steps = Math.max(Math.abs(dx), Math.abs(dz));
         double xInc = dx / steps;
         double zInc = dz / steps;
         double x = (double)start.getX() + 0.5;
         double z = (double)start.getZ() + 0.5;
         int y = start.getY();

         for (int i = 1; (double)i < steps; i++) {
            x += xInc;
            z += zInc;
            int bx = (int)x;
            int bz = (int)z;
            if (!this.isPassable(bx, y, bz) || !this.isPassable(bx, y + 1, bz)) {
               return false;
            }

            if (!this.isSolid(bx, y - 1, bz) && !this.isSolid(bx, y - 2, bz)) {
               return false;
            }
         }

         return true;
      }
   }

   private void addNodeToCache(Map<Long, List<PathNode>> cache, PathNode node) {
      long key = node.packedPos;
      cache.computeIfAbsent(key, k -> new ArrayList<>()).add(node);
   }

   private PathNode getNode(int x, int y, int z, Direction face, Map<Long, List<PathNode>> cache) {
      long key = BlockPos.asLong(x, y, z);
      List<PathNode> nodes = cache.computeIfAbsent(key, k -> new ArrayList<>());

      for (PathNode existing : nodes) {
         if (existing.x == x && existing.y == y && existing.z == z && existing.climbFace == face) {
            return existing;
         }
      }

      PathNode newNode = new PathNode(x, y, z, face);
      nodes.add(newNode);
      return newNode;
   }

   private List<PathNode> getAdvancedNeighbors(PathNode current, Map<Long, List<PathNode>> nodeCache) {
      List<PathNode> valid = new ArrayList<>();
      if (current.climbFace != null) {
         this.getClimbingNeighbors(current, valid, nodeCache);
         return valid;
      } else {
         boolean inWater = this.isWater(current.x, current.y, current.z);
         if (inWater) {
            int[][] swimDirs = new int[][]{{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1}};

            for (int[] dir : swimDirs) {
               int nx = current.x + dir[0];
               int ny = current.y + dir[1];
               int nz = current.z + dir[2];
               if ((
                     Math.abs(dir[0]) != 1
                        || Math.abs(dir[2]) != 1
                        || !this.isDangerous(current.x + dir[0], current.y, current.z) && !this.isDangerous(current.x, current.y, current.z + dir[2])
                  )
                  && !this.isSolid(nx, ny, nz)
                  && !this.isSolid(nx, ny + 1, nz)) {
                  valid.add(this.getNode(nx, ny, nz, null, nodeCache));
               }
            }

            if (!this.isWater(current.x, current.y + 1, current.z)) {
               for (int[] d : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
                  int nx = current.x + d[0];
                  int nz = current.z + d[1];
                  if (this.isSolid(nx, current.y, nz) && this.isPassable(nx, current.y + 1, nz) && this.isPassable(nx, current.y + 2, nz)) {
                     valid.add(this.getNode(nx, current.y + 1, nz, null, nodeCache));
                  }
               }
            }
         } else {
            int[][] dirs = new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

            for (int[] dirx : dirs) {
               int dx = dirx[0];
               int dz = dirx[1];
               int nx = current.x + dx;
               int nz = current.z + dz;
               int ny = current.y;
               boolean isDiagonal = dx != 0 && dz != 0;
               if (!isDiagonal && this.isSolid(nx, ny, nz) && this.isSolid(nx, ny + 1, nz)) {
                  Direction moveDir = Direction.fromDelta(dx, 0, dz);
                  if (moveDir != null) {
                     valid.add(this.getNode(current.x, current.y, current.z, moveDir, nodeCache));
                  }
               }

               if (this.isPassable(nx, ny, nz) && this.isPassable(nx, ny + 1, nz)) {
                  if (this.isSolid(nx, ny - 1, nz)) {
                     if (!isDiagonal
                        || !this.isDangerous(current.x + dx, ny, current.z)
                           && !this.isDangerous(current.x, ny, current.z + dz)
                           && !this.isDangerous(current.x + dx, ny + 1, current.z)
                           && !this.isDangerous(current.x, ny + 1, current.z + dz)) {
                        valid.add(this.getNode(nx, ny, nz, null, nodeCache));
                     }
                     continue;
                  }

                  if (this.isWater(nx, ny - 1, nz)) {
                     valid.add(this.getNode(nx, ny - 1, nz, null, nodeCache));
                  }
               }

               if (this.isPassable(current.x, ny + 2, current.z)
                  && this.isPassable(current.x, ny + 3, current.z)
                  && this.isSolid(nx, ny, nz)
                  && this.isPassable(nx, ny + 1, nz)
                  && this.isPassable(nx, ny + 2, nz)
                  && this.isPassable(nx, ny + 3, nz)) {
                  if (!isDiagonal
                     || !this.isDangerous(current.x + dx, ny + 1, current.z)
                        && !this.isDangerous(current.x, ny + 1, current.z + dz)
                        && !this.isDangerous(current.x + dx, ny + 2, current.z)
                        && !this.isDangerous(current.x, ny + 2, current.z + dz)) {
                     PathNode jump = this.getNode(nx, ny + 1, nz, null, nodeCache);
                     jump.isJump = true;
                     valid.add(jump);
                  }
               } else if (this.isPassable(nx, ny, nz) && this.isPassable(nx, ny + 1, nz)) {
                  for (int drop = 1; drop <= 10; drop++) {
                     int targetY = ny - drop;
                     if (this.isSolid(nx, targetY - 1, nz) || this.isWater(nx, targetY - 1, nz)) {
                        if (this.isPassable(nx, targetY, nz) && this.isPassable(nx, targetY + 1, nz)) {
                           PathNode dropNode = this.getNode(nx, targetY, nz, null, nodeCache);
                           dropNode.isDrop = true;
                           valid.add(dropNode);
                        }
                        break;
                     }

                     if (!this.isPassable(nx, targetY, nz)) {
                        break;
                     }

                     if (this.isWater(nx, targetY, nz)) {
                        if (this.isPassable(nx, targetY + 1, nz)) {
                           valid.add(this.getNode(nx, targetY, nz, null, nodeCache));
                        }
                        break;
                     }
                  }
               }
            }
         }

         return valid;
      }
   }

   private void getClimbingNeighbors(PathNode current, List<PathNode> valid, Map<Long, List<PathNode>> nodeCache) {
      Direction face = current.climbFace;
      int x = current.x;
      int y = current.y;
      int z = current.z;
      BlockPos myPos = new BlockPos(x, y, z);
      BlockPos wallPos = myPos.relative(face);
      if (this.isPassable(x, y + 1, z) && this.isSolid(wallPos.getX(), y + 1, wallPos.getZ())) {
         valid.add(this.getNode(x, y + 1, z, face, nodeCache));
      } else if (this.isPassable(x, y + 1, z)
         && this.isPassable(wallPos.getX(), y + 1, wallPos.getZ())
         && this.isPassable(wallPos.getX(), y + 2, wallPos.getZ())) {
         valid.add(this.getNode(wallPos.getX(), y + 1, wallPos.getZ(), null, nodeCache));
      }

      if (this.isPassable(x, y - 1, z)) {
         if (this.isSolid(wallPos.getX(), y - 1, wallPos.getZ())) {
            valid.add(this.getNode(x, y - 1, z, face, nodeCache));
         } else if (this.isSolid(x, y - 2, z)) {
            valid.add(this.getNode(x, y - 1, z, null, nodeCache));
         }
      } else if (this.isSolid(x, y - 1, z)) {
         valid.add(this.getNode(x, y, z, null, nodeCache));
      }

      Direction left = face.getClockWise();
      Direction right = face.getCounterClockWise();
      this.checkClimbStrafe(current, left, face, valid, nodeCache);
      this.checkClimbStrafe(current, right, face, valid, nodeCache);
   }

   private void checkClimbStrafe(PathNode current, Direction moveDir, Direction wallFace, List<PathNode> valid, Map<Long, List<PathNode>> nodeCache) {
      int nx = current.x + moveDir.getStepX();
      int nz = current.z + moveDir.getStepZ();
      if (this.isPassable(nx, current.y, nz)) {
         BlockPos newPos = new BlockPos(nx, current.y, nz);
         BlockPos newWallPos = newPos.relative(wallFace);
         if (this.isSolid(newWallPos.getX(), newWallPos.getY(), newWallPos.getZ())) {
            valid.add(this.getNode(nx, current.y, nz, wallFace, nodeCache));
         }
      }
   }

   private boolean hasHorizontalWall(int x, int y, int z) {
      if (this.isSolid(x + 1, y, z)) {
         return true;
      } else if (this.isSolid(x - 1, y, z)) {
         return true;
      } else {
         return this.isSolid(x, y, z + 1) ? true : this.isSolid(x, y, z - 1);
      }
   }

   private boolean isNearHazard(int x, int y, int z) {
      if (this.core.getBlockTypeSafe(x + 1, y, z) == 3) {
         return true;
      } else if (this.core.getBlockTypeSafe(x - 1, y, z) == 3) {
         return true;
      } else if (this.core.getBlockTypeSafe(x, y, z + 1) == 3) {
         return true;
      } else if (this.core.getBlockTypeSafe(x, y, z - 1) == 3) {
         return true;
      } else if (this.core.getBlockTypeSafe(x + 1, y - 1, z) == 3) {
         return true;
      } else if (this.core.getBlockTypeSafe(x - 1, y - 1, z) == 3) {
         return true;
      } else {
         return this.core.getBlockTypeSafe(x, y - 1, z + 1) == 3 ? true : this.core.getBlockTypeSafe(x, y - 1, z - 1) == 3;
      }
   }

   private boolean isPassable(int x, int y, int z) {
      return this.core.getBlockTypeSafe(x, y, z) == 0;
   }

   private boolean isSolid(int x, int y, int z) {
      int t = this.core.getBlockTypeSafe(x, y, z);
      return t == 1 || t == 4;
   }

   private boolean isDangerous(int x, int y, int z) {
      int t = this.core.getBlockTypeSafe(x, y, z);
      return t == 1 || t == 3 || t == 4;
   }

   private boolean isWater(int x, int y, int z) {
      return this.core.getBlockTypeSafe(x, y, z) == 2;
   }

   private double getDistanceSquared(PathNode a, PathNode b) {
      return (double)((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z));
   }

   private double calculateHeuristic(PathNode node, PathNode target, PathNode start) {
      double h = Math.sqrt(Math.pow((double)(node.x - target.x), 2.0) + Math.pow((double)(node.y - target.y), 2.0) + Math.pow((double)(node.z - target.z), 2.0));
      double dx1 = (double)(node.x - target.x);
      double dz1 = (double)(node.z - target.z);
      double dx2 = (double)(start.x - target.x);
      double dz2 = (double)(start.z - target.z);
      double cross = Math.abs(dx1 * dz2 - dz1 * dx2);
      double targetYDiff = (double)Math.abs(node.y - target.y);
      int surfaceY = this.core.getSurfaceY(node.x, node.z);
      double terrainPenalty = 0.0;
      if (node.y < surfaceY - 10) {
         terrainPenalty = 0.5;
      }

      return h + cross * 0.001 + targetYDiff * 0.1 + terrainPenalty;
   }

   private List<BlockPos> retracePath(PathNode start, PathNode end) {
      List<BlockPos> path = new ArrayList<>();
      PathNode current = end;

      while (current != null) {
         path.add(current.toPos());
         if (current == start) {
            break;
         }

         current = current.parent;
         if (path.size() > 5000) {
            break;
         }
      }

      Collections.reverse(path);
      return path;
   }

   public boolean isSafeStart(BlockPos pos) {
      if (!this.isPassable(pos.getX(), pos.getY(), pos.getZ())) {
         return false;
      } else {
         return !this.isSolid(pos.getX(), pos.getY() - 1, pos.getZ()) && !this.isWater(pos.getX(), pos.getY(), pos.getZ())
            ? false
            : !this.isSolid(pos.getX(), pos.getY() + 1, pos.getZ());
      }
   }

   public BlockPos findNearestSafeSpot(BlockPos start, BlockPos biasTowards) {
      Queue<BlockPos> q = new LinkedList<>();
      Set<BlockPos> visited = new HashSet<>();
      q.add(start);
      visited.add(start);
      int limit = 50;
      Comparator<BlockPos> bias = Comparator.comparingDouble(b -> b.distSqr(biasTowards));

      while (!q.isEmpty() && limit-- > 0) {
         BlockPos current = q.poll();
         if (this.isSafeStart(current)) {
            return current;
         }

         List<BlockPos> neighbors = new ArrayList<>();

         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  if (dx != 0 || dy != 0 || dz != 0) {
                     neighbors.add(current.offset(dx, dy, dz));
                  }
               }
            }
         }

         neighbors.sort(bias);

         for (BlockPos n : neighbors) {
            if (visited.add(n)) {
               q.add(n);
            }
         }
      }

      return null;
   }
}
