package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A standing town's ground as growth reads it (#2826), through {@link TownPlan.Ground} as generation reads its own: a
 * surface town's is the heightmap, a cavern town's its chamber's floor, so lots, new streets and paving in a cavern
 * stand on the floor and not on the surface over it. A sky town's is its isle's top, read as a cavern's floor is, so
 * nothing is laid past the rim (the heightmap there is the bottom of the sky, level and dry). A cavern floor column is read down from {@link #HEAD} over the
 * floor to {@link #HEAD} under it: the first solid block with open floor over it. A column whose top is rock (a wall)
 * or that falls further (a chasm) reads as wet, so nothing is laid there. A column not loaded reads wet everywhere.
 */
public final class LiveGround {
    /** How far over and under a cavern's floor its ground is looked for: the builders' own levelling reach. */
    static final int HEAD = Sites.MAX_LEVEL;
    /** How far over a cavern's floor its roof is looked for: past any blueprint's height (#2829). */
    static final int ROOF_REACH = 48;

    private LiveGround() {
    }

    /** The town's ground: its chamber's floor for a cavern town, else the heightmap. */
    static TownPlan.Ground of(ServerLevel level, CommonsTowns.View town) {
        TownBuilds.Town t = TownBuilds.get(level).existing(town.id()).orElse(null);
        OptionalInt floor = floor(t, town.hall());
        if (floor.isEmpty()) return surface(level, town.hall().getY());
        net.minecraft.world.level.levelgen.structure.BoundingBox bounds =
                t != null && t.walls != null && t.walls.hall().isEmpty() ? t.walls.chamber() : null;
        return cavern(level, floor.getAsInt(), bounds);
    }

    /**
     * A cavern town's floor, the first open block: its chamber's, else (a town founded before its walls were kept) its
     * hall's level; empty for a surface town or one growth has no book for.
     */
    static OptionalInt floor(TownBuilds.Town t, BlockPos hall) {
        if (t == null) return OptionalInt.empty();
        if (t.walls != null) return OptionalInt.of(t.walls.floor());
        // A sky town's isle is read the same way (#3589): its level top is the floor, and the air past its rim is a chasm.
        return t.mouth != null || t.cavernSite != 0 || !t.kit.isEmpty() || t.dock != null ? OptionalInt.of(hall.getY()) : OptionalInt.empty();
    }

    /**
     * The highest block a road at {@code at} is paved from (Exile Command's road gang): {@link #HEAD} over the floor of
     * the cavern town standing there, else no cap ({@link Integer#MAX_VALUE}: the heightmap).
     */
    public static int roof(ServerLevel level, BlockPos at) {
        TownBuilds book = TownBuilds.get(level);
        for (CommonsTowns.View town : CommonsTowns.in(level)) {
            if (!town.contains(at.getX(), at.getZ())) continue;
            OptionalInt floor = floor(book.existing(town.id()).orElse(null), town.hall());
            if (floor.isPresent()) return floor.getAsInt() + HEAD;
        }
        return Integer.MAX_VALUE;
    }

    /** The loaded world's surface; a column not loaded reads as wet at {@code y}, so it is skirted. */
    static TownPlan.Ground surface(ServerLevel level, int y) {
        return new TownPlan.Ground() {
            @Override
            public int surface(int x, int z) {
                return level.isLoaded(new BlockPos(x, 0, z)) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : y;
            }

            @Override
            public boolean wet(int x, int z) {
                if (!level.isLoaded(new BlockPos(x, 0, z))) return true;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                return !level.getFluidState(new BlockPos(x, top - 1, z)).isEmpty() || !level.getFluidState(new BlockPos(x, top, z)).isEmpty();
            }
        };
    }

    /** A cavern's floor near {@code floor} (its first open block), read block by block. */
    static TownPlan.Ground cavern(ServerLevel level, int floor) {
        return cavern(level, floor, null);
    }

    /**
     * A cavern's floor near {@code floor}; when {@code bounds} is given (the chamber's box for a non-hub cavern town),
     * columns outside it read as unbuildable walls ({@code wet == true}) so buildings cannot spill past the chamber.
     */
    static TownPlan.Ground cavern(ServerLevel level, int floor,
                                  @javax.annotation.Nullable net.minecraft.world.level.levelgen.structure.BoundingBox bounds) {
        return new TownPlan.Ground() {
            private boolean inside(int x, int z) {
                return bounds == null || (x >= bounds.minX() && x <= bounds.maxX() && z >= bounds.minZ() && z <= bounds.maxZ());
            }

            @Override
            public int shore() {
                return 0; // its walls read as wet: buildings may stand against them
            }

            @Override
            public int surface(int x, int z) {
                if (!inside(x, z)) return floor;
                int y = open(level, x, z, floor);
                return y == Integer.MIN_VALUE ? floor : y;
            }

            @Override
            public boolean wet(int x, int z) {
                if (!inside(x, z)) return true;
                int y = open(level, x, z, floor);
                return y == Integer.MIN_VALUE || !level.getFluidState(new BlockPos(x, y, z)).isEmpty()
                        || !level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty();
            }

            @Override
            public int roof(int x, int z) {
                if (!inside(x, z)) return floor;
                int y = open(level, x, z, floor);
                return y == Integer.MIN_VALUE ? floor : LiveGround.roof(level, x, z, y);
            }
        };
    }

    /**
     * The first solid block over {@code open} in the column, read up at most {@link #ROOF_REACH}; MAX_VALUE when none
     * is within it (a shaft to the sky), so a building there is not held back (#2829).
     */
    static int roof(ServerLevel level, int x, int z, int open) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, open, z);
        int last = Math.min(open + ROOF_REACH, level.getMaxBuildHeight());
        for (int y = open; y < last; y++) {
            if (!clear(level.getBlockState(p.setY(y)))) return y;
        }
        return Integer.MAX_VALUE;
    }

    /**
     * The first open block over solid floor in the column, read down from {@link #HEAD} over {@code floor}; MIN_VALUE when
     * the column is not loaded, its top is solid (inside a wall) or no floor lies within {@link #HEAD} under.
     */
    static int open(ServerLevel level, int x, int z, int floor) {
        if (!level.isLoaded(new BlockPos(x, 0, z))) return Integer.MIN_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, floor + HEAD, z);
        if (!clear(level.getBlockState(p))) return Integer.MIN_VALUE;
        for (int y = floor + HEAD - 1; y >= floor - HEAD - 1; y--) {
            if (!clear(level.getBlockState(p.setY(y)))) return y + 1;
        }
        return Integer.MIN_VALUE;
    }

    /** Air, a plant or a fluid: what a floor is read through. */
    private static boolean clear(BlockState s) {
        return s.isAir() || s.canBeReplaced();
    }
}
