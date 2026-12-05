package com.cybersicilian.exile_frontier.foundry;

import static com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.SPAN;

import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Room;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cuts the labyrinth out of its block of Foundry stone: the rooms, the corridors and galleries between them, the
 * ladder shafts. On the prison layer it also gives the stone a face (a plinth, a chiseled band at head height, a
 * cornice and a shingled ceiling) and ribs the corridors with pilasters and arched stairs, so the halls read as
 * built, not mined.
 */
final class LabyrinthCarver {
    private final FoundryLabyrinth m;
    private final FoundryBuilder b;
    private final ServerLevel level;
    private final long seed;
    private final IntFunction<FoundryBuilder.Style> styleFor;
    /** The plain cast stone a lining may dress: never a step, slab, ladder or anything placed on purpose. */
    private final Set<Block> plain;
    /** Corridor trim that may become a lava runnel once the maze is cut: {x, y, z, layer}. */
    private final List<int[]> runnels = new ArrayList<>();

    LabyrinthCarver(FoundryLabyrinth maze) {
        this.m = maze;
        this.b = maze.b;
        this.level = maze.level;
        this.seed = maze.seed;
        this.styleFor = maze.styleFor;
        this.plain = Set.of(FrontierRegistries.FOUNDRY_BRICKS.get(), FrontierRegistries.CRACKED_FOUNDRY_BRICKS.get(),
                FrontierRegistries.MOSSY_FOUNDRY_BRICKS.get(), FrontierRegistries.FOUNDRY_TILES.get(),
                FrontierRegistries.CRACKED_FOUNDRY_TILES.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                FrontierRegistries.COBBLED_FOUNDRY_STONE.get());
    }

    /** Casts the whole labyrinth block in Foundry stone; the rooms and passages are cut out of it. */
    void solid() {
        for (int y = m.bottom(); y <= m.top; y++) {
            FoundryPalette.Mix wall = styleFor.apply(m.layerOf(y)).wall();
            for (int x = -SPAN; x <= SPAN; x++) {
                for (int z = -SPAN; z <= SPAN; z++) {
                    b.mix(x, y, z, wall);
                }
            }
        }
    }

    private void floorAt(int x, int y, int z, FoundryBuilder.Style style) {
        b.set(x, y, z, ((x + z) & 1) == 0 ? style.floorA() : style.floorB());
    }

    void carveRoom(Room r) {
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                floorAt(x, r.f, z, style);
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    /**
     * A three-wide passage from one room's center to another's, bending once. Between rooms on one layer it's
     * level; a gallery climbs evenly, one stair per block, over the stretch outside both rooms, and cuts
     * through (or bridges over) anything in its way.
     */
    void passage(Room a, Room c) {
        Room lo = a.f <= c.f ? a : c;
        Room hi = lo == a ? c : a;
        boolean xFirst = (FoundryPalette.hash(seed, lo.cx, hi.cx, lo.cz + hi.cz) & 1) == 0;
        List<int[]> route = route(lo.cx, lo.cz, hi.cx, hi.cz, xFirst);
        // The stretch outside both rooms, where the climb happens.
        int first = 0;
        while (first < route.size() && lo.inside(route.get(first)[0], route.get(first)[1])) {
            first++;
        }
        int last = route.size() - 1;
        while (last >= 0 && hi.inside(route.get(last)[0], route.get(last)[1])) {
            last--;
        }
        int dy = hi.f - lo.f;
        int run = Math.max(1, last - first);
        // Each column gets one floor height: first come (lowest) wins, so steps never cap the step below.
        Map<Long, int[]> columns = new LinkedHashMap<>(); // column -> {x, z, y, dx, dz, on the center line}
        for (int s = 0; s < route.size(); s++) {
            int[] p = route.get(s);
            int y;
            if (s <= first) {
                y = lo.f;
            } else if (s >= last) {
                y = hi.f;
            } else {
                y = lo.f + dy * (s - first) / run;
            }
            int[] prev = route.get(Math.max(0, s - 1));
            int[] next = route.get(Math.min(route.size() - 1, s + 1));
            int dx = Integer.signum(next[0] - prev[0]);
            int dz = Integer.signum(next[1] - prev[1]);
            boolean corner = dx != 0 && dz != 0;
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (!corner && (dx != 0 ? ox != 0 : oz != 0)) {
                        continue; // straight runs: only across the direction of travel
                    }
                    int x = p[0] + ox, z = p[1] + oz;
                    if (lo.inside(x, z) && y == lo.f || hi.inside(x, z) && y == hi.f) {
                        continue; // the room itself is the floor here
                    }
                    long key = BlockPos.asLong(x, 0, z);
                    int sx = Integer.signum(p[0] - prev[0]), sz = Integer.signum(p[1] - prev[1]);
                    columns.putIfAbsent(key, new int[]{x, z, y, sx, sz, ox == 0 && oz == 0 ? 1 : 0});
                }
            }
        }
        FoundryBuilder.Style style = styleFor.apply(Math.max(lo.node.k(), hi.node.k()));
        Block trim = FoundryPalette.copperTrim(style.depth());
        for (int[] col : columns.values()) {
            int x = col[0], z = col[1], y = col[2];
            int[] behind = columns.get(BlockPos.asLong(x - col[3], 0, z - col[4]));
            Direction travel = Direction.fromDelta(col[3], 0, col[4]);
            if (behind != null && behind[2] == y - 1 && travel != null) {
                b.set(x, y, z, FoundryBuilder.stair(style.stairs(), travel, false));
            } else if (dy == 0 && col[5] == 1 && Math.floorMod(x + z, 3) == 0) {
                b.set(x, y, z, trim);
                if (style.layer().runnels) {
                    runnels.add(new int[]{x, y, z, Math.max(lo.node.k(), hi.node.k())});
                }
            } else {
                floorAt(x, y, z, style);
            }
            for (int yy = y + 1; yy <= y + 4; yy++) {
                b.set(x, yy, z, Blocks.AIR);
            }
        }
        if (dy == 0 && m.themeFor.apply(lo.node.k()) == FoundryLabyrinth.Theme.PRISON) {
            ribs(route, first, last, lo.f, style);
        }
        if (last - first >= 4) {
            int[] mid = route.get((first + last) / 2);
            int[] col = columns.get(BlockPos.asLong(mid[0], 0, mid[1]));
            if (col != null) {
                b.set(mid[0], col[2] + 4, mid[1], FoundryBuilder.hanging(style.hangingLight()));
            }
        }
    }

    /** The pouring floor's lava runnels, laid once every room, passage and shaft is cut (FoundryAccents#runnel). */
    void runnels(FoundryAccents accents) {
        for (int[] r : runnels) {
            accents.runnel(r[0], r[1], r[2], styleFor.apply(r[3]));
        }
        runnels.clear();
    }

    /** The cells from one point to another, along x then z (or z then x). */
    private static List<int[]> route(int x0, int z0, int x1, int z1, boolean xFirst) {
        List<int[]> out = new ArrayList<>();
        int x = x0, z = z0;
        out.add(new int[]{x, z});
        for (int leg = 0; leg < 2; leg++) {
            boolean alongX = (leg == 0) == xFirst;
            while (alongX ? x != x1 : z != z1) {
                if (alongX) {
                    x += Integer.signum(x1 - x);
                } else {
                    z += Integer.signum(z1 - z);
                }
                out.add(new int[]{x, z});
            }
        }
        return out;
    }

    /** Where the shaft between two rooms comes down: {x, z} in the lower one. */
    static int[] shaftAt(Room upper, Room lower) {
        return new int[]{Math.max(lower.cx - lower.hx + 1, Math.min(lower.cx + lower.hx - 1, upper.cx)),
                Math.max(lower.cz - lower.hz + 2, Math.min(lower.cz + lower.hz - 1, upper.cz))};
    }

    /**
     * A ladder shaft from an upper room down to the room below. It drops at the point of the lower room nearest
     * the upper one's center, with a short level run to reach it; the ladder climbs a post on its north side.
     */
    void shaft(Room upper, Room lower) {
        int[] at = shaftAt(upper, lower);
        int px = at[0], pz = at[1];
        FoundryBuilder.Style style = styleFor.apply(upper.node.k());
        // Level run from the upper room to the shaft head, if the head is outside it.
        for (int[] p : route(upper.cx, upper.cz, px, pz, true)) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    int x = p[0] + ox, z = p[1] + oz;
                    if (upper.inside(x, z)) {
                        continue;
                    }
                    floorAt(x, upper.f, z, style);
                    for (int y = upper.f + 1; y <= upper.f + 4; y++) {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        for (int y = lower.f + 1; y <= upper.f; y++) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    b.set(px + ox, y, pz + oz, Blocks.AIR);
                }
            }
            // The post the ladder hangs on, and the ladder.
            b.mix(px, y, pz - 2, style.wall());
            b.set(px, y, pz - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        // Chain rails round the hole up top, open on the ladder side.
        for (int ox = -2; ox <= 2; ox++) {
            for (int oz = -2; oz <= 2; oz++) {
                if ((Math.abs(ox) == 2 || Math.abs(oz) == 2) && oz != -2
                        && level.getBlockState(new BlockPos(px + ox, upper.f + 1, pz + oz)).isAir()
                        && !level.getBlockState(new BlockPos(px + ox, upper.f, pz + oz)).isAir()) {
                    b.set(px + ox, upper.f + 1, pz + oz, Blocks.POLISHED_DEEPSLATE_WALL);
                }
            }
        }
    }

    /** A pilaster in the corridor wall on each side and an arched stair under the ceiling, every four blocks. */
    private void ribs(List<int[]> route, int first, int last, int y, FoundryBuilder.Style style) {
        for (int s = first + 2; s <= last - 2; s += 4) {
            int[] p = route.get(s), prev = route.get(s - 1), next = route.get(s + 1);
            int dx = p[0] - prev[0], dz = p[1] - prev[1];
            if (dx != next[0] - p[0] || dz != next[1] - p[1]) {
                continue; // a bend
            }
            Direction travel = Direction.fromDelta(dx, 0, dz);
            if (travel == null) {
                continue;
            }
            for (Direction side : new Direction[]{travel.getClockWise(), travel.getCounterClockWise()}) {
                int wx = p[0] + 2 * side.getStepX(), wz = p[1] + 2 * side.getStepZ();
                int cx = p[0] + side.getStepX(), cz = p[1] + side.getStepZ();
                if (!isPlain(wx, y + 1, wz) || !isPlain(wx, y + 4, wz) || !air(cx, y + 4, cz)) {
                    continue;
                }
                b.set(wx, y + 1, wz, FrontierRegistries.CHISELED_FOUNDRY_STONE.get());
                for (int yy = y + 2; yy <= y + 4; yy++) {
                    b.set(wx, yy, wz, pillar());
                }
                b.set(cx, y + 4, cz, FoundryBuilder.stair(style.stairs(), side, true));
            }
        }
    }

    /**
     * Dresses a room's walls and ceiling where they are still plain stone: a cut plinth, a chiseled band at head
     * height, a cornice of upside-down stairs and a shingled ceiling. Openings and anything already placed are left
     * alone, and a block is only dressed where the room side of it is open, so a gallery's floor stays whole.
     */
    void line(Room r) {
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        int x0 = r.cx - r.hx - 1, x1 = r.cx + r.hx + 1, z0 = r.cz - r.hz - 1, z1 = r.cz + r.hz + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean ringX = x == x0 || x == x1, ringZ = z == z0 || z == z1;
                if (!ringX && !ringZ) {
                    if (isPlain(x, r.f + r.h + 1, z) && air(x, r.f + r.h, z)) {
                        b.set(x, r.f + r.h + 1, z, FrontierRegistries.FOUNDRY_SHINGLES.get());
                    }
                    continue;
                }
                int ix = Math.max(r.cx - r.hx, Math.min(r.cx + r.hx, x));
                int iz = Math.max(r.cz - r.hz, Math.min(r.cz + r.hz, z));
                if (ringX && ringZ) {
                    continue; // only the diagonal touches the room; pillars() stands in the corner itself
                }
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    if (!isPlain(x, y, z) || !air(ix, y, iz)) {
                        continue;
                    }
                    if (y == r.f + 1) {
                        b.set(x, y, z, FrontierRegistries.CUT_FOUNDRY_STONE.get());
                    } else if (y == r.f + 3 && r.h >= 5) {
                        b.set(x, y, z, FrontierRegistries.CHISELED_FOUNDRY_STONE.get());
                    }
                }
                // The cornice: an upside-down stair along the top of each wall, its foot against the stone.
                boolean corner = (ix == r.cx - r.hx || ix == r.cx + r.hx) && (iz == r.cz - r.hz || iz == r.cz + r.hz);
                if (!corner && air(ix, r.f + r.h, iz) && !air(x, r.f + r.h, z)
                        && !air(ix, r.f + r.h + 1, iz)) {
                    Direction toWall = Direction.fromDelta(Integer.signum(x - ix), 0, Integer.signum(z - iz));
                    if (toWall != null) {
                        b.set(ix, r.f + r.h, iz, FoundryBuilder.stair(style.stairs(), toWall, true));
                    }
                }
            }
        }
    }

    private BlockState pillar() {
        return FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    private boolean isPlain(int x, int y, int z) {
        return plain.contains(level.getBlockState(new BlockPos(x, y, z)).getBlock());
    }

    private boolean air(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z)).isAir();
    }
}
