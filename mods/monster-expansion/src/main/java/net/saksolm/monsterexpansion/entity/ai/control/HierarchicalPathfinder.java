package net.saksolm.monsterexpansion.entity.ai.control;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

public class HierarchicalPathfinder {
   private final AStarPathfinder localSolver = new AStarPathfinder();
   private final PathfindingCore core = PathfindingCore.getInstance();
   private static final boolean VERBOSE = false;

   public List<BlockPos> findPath(BlockPos start, BlockPos end) {
      if (start != null && end != null) {
         double distSq = start.distSqr(end);
         if (distSq < 4096.0) {
            return this.localSolver.findPath(start, end);
         } else {
            ChunkPos startC = new ChunkPos(start);
            ChunkPos endC = new ChunkPos(end);
            if (!this.core.isChunkCached(startC.x, startC.z)) {
               return null;
            } else {
               List<ChunkPos> chunkPath = this.findChunkPath(startC, endC);
               if (chunkPath != null && !chunkPath.isEmpty()) {
                  ChunkPos actualFinalChunk = chunkPath.get(chunkPath.size() - 1);
                  if (!actualFinalChunk.equals(endC)) {
                     BlockPos safeFallback = this.findSafeGoalTowards(actualFinalChunk, end, start.getY());
                     if (safeFallback != null) {
                        if (safeFallback.distSqr(start) < 4.0) {
                           return null;
                        }

                        end = safeFallback;
                     } else {
                        end = new BlockPos(actualFinalChunk.getMinBlockX() + 8, start.getY(), actualFinalChunk.getMinBlockZ() + 8);
                     }
                  }

                  List<BlockPos> waypoints = new ArrayList<>();
                  waypoints.add(start);
                  boolean truncated = false;

                  for (int i = 0; i < chunkPath.size() - 1; i++) {
                     ChunkPos current = chunkPath.get(i);
                     ChunkPos next = chunkPath.get(i + 1);
                     int searchY = waypoints.get(waypoints.size() - 1).getY();
                     BlockPos gateway = this.findRobustGateway(current, next, searchY);
                     if (gateway == null) {
                        BlockPos stopPoint = this.findSafeGoalInChunk(current, searchY);
                        if (stopPoint != null) {
                           waypoints.add(stopPoint);
                           end = stopPoint;
                        }

                        truncated = true;
                        break;
                     }

                     waypoints.add(gateway);
                  }

                  if (!truncated) {
                     waypoints.add(end);
                  }

                  List<BlockPos> finalPath = new ArrayList<>();

                  for (int i = 0; i < waypoints.size() - 1; i++) {
                     BlockPos p1 = waypoints.get(i);
                     BlockPos p2 = waypoints.get(i + 1);
                     this.localSolver.debugVerbose = false;
                     List<BlockPos> segment = this.localSolver.findPath(p1, p2);
                     this.localSolver.debugVerbose = false;
                     if (segment == null) {
                        int walkableAlts = 0;
                        int nonWalkableAlts = 0;
                        boolean recovered = false;

                        label111:
                        for (int dy = -2; dy <= 2; dy++) {
                           for (int dx = -2; dx <= 2; dx++) {
                              for (int dz = -2; dz <= 2; dz++) {
                                 if (dx != 0 || dy != 0 || dz != 0) {
                                    BlockPos alt = p2.offset(dx, dy, dz);
                                    boolean walkable = this.isWalkable(alt.getX(), alt.getY(), alt.getZ());
                                    if (!walkable) {
                                       nonWalkableAlts++;
                                    } else {
                                       walkableAlts++;
                                       this.localSolver.debugVerbose = false;
                                       segment = this.localSolver.findPath(p1, alt);
                                       this.localSolver.debugVerbose = false;
                                       if (segment != null) {
                                          List<BlockPos> bridgeSegment = this.localSolver.findPath(alt, p2);
                                          if (bridgeSegment != null && !bridgeSegment.isEmpty()) {
                                             segment.addAll(bridgeSegment.subList(1, bridgeSegment.size()));
                                          } else {
                                             segment.add(p2);
                                          }

                                          recovered = true;
                                          break label111;
                                       }
                                    }
                                 }
                              }
                           }
                        }

                        if (!recovered) {
                           if (finalPath.isEmpty()) {
                              return null;
                           }

                           return finalPath;
                        }
                     }

                     if (i > 0 && !finalPath.isEmpty()) {
                        finalPath.remove(finalPath.size() - 1);
                     }

                     finalPath.addAll(segment);
                  }

                  return finalPath;
               } else {
                  return null;
               }
            }
         }
      } else {
         return null;
      }
   }

   private List<ChunkPos> findChunkPath(ChunkPos startC, ChunkPos endC) {
      PriorityQueue<HierarchicalPathfinder.ChunkNode> open = new PriorityQueue<>();
      Map<Long, HierarchicalPathfinder.ChunkNode> allNodes = new HashMap<>();
      HierarchicalPathfinder.ChunkNode startNode = new HierarchicalPathfinder.ChunkNode(startC.x, startC.z);
      startNode.g = 0.0;
      startNode.h = this.calculateChunkHeuristic(startC.x, startC.z, endC.x, endC.z, startC.x, startC.z);
      startNode.f = startNode.h;
      startNode.isCached = true;
      open.add(startNode);
      allNodes.put(startC.toLong(), startNode);
      HierarchicalPathfinder.ChunkNode bestNode = startNode;
      double minH = startNode.h;
      int maxOps = 8000;
      int explored = 0;
      int exploredUncached = 0;
      int[][] dirs = new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
      double UNCACHED_PENALTY = 0.5;

      while (!open.isEmpty() && maxOps-- > 0) {
         HierarchicalPathfinder.ChunkNode current = open.poll();
         explored++;
         if (!current.isCached) {
            exploredUncached++;
         }

         if (current.h < minH) {
            minH = current.h;
            bestNode = current;
         }

         if (current.x == endC.x && current.z == endC.z) {
            return this.reconstructChunkPath(current);
         }

         for (int[] d : dirs) {
            int nx = current.x + d[0];
            int nz = current.z + d[1];
            boolean neighborCached = this.core.isChunkCached(nx, nz);
            long key = ChunkPos.asLong(nx, nz);
            HierarchicalPathfinder.ChunkNode neighbor = allNodes.computeIfAbsent(key, k -> {
               HierarchicalPathfinder.ChunkNode n = new HierarchicalPathfinder.ChunkNode(nx, nz);
               n.isCached = neighborCached;
               return n;
            });
            boolean isDiagonal = d[0] != 0 && d[1] != 0;
            double baseCost = isDiagonal ? 1.414 : 1.0;
            double terrainPenalty = 0.0;
            if (neighborCached && current.isCached) {
               int currentY = this.core.getSurfaceY(current.x * 16 + 8, current.z * 16 + 8);
               int neighborY = this.core.getSurfaceY(nx * 16 + 8, nz * 16 + 8);
               if (currentY > -64 && neighborY > -64) {
                  int yDiff = Math.abs(currentY - neighborY);
                  if (yDiff > 4) {
                     terrainPenalty = (double)yDiff * 2.0;
                  }
               }
            }

            double moveCost = baseCost + (neighborCached ? 0.0 : UNCACHED_PENALTY) + terrainPenalty;
            double newG = current.g + moveCost;
            if (newG < neighbor.g) {
               open.remove(neighbor);
               neighbor.g = newG;
               neighbor.h = this.calculateChunkHeuristic(nx, nz, endC.x, endC.z, startC.x, startC.z);
               neighbor.f = neighbor.g + neighbor.h;
               neighbor.parent = current;
               open.add(neighbor);
            }
         }
      }

      return bestNode != null && !bestNode.equals(startNode) ? this.reconstructChunkPath(bestNode) : null;
   }

   private double calculateChunkHeuristic(int x, int z, int tx, int tz, int sx, int sz) {
      double dist = (double)(Math.abs(x - tx) + Math.abs(z - tz));
      double dx1 = (double)(x - tx);
      double dz1 = (double)(z - tz);
      double dx2 = (double)(sx - tx);
      double dz2 = (double)(sz - tz);
      double cross = Math.abs(dx1 * dz2 - dz1 * dx2);
      return dist + cross * 0.001;
   }

   private List<ChunkPos> reconstructChunkPath(HierarchicalPathfinder.ChunkNode end) {
      List<ChunkPos> path = new ArrayList<>();

      for (HierarchicalPathfinder.ChunkNode current = end; current != null; current = current.parent) {
         path.add(new ChunkPos(current.x, current.z));
      }

      Collections.reverse(path);
      return path;
   }

   private BlockPos findRobustGateway(ChunkPos from, ChunkPos to, int approximateY) {
      int dirX = to.x - from.x;
      int dirZ = to.z - from.z;
      int startX;
      int endX;
      int startZ;
      int endZ;
      if (dirX != 0) {
         int edgeX = dirX > 0 ? from.getMaxBlockX() : from.getMinBlockX();
         startX = edgeX;
         endX = edgeX;
         startZ = from.getMinBlockZ();
         endZ = from.getMaxBlockZ();
      } else {
         int edgeZ = dirZ > 0 ? from.getMaxBlockZ() : from.getMinBlockZ();
         startZ = edgeZ;
         endZ = edgeZ;
         startX = from.getMinBlockX();
         endX = from.getMaxBlockX();
      }

      int yMin = -60;
      int yMax = 319;
      BlockPos bestGateway = null;
      double bestScore = Double.MAX_VALUE;
      double centerX = (double)(startX + endX) / 2.0;
      double centerZ = (double)(startZ + endZ) / 2.0;
      BlockPos targetHint = new BlockPos(to.getMiddleBlockX(), approximateY, to.getMiddleBlockZ());
      int checkSurfaceY = this.core.getSurfaceY((int)centerX, (int)centerZ);
      boolean startingUnderground = approximateY < checkSurfaceY - 8;
      int candidates = 0;

      for (int x = startX; x <= endX; x++) {
         for (int z = startZ; z <= endZ; z++) {
            int localSurfaceY = this.core.getSurfaceY(x, z);
            int searchStart;
            int searchEnd;
            if (!startingUnderground) {
               searchStart = Math.min(yMax, Math.max(approximateY, localSurfaceY) + 5);
               searchEnd = Math.max(yMin, localSurfaceY - 3);
            } else {
               searchStart = Math.min(yMax, approximateY + 12);
               searchEnd = Math.max(yMin, approximateY - 12);
            }

            for (int y = searchStart; y >= searchEnd; y--) {
               if (startingUnderground || y <= localSurfaceY + 2 || this.core.getBlockTypeSafe(x, y - 1, z) != 0) {
                  HierarchicalPathfinder.GatewayCandidate candidate = this.evaluateGatewayCandidate(
                     x, y, z, dirX, dirZ, approximateY, targetHint, centerX, centerZ, startingUnderground
                  );
                  if (candidate != null) {
                     candidates++;
                     if (candidate.score < bestScore) {
                        bestScore = candidate.score;
                        bestGateway = candidate.pos;
                     }
                  }
               }
            }
         }
      }

      if (bestGateway == null || bestScore > 500.0) {
         int expandedSearchRadius = startingUnderground ? 30 : 15;

         for (int x = startX; x <= endX; x++) {
            for (int z = startZ; z <= endZ; z++) {
               int localSurfaceY = this.core.getSurfaceY(x, z);
               int searchStart = Math.min(yMax, approximateY + expandedSearchRadius);
               int searchEnd = Math.max(yMin, approximateY - expandedSearchRadius);
               if (!startingUnderground) {
                  searchEnd = Math.max(yMin, localSurfaceY - 5);
               }

               for (int yx = searchStart; yx >= searchEnd; yx--) {
                  if ((yx > approximateY + 10 || yx < approximateY - 10 || startingUnderground)
                     && (!startingUnderground || yx > approximateY + 12 || yx < approximateY - 12)) {
                     HierarchicalPathfinder.GatewayCandidate candidate = this.evaluateGatewayCandidate(
                        x, yx, z, dirX, dirZ, approximateY, targetHint, centerX, centerZ, startingUnderground
                     );
                     if (candidate != null) {
                        candidates++;
                        candidate.score += 100.0;
                        if (candidate.score < bestScore) {
                           bestScore = candidate.score;
                           bestGateway = candidate.pos;
                        }
                     }
                  }
               }
            }
         }
      }

      if (bestGateway == null && candidates == 0) {
         for (int x = startX; x <= endX; x++) {
            for (int z = startZ; z <= endZ; z++) {
               int localSurfaceY = this.core.getSurfaceY(x, z);

               for (int yxx = Math.min(yMax, localSurfaceY + 10); yxx >= yMin; yxx--) {
                  if (this.isWalkable(x, yxx, z)) {
                     int nx = x + dirX;
                     int nz = z + dirZ;
                     boolean canConnect = false;

                     for (int dy = -2; dy <= 2; dy++) {
                        if (this.isWalkable(nx, yxx + dy, nz)) {
                           canConnect = true;
                           break;
                        }
                     }

                     if (canConnect) {
                        return new BlockPos(x, yxx, z);
                     }
                  }
               }
            }
         }
      }

      return bestGateway;
   }

   private HierarchicalPathfinder.GatewayCandidate evaluateGatewayCandidate(
      int x, int y, int z, int dirX, int dirZ, int approximateY, BlockPos targetHint, double centerX, double centerZ, boolean startingUnderground
   ) {
      if (!this.isWalkable(x, y, z)) {
         return null;
      } else {
         boolean connectionSafe = false;
         int nx = x + dirX;
         int nz = z + dirZ;
         int[] offsets = new int[]{0, 1, -1};

         for (int offset : offsets) {
            int cx;
            int cz;
            if (dirX != 0) {
               cx = nx;
               cz = z + offset;
            } else {
               cx = x + offset;
               cz = nz;
            }

            if (this.isWalkable(cx, y, cz)) {
               connectionSafe = true;
               break;
            }

            if (this.isWalkable(cx, y + 1, cz)) {
               connectionSafe = true;
               break;
            }

            if (this.isWalkable(cx, y - 1, cz)) {
               connectionSafe = true;
               break;
            }
         }

         if (!connectionSafe) {
            return null;
         } else {
            int surfaceY = this.core.getSurfaceY(x, z);
            double distToTarget = Math.sqrt(Math.pow((double)(x - targetHint.getX()), 2.0) + Math.pow((double)(z - targetHint.getZ()), 2.0));
            double verticalDelta = (double)Math.abs(y - approximateY);
            double distFromCenter = Math.abs((double)x - centerX) + Math.abs((double)z - centerZ);
            boolean isSurfaceNode = Math.abs(surfaceY - y) <= 2;
            boolean hasCeiling = this.core.getBlockTypeSafe(x, y + 2, z) == 1;
            double score = distToTarget * 0.1 + verticalDelta * 2.0 + distFromCenter * 0.5;
            if (verticalDelta > 10.0) {
               score += 200.0;
            }

            int depth = surfaceY - y;
            boolean isCloseToCurrent = verticalDelta <= 6.0;
            if (!startingUnderground && isSurfaceNode && !hasCeiling) {
               score -= 50.0;
            }

            boolean inDeepCave = depth > 10;
            if (depth > 8) {
               if (startingUnderground) {
                  if (isCloseToCurrent) {
                     score += 5.0;
                  } else {
                     score += 100.0;
                     score += (double)depth * 2.0;
                  }
               } else {
                  score += 2000.0;
                  score += (double)depth * 20.0;
               }
            } else if (hasCeiling && !startingUnderground) {
               score += 1500.0;
            } else if (depth > 3) {
               if (!startingUnderground && !isCloseToCurrent) {
                  score += 150.0;
               } else {
                  score += 30.0;
               }
            } else if (depth < -2) {
               score += 50.0;
            } else {
               score -= 20.0;
            }

            int walls = 0;
            int[][] adj = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

            for (int[] a : adj) {
               int nx_adj = x + a[0];
               int nz_adj = z + a[1];
               if (this.core.getBlockTypeSafe(nx_adj, y, nz_adj) == 1 || this.core.getBlockTypeSafe(nx_adj, y + 1, nz_adj) == 1) {
                  walls++;
               }
            }

            if (!inDeepCave && !hasCeiling) {
               if (walls > 0) {
                  score += 8.0 * (double)walls;
               }

               if (walls >= 3) {
                  score += 40.0;
               }
            } else {
               if (walls > 0) {
                  score += 60.0 * (double)walls;
               }

               if (walls >= 3) {
                  score += 500.0;
               }

               if (!startingUnderground) {
                  score += 500.0;
               }
            }

            int drops = 0;

            for (int[] ax : adj) {
               int nx_adj = x + ax[0];
               int nz_adj = z + ax[1];
               if (this.core.getBlockTypeSafe(nx_adj, y - 1, nz_adj) == 0) {
                  drops++;
               }
            }

            if (drops > 0) {
               score += 40.0 * (double)drops;
            }

            if (this.core.getBlockTypeSafe(x, y + 2, z) == 1) {
               score += 50.0;
            }

            return new HierarchicalPathfinder.GatewayCandidate(new BlockPos(x, y, z), score);
         }
      }
   }

   private BlockPos findSafeGoalTowards(ChunkPos chunk, BlockPos globalTarget, int idealY) {
      if (globalTarget == null) {
         return this.findSafeGoalInChunk(chunk, idealY);
      } else {
         int minX = chunk.getMinBlockX();
         int maxX = chunk.getMaxBlockX();
         int minZ = chunk.getMinBlockZ();
         int maxZ = chunk.getMaxBlockZ();
         BlockPos best = null;
         double minDst = Double.MAX_VALUE;

         for (int yOffset = 0; yOffset < 64; yOffset++) {
            int y = idealY + (yOffset % 2 == 0 ? yOffset / 2 : -(yOffset / 2 + 1));
            if (y >= -64 && y <= 310) {
               for (int x = minX; x <= maxX; x++) {
                  for (int z = minZ; z <= maxZ; z++) {
                     if ((x == minX || x == maxX || z == minZ || z == maxZ) && this.isWalkable(x, y, z)) {
                        double d = (double)(
                           (x - globalTarget.getX()) * (x - globalTarget.getX()) + (z - globalTarget.getZ()) * (z - globalTarget.getZ())
                        );
                        if (d < minDst) {
                           minDst = d;
                           best = new BlockPos(x, y, z);
                        }
                     }
                  }
               }

               if (best != null) {
                  return best;
               }
            }
         }

         return this.findSafeGoalInChunk(chunk, idealY);
      }
   }

   private BlockPos findSafeGoalInChunk(ChunkPos chunk, int idealY) {
      int startX = chunk.getMinBlockX();
      int startZ = chunk.getMinBlockZ();
      BlockPos found = this.scanRegion(startX + 4, startX + 12, startZ + 4, startZ + 12, idealY);
      return found != null ? found : this.scanRegion(startX, startX + 16, startZ, startZ + 16, idealY);
   }

   private BlockPos scanRegion(int minX, int maxX, int minZ, int maxZ, int idealY) {
      for (int yOffset = 0; yOffset < 128; yOffset++) {
         int y = idealY + (yOffset % 2 == 0 ? yOffset / 2 : -(yOffset / 2 + 1));
         if (y >= -64 && y <= 310) {
            for (int x = minX; x < maxX; x++) {
               for (int z = minZ; z < maxZ; z++) {
                  if (this.isWalkable(x, y, z)) {
                     return new BlockPos(x, y, z);
                  }
               }
            }
         }
      }

      return null;
   }

   private boolean isWalkable(int x, int y, int z) {
      int floor = this.core.getBlockTypeSafe(x, y - 1, z);
      int feet = this.core.getBlockTypeSafe(x, y, z);
      int head = this.core.getBlockTypeSafe(x, y + 1, z);
      return floor != 1 && floor != 2 ? false : (feet == 0 || feet == 2) && (head == 0 || head == 2);
   }

   private static String paletteName(int t) {
      return switch (t) {
         case 0 -> "AIR";
         case 1 -> "SOL";
         case 2 -> "FLD";
         case 3 -> "AVD";
         default -> "UNK";
      };
   }

   private static class ChunkNode implements Comparable<HierarchicalPathfinder.ChunkNode> {
      int x;
      int z;
      double g = Double.MAX_VALUE;
      double h;
      double f = 0.0;
      HierarchicalPathfinder.ChunkNode parent;
      boolean isCached = false;

      public ChunkNode(int x, int z) {
         this.x = x;
         this.z = z;
      }

      public int compareTo(HierarchicalPathfinder.ChunkNode o) {
         int c = Double.compare(this.f, o.f);
         if (c != 0) {
            return c;
         } else {
            c = Double.compare(this.h, o.h);
            if (c != 0) {
               return c;
            } else {
               return this.x != o.x ? Integer.compare(this.x, o.x) : Integer.compare(this.z, o.z);
            }
         }
      }

      @Override
      public boolean equals(Object o) {
         return !(o instanceof HierarchicalPathfinder.ChunkNode cn) ? false : cn.x == this.x && cn.z == this.z;
      }

      @Override
      public int hashCode() {
         return this.x * 31 + this.z;
      }
   }

   private static class GatewayCandidate {
      BlockPos pos;
      double score;

      GatewayCandidate(BlockPos pos, double score) {
         this.pos = pos;
         this.score = score;
      }
   }
}
