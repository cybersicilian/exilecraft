package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.WayOut;
import com.cybersicilian.exile.rules.world.WayOut.Exit;
import com.cybersicilian.exile.rules.world.WayOut.Land;
import com.cybersicilian.exile.rules.world.WayOut.Way;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The stair from the Wake Hall's door to the surface (Ian, 2026-12-02), built only where there is no walking out: the
 * hall takes the height of one column, so its door may open in a pit, on a spire, or (a superflat world) far above the
 * land. {@link WayOut} reads the land round it and plans the way from the apron, ahead or to either side: a flight
 * three wide, cut between retaining walls or carried on piers, and a lit stair tower where that can't reach. It is the
 * hall's vanilla stone, so it can be worked. Ground you can already walk is left as it is.
 */
final class WakeStair {
    /** The survey: the land within the chunks the Foundry's build has loaded ({@code FoundryWorld.FOUNDRY_CHUNKS}). */
    private static final int MIN = -64;
    private static final int SIZE = 144;
    private static final int APRON = WakeLibrary.HALF + 3; // the apron's half-width
    private static final int FRONT = WakeLibrary.SOUTH + WakeLibrary.APRON; // its last row
    private static final int SIDE_BIAS = 12; // a stair ahead of the door is seen first, so it is worth a longer one
    private static final int TUNNEL = 8; // ground this far over the floor is tunnelled, not cut
    private static final int HEADROOM = 4;
    private static final int PIER = 8;

    private final FoundryBuilder b;
    private final ServerLevel level;
    private final Land land;

    private WakeStair(FoundryBuilder b, int y) {
        this.b = b;
        this.level = b.level();
        this.land = survey(level, y);
    }

    /** Builds the stair for the hall whose floor is at {@code y}, unless its door already leads out. */
    static void ensure(ServerLevel level, int y, int keeperFloor) {
        new WakeStair(new FoundryBuilder(level), y).build(keeperFloor);
    }

    private void build(int keeperFloor) {
        boolean[] open = WayOut.openGround(land);
        if (open[land.index(0, FRONT)]) {
            return;
        }
        List<Exit> exits = List.of(new Exit(0, FRONT, 0, 1, 0), new Exit(APRON, FRONT - 1, 1, 0, SIDE_BIAS),
                new Exit(-APRON, FRONT - 1, -1, 0, SIDE_BIAS));
        int keep = FoundryLabyrinth.SPAN + 1; // the labyrinth, and the halls over it, stay whole
        Optional<Way> way = WayOut.plan(land, open, exits,
                (x, y, z) -> y < keeperFloor && Math.abs(x) <= keep && Math.abs(z) <= keep);
        if (way.isEmpty()) {
            ExileFrontier.LOG.warn("Wake Hall: no way to walk out, and no land within reach to build a stair to");
            return;
        }
        lay(way.get());
        ExileFrontier.LOG.info("Wake Hall: no way to walk out, so built a stair {} steps {}{}, from {} to {}",
                way.get().floors().length, heading(way.get()).getName(), way.get().tower() ? " and a tower" : "",
                way.get().floor(land, 0), way.get().end());
    }

    private static Direction heading(Way way) {
        return Direction.fromDelta(way.exit().dx(), 0, way.exit().dz());
    }

    /** The ground round the hall, its apron as built (a cliff may still hang over it). */
    private static Land survey(ServerLevel level, int y) {
        int[] top = new int[SIZE * SIZE];
        boolean[] wet = new boolean[top.length];
        Land land = new Land(MIN, MIN, SIZE, SIZE, top, wet);
        for (int z = MIN; z < MIN + SIZE; z++) {
            for (int x = MIN; x < MIN + SIZE; x++) {
                int i = land.index(x, z);
                boolean apron = Math.abs(x) <= APRON && z > WakeLibrary.SOUTH && z <= FRONT;
                top[i] = apron ? y : FoundryBuilder.groundAt(level, x, z);
                wet[i] = !apron && !level.getFluidState(new BlockPos(x, top[i], z)).isEmpty();
            }
        }
        return land;
    }

    private void lay(Way way) {
        Direction d = heading(way);
        int n = way.floors().length;
        int first = 0; // the last cell before the stair's own work begins
        while (first < n && untouched(way, first + 1)) {
            first++;
        }
        for (int k = first + 1; k <= n; k++) {
            if (!untouched(way, k)) {
                flight(way, k, d);
            }
        }
        posts(way, first, d);
        if (way.tower()) {
            tower(way, n, d);
            posts(way, n + WayOut.TOWER, d);
        } else if (n > first) {
            posts(way, n, d);
        }
    }

    private int x(Way way, int k, int side, Direction d) {
        return way.exit().x() + k * d.getStepX() + side * d.getClockWise().getStepX();
    }

    private int z(Way way, int k, int side, Direction d) {
        return way.exit().z() + k * d.getStepZ() + side * d.getClockWise().getStepZ();
    }

    /** Whether the way only crosses this cell as it is: level, on its own ground. */
    private boolean untouched(Way way, int k) {
        return way.floor(land, k) == way.floor(land, k - 1) && way.floor(land, k) == land.top(
                way.exit().x() + k * way.exit().dx(), way.exit().z() + k * way.exit().dz());
    }

    /** One cell of the flight, three wide: its step, what it stands on, what is cleared over it, and its sides. */
    private void flight(Way way, int k, Direction d) {
        int h = way.floor(land, k);
        int rise = h - way.floor(land, k - 1);
        boolean tunnel = land.top(x(way, k, 0, d), z(way, k, 0, d)) > h + TUNNEL;
        for (int side = -1; side <= 1; side++) {
            int x = x(way, k, side, d);
            int z = z(way, k, side, d);
            found(x, h, z, k % PIER == 0);
            if (rise > 0) {
                b.set(x, h, z, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, d, false));
            } else {
                b.mix(x, h, z, FoundryPalette.BARROW_FLOOR);
            }
            int from = h + 1;
            if (rise < 0) {
                b.set(x, from++, z, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, d.getOpposite(), false));
            }
            int to = tunnel ? h + HEADROOM : Math.max(land.top(x, z), h) + HEADROOM;
            for (int y = from; y <= to; y++) {
                b.set(x, y, z, Blocks.AIR);
            }
            if (tunnel) {
                b.mix(x, to + 1, z, FoundryPalette.BARROW_WALL);
            } else {
                fell(x, to + 1, z);
            }
        }
        for (int side = -2; side <= 2; side += 4) {
            side(x(way, k, side, d), h, z(way, k, side, d), tunnel, k % 6 == 3);
        }
        if (tunnel && k % 6 == 3) {
            b.set(x(way, k, 0, d), h + HEADROOM, z(way, k, 0, d), FoundryBuilder.hanging(Blocks.LANTERN));
        }
    }

    /** Takes down the rest of a tree whose trunk stood in the way. */
    private void fell(int x, int from, int z) {
        for (int y = from; y < level.getMaxBuildHeight(); y++) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            if (!state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) {
                return;
            }
            b.set(x, y, z, Blocks.AIR);
        }
    }

    /** Solid under a floor: down to the ground where it is near or a pier stands, else a single course (a bridge). */
    private void found(int x, int h, int z, boolean pier) {
        int ground = land.top(x, z);
        int to = pier || h - ground <= PIER ? level.getMinBuildHeight() + 1 : h - 1;
        for (int y = h - 1; y >= to && level.getBlockState(new BlockPos(x, y, z)).canBeReplaced(); y--) {
            b.mix(x, y, z, FoundryPalette.RUBBLE);
        }
    }

    /** Beside a flight: a wall against ground that stands over it, or a parapet over a drop. */
    private void side(int x, int h, int z, boolean tunnel, boolean lamp) {
        int ground = land.top(x, z);
        int to = tunnel ? h + HEADROOM + 1 : Math.min(ground, h + TUNNEL);
        for (int y = h + 1; y <= to; y++) {
            b.mix(x, y, z, FoundryPalette.BARROW_WALL);
        }
        int rail = Math.max(ground, h);
        if (ground < h) {
            b.set(x, h, z, Blocks.DEEPSLATE_BRICKS); // a kerb
        }
        if (ground < h - 1) {
            b.set(x, ++rail, z, Blocks.DEEPSLATE_BRICK_WALL);
        }
        if (lamp && !tunnel) {
            b.set(x, rail + 1, z, Blocks.LANTERN);
        }
    }

    /** A lantern on a post either side of the way, as at the library's door. */
    private void posts(Way way, int k, Direction d) {
        int h = k > way.floors().length ? way.end() : way.floor(land, k);
        for (int side = -2; side <= 2; side += 4) {
            int x = x(way, k, side, d);
            int z = z(way, k, side, d);
            int ground = land.top(x, z);
            if (Math.abs(ground - h) <= 2 && !land.wet()[land.index(x, z)]) {
                b.set(x, ground + 1, z, Blocks.POLISHED_DEEPSLATE_WALL);
                b.set(x, ground + 2, z, Blocks.LANTERN);
            }
        }
    }

    /**
     * The tower past the flight's last cell: a seven-wide well of barrow brick round a solid core, its stair walking
     * the ring between the flight's floor and the land, with a door across from the one it is entered by and a lantern
     * in the core every quarter turn.
     */
    private void tower(Way way, int n, Direction d) {
        int from = way.floor(land, n);
        int end = way.end();
        int cx = x(way, n + WayOut.TOWER / 2, 0, d);
        int cz = z(way, n + WayOut.TOWER / 2, 0, d);
        int low = Math.min(from, end);
        int top = Math.max(from, end) + HEADROOM;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                found(cx + dx, low, cz + dz, true);
                b.mix(cx + dx, low, cz + dz, FoundryPalette.BARROW_FLOOR);
                for (int y = low + 1; y <= top; y++) {
                    if (edge == 2) {
                        b.set(cx + dx, y, cz + dz, Blocks.AIR);
                    } else if (edge == 3 && Math.abs(dx) == Math.abs(dz)) {
                        b.set(cx + dx, y, cz + dz, Blocks.POLISHED_DEEPSLATE);
                    } else {
                        b.mix(cx + dx, y, cz + dz, FoundryPalette.BARROW_WALL);
                    }
                }
                b.set(cx + dx, top + 1, cz + dz, Blocks.DEEPSLATE_TILES);
                if (edge < 3) {
                    b.set(cx + dx, top + 2, cz + dz, Blocks.DEEPSLATE_TILE_SLAB);
                }
            }
        }
        steps(cx, cz, from, end, d);
        doorway(x(way, n + 1, 0, d), from, z(way, n + 1, 0, d));
        doorway(x(way, n + WayOut.TOWER - 1, 0, d), end, z(way, n + WayOut.TOWER - 1, 0, d));
        doorway(x(way, n + WayOut.TOWER, 0, d), end, z(way, n + WayOut.TOWER, 0, d));
    }

    /** The tower's stair, a step a cell round the ring until it reaches the land's height, then level to the door. */
    private void steps(int cx, int cz, int from, int end, Direction d) {
        int[][] ring = FoundryStair.ring();
        int start = 0;
        while (ring[start][0] != -FoundryBuilder.SHAFT * d.getStepX() || ring[start][1] != -FoundryBuilder.SHAFT * d.getStepZ()) {
            start++;
        }
        int rise = Math.abs(end - from);
        int sign = Integer.signum(end - from);
        for (int j = 0; j <= WayOut.towerWalk(rise); j++) {
            int[] at = ring[(start + j) % ring.length];
            int[] before = ring[Math.floorMod(start + j - 1, ring.length)];
            int h = from + sign * Math.min(j, rise);
            int x = cx + at[0];
            int z = cz + at[1];
            if (j == 0 || j > rise) {
                b.set(x, h, z, Blocks.POLISHED_DEEPSLATE);
            } else {
                Direction on = Direction.fromDelta(at[0] - before[0], 0, at[1] - before[1]);
                b.set(x, sign > 0 ? h : h + 1, z,
                        FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, sign > 0 ? on : on.getOpposite(), false));
                if (sign < 0) {
                    b.set(x, h, z, Blocks.POLISHED_DEEPSLATE);
                }
            }
            if (j % 4 == 0) {
                b.set(cx + at[0] / 2, h + 2, cz + at[1] / 2, Blocks.LANTERN); // in the core, at the walker's eye
            }
        }
    }

    private void doorway(int x, int h, int z) {
        for (int y = h + 1; y <= h + 3; y++) {
            b.set(x, y, z, Blocks.AIR);
        }
    }
}
