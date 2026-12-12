package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Kind;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Room;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Theme;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

/**
 * Dresses each labyrinth room by its kind once the maze is cut. The prison layer at the top has its own kinds:
 * cell blocks whose prisoners never left, ossuaries of the crew's bones, the order's archive stacks, and the
 * warders' room. There a lamp hangs only where the warders kept one; candles light the rest, or nothing does.
 * Every room but the Descent is then furnished as the place it was ({@link FoundrySuite}, {@link FoundryFurnish}),
 * and given its layer's accents ({@link FoundryAccents}).
 */
final class LabyrinthRooms {
    private final FoundryBuilder b;
    private final ServerLevel level;
    private final IntFunction<FoundryBuilder.Style> styleFor;
    private final IntFunction<Theme> themeFor;
    private final FoundryFurnish furnish;
    private final FoundryAccents accents;

    LabyrinthRooms(FoundryLabyrinth maze) {
        this.b = maze.b;
        this.level = maze.level;
        this.styleFor = maze.styleFor;
        this.themeFor = maze.themeFor;
        this.furnish = new FoundryFurnish(maze.b);
        this.accents = new FoundryAccents(maze.b);
    }

    /** Dresses one room; returns {gate, mechanist} for the Descent chamber, else null. */
    BlockPos[] dress(Room r) {
        BlockPos[] points = null;
        if (r.kind == Kind.DESCENT) {
            clearClutter(r);
        }
        Direction cellSide = r.kind == Kind.CELLS ? cellSide(r) : null;
        if (r.kind == Kind.CELLS && cellSide == null) {
            r.kind = Kind.OSSUARY; // no wall without a way in along it: the room holds bones instead
        }
        if (cellSide != null) {
            cells(r, cellSide); // before the pillars, which would stand in its rows
        }
        pillars(r);
        List<int[]> openings = openings(r); // before a vault bars its own way in
        switch (r.kind) {
            case PLAIN -> plain(r);
            case LOOT -> loot(r);
            case LAVA -> lava(r);
            case WEBS -> webs(r);
            case COLLAPSE -> collapse(r);
            case THEMED -> {
            }
            case VAULT -> vault(r);
            case ENTRY -> entryHall(r);
            case DESCENT -> points = descentChamber(r);
            case CELLS -> {
            }
            case OSSUARY -> ossuary(r);
            case STACKS -> stacks(r);
            case ATRIUM -> atrium(r);
        }
        if (lamp(r) && air(r.cx, r.f + r.h, r.cz)) {
            b.set(r.cx, r.f + r.h, r.cz, FoundryBuilder.hanging(styleFor.apply(r.node.k()).hangingLight()));
        }
        furnish(r, openings);
        accents.room(r, styleFor.apply(r.node.k()), lamp(r), furnish.keepClear(r, openings));
        doors(r, openings);
        placeTraps(r, openings);
        return points;
    }

    /**
     * Hangs a door in each way into the room and walls up the rest of that gap, so the room closes and reads as its kind
     * (#3212): rooms opened straight onto the maze, so a whole layer flooded as one space and no room read as anything.
     * The Descent, Atrium and entry hall stay open; a way in something already fills (a vault's bars) is left as it is.
     */
    private void doors(Room r, List<int[]> openings) {
        if (r.kind == Kind.DESCENT || r.kind == Kind.ENTRY || r.kind == Kind.ATRIUM) {
            return;
        }
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        Set<Long> gap = new HashSet<>();
        for (int[] o : openings) {
            if (o[1] == r.f + 1) gap.add(BlockPos.asLong(o[0], 0, o[2]));
        }
        Set<Long> done = new HashSet<>();
        for (long c : gap) {
            if (done.contains(c)) continue;
            int x = BlockPos.getX(c), z = BlockPos.getZ(c);
            boolean alongX = Math.abs(z - r.cz) == r.hz + 1;   // a north or south wall runs along x
            int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
            while (gap.contains(BlockPos.asLong(x - dx, 0, z - dz))) { x -= dx; z -= dz; }
            List<int[]> run = new ArrayList<>();
            while (gap.contains(BlockPos.asLong(x, 0, z))) {
                run.add(new int[]{x, z});
                done.add(BlockPos.asLong(x, 0, z));
                x += dx;
                z += dz;
            }
            int[] mid = run.get(run.size() / 2);
            boolean hang = !air(mid[0], r.f, mid[1]) && air(mid[0], r.f + 1, mid[1]) && air(mid[0], r.f + 2, mid[1]);
            for (int[] col : run) {
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    if (hang && col == mid && y <= r.f + 2) continue;
                    if (air(col[0], y, col[1])) b.mix(col[0], y, col[1], style.wall());
                }
            }
            if (hang) {
                Direction out = alongX ? (mid[1] < r.cz ? Direction.NORTH : Direction.SOUTH)
                        : (mid[0] < r.cx ? Direction.WEST : Direction.EAST);
                b.door(mid[0], r.f + 1, mid[1], Blocks.SPRUCE_DOOR, out, false);
            }
        }
    }

    /** Furnishes the room as its suite, as thickly as its kind asks; the Descent chamber is dressed by hand. */
    private void furnish(Room r, List<int[]> openings) {
        Theme theme = theme(r);
        FoundrySuite suite = FoundrySuite.of(theme, r.kind, b.roll(r.cx, r.f + 51, r.cz, 1 << 20));
        int[] share = switch (r.kind) { // floor, wall and ceiling, in a hundred cells
            case THEMED -> new int[]{60, 40, 7};
            case LOOT -> new int[]{34, 30, 5};
            case VAULT -> new int[]{30, 40, 5};
            case OSSUARY -> new int[]{30, 14, 4};
            case STACKS -> new int[]{22, 26, 3};
            case PLAIN -> new int[]{24, 18, 4};
            case COLLAPSE, WEBS -> new int[]{14, 12, 3};
            case CELLS -> new int[]{16, 18, 3};
            case LAVA -> new int[]{0, 30, 8};
            case ENTRY, ATRIUM -> new int[]{0, 12, 4};
            case DESCENT -> new int[]{0, 0, 0};
        };
        if (share[1] > 0) {
            furnish.room(r, suite, theme, openings, share[0], share[1], share[2], r.kind == Kind.THEMED);
        }
    }

    private Theme theme(Room r) {
        return themeFor.apply(r.node.k());
    }

    private boolean prison(Room r) {
        return theme(r) == Theme.PRISON;
    }

    /** Whether a lamp hangs in the middle of the room. */
    private boolean lamp(Room r) {
        return switch (r.kind) {
            case WEBS, COLLAPSE, ENTRY, DESCENT, OSSUARY, STACKS -> false;
            case PLAIN, LOOT -> !prison(r);
            default -> true;
        };
    }

    private boolean air(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z)).isAir();
    }

    private void pillars(Room r) {
        if (r.kind == Kind.DESCENT) {
            return;
        }
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        Block trim = FoundryPalette.copperTrim(style.depth());
        for (int[] p : new int[][]{{-r.hx, -r.hz}, {r.hx, -r.hz}, {-r.hx, r.hz}, {r.hx, r.hz}}) {
            int x = r.cx + p[0], z = r.cz + p[1];
            if (!level.getBlockState(new BlockPos(x, r.f + 1, z)).isAir()) {
                continue;
            }
            b.set(x, r.f + 1, z, style.base());
            for (int y = r.f + 2; y < r.f + r.h; y++) {
                b.set(x, y, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
            }
            b.set(x, r.f + r.h, z, trim);
        }
    }

    private void plain(Room r) {
        int f = r.f;
        if (prison(r) && b.chance(r.cx, f + 3, r.cz, 2)) {
            FoundryDecor.remains(b, r.cx - r.hx + 1, f + 1, r.cz - r.hz + 1);
        }
        if (b.chance(r.cx, f + 1, r.cz, 2)) {
            b.set(r.cx + r.hx - 1, f + 1, r.cz - r.hz + 1, Blocks.COBWEB);
        }
    }

    private void loot(Room r) {
        int f = r.f;
        int z = r.cz - r.hz + 1;
        FoundrySuite suite = FoundrySuite.of(theme(r), Kind.LOOT, b.roll(r.cx, f, r.cz, 1 << 20));
        b.chest(r.cx, f + 1, z, FoundryLoot.chest(theme(r)));
        b.set(r.cx - 1, f + 1, z, FoundryBuilder.candles(2));
        furnish.stocked(suite.palette, "barrel", r.cx + 1, f + 1, z, Direction.SOUTH, FoundryLoot.store(theme(r)));
        furnish.stocked(suite.palette, "pot", r.cx - r.hx + 1, f + 1, r.cz + r.hz - 1, Direction.NORTH, null);
    }

    /** The air gaps in a room's walls: where passages (or a crossing gallery) come in. */
    private List<int[]> openings(Room r) {
        List<int[]> out = new ArrayList<>();
        for (int x = r.cx - r.hx - 1; x <= r.cx + r.hx + 1; x++) {
            for (int z = r.cz - r.hz - 1; z <= r.cz + r.hz + 1; z++) {
                if (r.inside(x, z)) {
                    continue;
                }
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    if (level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        out.add(new int[]{x, y, z});
                    }
                }
            }
        }
        return out;
    }

    /** Lava across the floor, with a one-wide bridge from each way in to the middle. */
    private void lava(Room r) {
        int f = r.f;
        Set<Long> bridge = new HashSet<>();
        bridge.add(BlockPos.asLong(r.cx, 0, r.cz));
        for (int[] o : openings(r)) {
            int x = Math.max(r.cx - r.hx, Math.min(r.cx + r.hx, o[0]));
            int z = Math.max(r.cz - r.hz, Math.min(r.cz + r.hz, o[2]));
            while (x != r.cx) {
                bridge.add(BlockPos.asLong(x, 0, z));
                x += Integer.signum(r.cx - x);
            }
            while (z != r.cz) {
                bridge.add(BlockPos.asLong(x, 0, z));
                z += Integer.signum(r.cz - z);
            }
        }
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                if (bridge.contains(BlockPos.asLong(x, 0, z))) {
                    b.set(x, f, z, FrontierRegistries.FORGE_STONE.get());
                } else if (level.getBlockState(new BlockPos(x, f + 1, z)).isAir()) {
                    b.set(x, f, z, Blocks.LAVA);
                }
            }
        }
    }

    private void webs(Room r) {
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                for (int y = r.f + 1; y <= r.f + 3; y++) {
                    if (b.chance(x, y, z, 3) && level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        b.set(x, y, z, Blocks.COBWEB);
                    }
                }
            }
        }
    }

    /** A collapsed room: rubble heaps and stalactites that drop on whoever walks under them. */
    private void collapse(Room r) {
        int f = r.f;
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                if (b.chance(x, f, z, 4)) {
                    b.mix(x, f + 1, z, FoundryPalette.RUBBLE);
                    if (b.chance(x, f + 1, z, 2)) {
                        b.mix(x, f + 2, z, FoundryPalette.RUBBLE);
                    }
                } else if (b.chance(x, f + r.h, z, 5)
                        && !level.getBlockState(new BlockPos(x, f + r.h + 1, z)).isAir()) {
                    b.set(x, f + r.h, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                            .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                            .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP));
                }
            }
        }
    }

    /**
     * A dead-end vault: two good chests behind Cast Lock bars across its way in. If anything else turned out
     * to cut into it, it stays an open loot room instead, so a lock never blocks a through route.
     */
    private void vault(Room r) {
        List<int[]> gaps = openings(r);
        Set<Long> columns = new HashSet<>();
        gaps.forEach(g -> columns.add(BlockPos.asLong(g[0], 0, g[2])));
        if (columns.size() > 3) {
            r.kind = Kind.LOOT;
            loot(r);
            return;
        }
        int f = r.f;
        b.chest(r.cx - 1, f + 1, r.cz, FoundryLabyrinth.VAULT_LOOT);
        b.chest(r.cx + 1, f + 1, r.cz, FoundryLabyrinth.VAULT_LOOT);
        b.set(r.cx, f + 1, r.cz, Blocks.GILDED_BLACKSTONE);
        for (int[] g : gaps) {
            level.setBlock(new BlockPos(g[0], g[1], g[2]), FrontierRegistries.CAST_LOCK.get().defaultBlockState(),
                    Block.UPDATE_CLIENTS);
        }
    }

    /** Takes out anything an overlapping neighbour's dressing left inside a room. */
    private void clearClutter(Room r) {
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir() && !level.getBlockState(p).is(Blocks.LADDER)) {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
    }

    /** The room under the main stair: the way in, lit cold, with corner braziers. */
    private void entryHall(Room r) {
        FoundryBuilder.Style style = styleFor.apply(0);
        Block trim = FoundryPalette.copperTrim(style.depth());
        int f = r.f;
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                int ring = (int) Math.round(Math.sqrt((x - r.cx) * (x - r.cx) + (z - r.cz) * (z - r.cz)));
                if (ring == 5) {
                    b.set(x, f, z, trim);
                }
            }
        }
        for (int[] p : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            int x = r.cx + p[0] * (r.hx - 1), z = r.cz + p[1] * (r.hz - 1);
            b.set(x, f + 1, z, FrontierRegistries.CHISELED_FORGE_STONE.get());
            b.set(x, f + 2, z, Blocks.SOUL_CAMPFIRE);
            b.set(r.cx + p[0] * 4, f + r.h, r.cz + p[1] * 4, FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
            FoundryDecor.skull(b, x - p[0], f + 1, z);
            b.set(x, f + r.h - 1, z, Blocks.COBWEB);
        }
        // Bare chains where the Keeper hung its prisoners on the way down.
        for (int[] p : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            FoundryDecor.chainDown(b, r.cx + p[0] * (r.hx - 2), f + r.h + 1, r.cz + p[1] * (r.hz - 2), 3, null);
        }
    }

    /**
     * The Descent: a Resonance chamber, cold blue light, the Mechanist's cell and the gate on its dais.
     * Returns {gate, mechanist}.
     */
    private BlockPos[] descentChamber(Room r) {
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        int f = r.f, cx = r.cx, cz = r.cz;
        Block grate = FoundryPalette.copperGrate(style.depth());
        Block trim = FoundryPalette.copperTrim(style.depth());
        // Pilasters every four blocks and glowing vents between them, where the walls are still whole.
        for (int t = -r.hx; t <= r.hx; t += 2) {
            for (int[] p : new int[][]{{t, -r.hz - 1, 0, -1}, {t, r.hz + 1, 0, 1}, {-r.hx - 1, t, -1, 0},
                    {r.hx + 1, t, 1, 0}}) {
                int x = cx + p[0], z = cz + p[1];
                if (!level.getBlockState(new BlockPos(x, f + 3, z)).isAir() && Math.floorMod(t, 4) == 2) {
                    b.set(x, f + 3, z, grate);
                    b.set(x + p[2], f + 3, z + p[3], FrontierRegistries.LIT_RESONANCE_CRYSTAL.get());
                }
            }
        }
        for (int[] p : new int[][]{{-r.hx, -r.hz}, {r.hx, -r.hz}, {-r.hx, r.hz}, {r.hx, r.hz}}) {
            for (int y = f + 1; y <= f + r.h; y++) {
                b.set(cx + p[0], y, cz + p[1], y == f + r.h ? trim : FrontierRegistries.FORGE_STONE.get());
            }
        }
        // The Mechanist's cell on the west wall, with her workbench.
        for (int z = cz - 2; z <= cz + 2; z++) {
            for (int dy = 1; dy <= 3; dy++) {
                b.set(cx - 4, f + dy, z, Blocks.IRON_BARS);
            }
        }
        b.set(cx - 6, f + 1, cz - 2, FoundryBuilder.station("exile_core:bench_vise", "exile_core:bench_vise")); // vanilla's smithing table is cut (#3215)
        furnish.stocked(FoundrySuite.LABORATORY.palette, "barrel", cx - 6, f + 1, cz + 2, Direction.EAST,
                FoundryLoot.store(Theme.DEEP));
        b.set(cx - 6, f + 2, cz + 2, FoundryBuilder.candles(1));
        furnish.put(FoundrySuite.LABORATORY.palette, "lab", cx - 6, f + 2, cz - 2, Direction.EAST);
        furnish.put(FoundrySuite.LABORATORY.palette, "desk", cx - 6, f + 1, cz, Direction.EAST);
        furnish.put(FoundrySuite.LABORATORY.palette, "papers", cx - 6, f + 2, cz, Direction.EAST);
        b.chest(cx + 3, f + 1, cz - 5, FoundryLoot.chest(Theme.DEEP));
        b.chest(cx + 3, f + 1, cz + 5, FoundryLoot.chest(Theme.DEEP));
        // Amethyst growing in the corners: Starfall residue.
        for (int[] p : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
            b.set(cx + p[0], f, cz + p[1], Blocks.AMETHYST_BLOCK);
            b.set(cx + p[0], f + 1, cz + p[1], Blocks.AMETHYST_CLUSTER);
        }
        // The gate on a dais of crying obsidian, flanked by soul-fire braziers, under a ring of soul lanterns.
        for (int x = cx + 3; x <= cx + 6; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                b.set(x, f, z, Math.abs(z - cz) == 2 || x == cx + 3 ? FrontierRegistries.FORGE_BRICKS.get()
                        : Blocks.CRYING_OBSIDIAN);
            }
        }
        for (int z : new int[]{cz - 2, cz + 2}) {
            b.set(cx + 5, f + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
            b.set(cx + 5, f + 2, z, Blocks.SOUL_CAMPFIRE);
        }
        b.set(cx + 6, f + 3, cz, Blocks.END_ROD);
        for (int[] p : new int[][]{{0, -4}, {0, 4}, {-2, 0}, {2, 0}}) {
            b.set(cx + p[0], f + r.h, cz + p[1], FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
        }
        BlockPos gate = new BlockPos(cx + 5, f + 1, cz);
        level.setBlock(gate, FrontierRegistries.DESCENT_GATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        return new BlockPos[]{gate, new BlockPos(cx - 5, f + 1, cz)};
    }

    // ---- the prison layer's kinds ---------------------------------------------------------------------------

    /**
     * A cell block: a row of cells three wide behind iron bars along one wall, with whoever was in them. The side
     * is one with no way in along it ({@link #cellSide}), so the bars never close a route.
     */
    private void cells(Room r, Direction side) {
        Direction along = side.getClockWise();
        int depth = side.getAxis() == Direction.Axis.Z ? r.hz : r.hx;
        int half = side.getAxis() == Direction.Axis.Z ? r.hx : r.hz;
        int f = r.f;
        int door = b.roll(r.cx, f, r.cz, 2 * half + 1) - half;
        ResourceLocation palette = FoundrySuite.IRONS.palette;
        BlockState bars = furnish.pick(palette, "bars", r.cx, f, r.cz, null); // a cell block's bars are all one make
        if (bars == null) {
            bars = Blocks.IRON_BARS.defaultBlockState();
        }
        for (int t = -half; t <= half; t++) {
            boolean divider = Math.floorMod(t + half, 4) == 0;
            for (int d = 0; d <= 2; d++) {
                int x = r.cx + side.getStepX() * (depth - d) + along.getStepX() * t;
                int z = r.cz + side.getStepZ() * (depth - d) + along.getStepZ() * t;
                for (int y = f + 1; y <= f + 3; y++) {
                    if (divider) {
                        b.set(x, y, z, d == 2 ? FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y)
                                : FrontierRegistries.POLISHED_FOUNDRY_STONE.get().defaultBlockState());
                    } else if (d == 2) {
                        b.set(x, y, z, t == door && y < f + 3 ? Blocks.AIR.defaultBlockState() : bars);
                    }
                }
                b.set(x, f + 4, z, d == 2 ? FrontierRegistries.CUT_FOUNDRY_STONE.get()
                        : FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
                if (!divider && d == 0) {
                    switch (b.roll(x, f, z, 7)) {
                        case 0, 1 -> FoundryDecor.remains(b, x, f + 1, z);
                        case 2 -> FoundryDecor.chainDown(b, x, f + 4, z, 2, null);
                        case 3, 4 -> furnish.put(palette, "cell_floor", x, f + 1, z, side.getOpposite());
                        case 5 -> furnish.put(palette, "cell_wall", x, f + 2, z, side.getOpposite());
                        default -> {
                        }
                    }
                } else if (!divider && d == 1 && b.chance(x, f + 3, z, 3)) {
                    b.set(x, f + 3, z, Blocks.COBWEB);
                }
            }
        }
    }

    /** A wall of the room with no opening along it or into the three rows in front of it, tried in a hashed order. */
    private Direction cellSide(Room r) {
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        int start = b.roll(r.cx, r.f + 1, r.cz, 4);
        for (int n = 0; n < 4; n++) {
            Direction side = sides[(start + n) % 4];
            if (cellsFit(r, side)) {
                return side;
            }
        }
        return null;
    }

    private boolean cellsFit(Room r, Direction side) {
        Direction along = side.getClockWise();
        int depth = side.getAxis() == Direction.Axis.Z ? r.hz : r.hx;
        int half = side.getAxis() == Direction.Axis.Z ? r.hx : r.hz;
        for (int y = r.f + 1; y <= r.f + 4; y++) {
            for (int t = -half - 1; t <= half + 1; t++) {
                for (int d = -1; d <= 2; d++) {
                    int x = r.cx + side.getStepX() * (depth - d) + along.getStepX() * t;
                    int z = r.cz + side.getStepZ() * (depth - d) + along.getStepZ() * t;
                    boolean wall = d == -1 || Math.abs(t) == half + 1;
                    if (wall == air(x, y, z) && (wall || y <= r.f + 3)) {
                        return false; // a way in through the wall, or something already in the cells' rows
                    }
                }
            }
        }
        return true;
    }

    /**
     * An ossuary: the crew's bones laid in the walls with skulls looking out and candle stubs between them, and a
     * heap in the middle under a skull. Only a wall with stone behind it takes bones, so no niche opens a way
     * through.
     */
    private void ossuary(Room r) {
        int f = r.f;
        int x0 = r.cx - r.hx - 1, x1 = r.cx + r.hx + 1, z0 = r.cz - r.hz - 1, z1 = r.cz + r.hz + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean ringX = x == x0 || x == x1, ringZ = z == z0 || z == z1;
                if (ringX == ringZ) {
                    continue; // inside, or a corner
                }
                Direction in = ringX ? (x == x0 ? Direction.EAST : Direction.WEST)
                        : (z == z0 ? Direction.SOUTH : Direction.NORTH);
                for (int y = f + 2; y <= Math.min(f + 3, f + r.h - 1); y++) {
                    if (air(x, y, z) || !air(x + in.getStepX(), y, z + in.getStepZ())
                            || air(x - in.getStepX(), y, z - in.getStepZ())) {
                        continue;
                    }
                    int pick = b.roll(x, y, z, 10);
                    if (pick < 4) {
                        FoundryDecor.bones(b, x, y, z, in.getClockWise().getAxis());
                    } else if (pick < 6) {
                        FoundryDecor.wallSkull(b, x, y, z, in);
                    } else if (pick < 7 && y == f + 2) {
                        FoundryDecor.candleCluster(b, x, y, z);
                    }
                }
            }
        }
        if (air(r.cx, f + 1, r.cz) && air(r.cx, f + 2, r.cz)) {
            FoundryDecor.bones(b, r.cx, f + 1, r.cz, Direction.Axis.Y);
            FoundryDecor.skull(b, r.cx, f + 2, r.cz);
        }
        for (int[] p : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = r.cx + p[0], z = r.cz + p[1];
            if (b.chance(x, f + 1, z, 2) && air(x, f + 1, z)) {
                FoundryDecor.candleCluster(b, x, f + 1, z);
            }
        }
        int gx = r.cx - r.hx + 1, gz = r.cz + r.hz - 1;
        if (b.chance(r.cx, f + 4, r.cz, 2) && air(gx, f + 1, gz)) {
            b.chest(gx, f + 1, gz, FoundryLoot.GRAVE); // what they were buried with
        }
        if (air(r.cx + r.hx, f + r.h, r.cz - r.hz + 1)) {
            b.set(r.cx + r.hx, f + r.h, r.cz - r.hz + 1, Blocks.COBWEB);
        }
    }

    /**
     * Archive stacks: rows of shelves across the room with a walk down the middle and round the edge, candles on
     * the tops, and a lectern by the wall. A shelf only goes where the whole column is open floor.
     */
    private void stacks(Room r) {
        int f = r.f;
        for (int dz = -r.hz + 2; dz <= r.hz - 2; dz += 2) {
            for (int dx = -r.hx + 1; dx <= r.hx - 1; dx++) {
                int x = r.cx + dx, z = r.cz + dz;
                if (dx == 0 || air(x, f, z) || !air(x, f + 1, z) || !air(x, f + 2, z) || !air(x, f + 3, z)) {
                    continue;
                }
                for (int y = f + 1; y <= f + 3; y++) {
                    furnish.put(FoundrySuite.SCRIPTORIUM.palette, "bookcase", x, y, z, Direction.SOUTH);
                }
                if (r.h >= 5 && b.chance(x, f + 4, z, 4)) {
                    FoundryDecor.candleCluster(b, x, f + 4, z);
                }
            }
        }
        int lz = r.cz - r.hz; // a lectern at the end of the middle walk, against a whole wall
        if (air(r.cx, f + 1, lz) && !air(r.cx, f + 1, lz - 1) && !air(r.cx, f + 2, lz - 1)) {
            b.set(r.cx, f + 1, lz, Blocks.LECTERN.defaultBlockState()
                    .setValue(LecternBlock.FACING, Direction.SOUTH));
            FoundryDecor.candleCluster(b, r.cx + 1, f + 1, lz);
            if (air(r.cx - 1, f + 1, lz)) {
                b.chest(r.cx - 1, f + 1, lz, FoundryLoot.STACKS);
            }
        }
        if (air(r.cx + r.hx, f + r.h, r.cz + r.hz)) {
            b.set(r.cx + r.hx, f + r.h, r.cz + r.hz, Blocks.COBWEB);
        }
    }

    /**
     * The labyrinth's two-story Atrium (#1198): an open 5x5 central gallery well punched straight down into layer 1's
     * ceiling, ringed with iron-bar balustrades, four corner pillars, and a suspended lantern chandelier.
     */
    private void atrium(Room r) {
        int f = r.f;
        int well = Math.min(2, Math.min(r.hx, r.hz) - 2);
        if (well < 1) return;
        for (int dx = -well; dx <= well; dx++) {
            for (int dz = -well; dz <= well; dz++) {
                int x = r.cx + dx, z = r.cz + dz;
                for (int y = f - 5; y <= f; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
        int rim = well + 1;
        for (int dx = -rim; dx <= rim; dx++) {
            for (int dz = -rim; dz <= rim; dz++) {
                if (Math.abs(dx) != rim && Math.abs(dz) != rim) continue;
                int x = r.cx + dx, z = r.cz + dz;
                if (Math.abs(dx) == rim && Math.abs(dz) == rim) {
                    for (int y = f + 1; y <= f + r.h; y++) {
                        b.set(x, y, z, FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                    }
                } else if (air(x, f + 1, z)) {
                    b.set(x, f + 1, z, Blocks.IRON_BARS);
                }
            }
        }
        // Chandelier hanging into the center of the well
        for (int y = f + r.h; y >= f + 2; y--) {
            b.set(r.cx, y, r.cz, y == f + 2
                    ? FoundryBuilder.hanging(styleFor.apply(r.node.k()).hangingLight())
                    : Blocks.CHAIN.defaultBlockState());
        }
    }

    /**
     * Plate-triggered dart traps (Exile Core's turret trap mode, #1197 / #1198) and recessed dripstone spike pits in
     * selected rooms so the dungeon punishes careless sprinting while remaining readable by sight.
     */
    private void placeTraps(Room r, List<int[]> openings) {
        if (r.kind == Kind.ENTRY || r.kind == Kind.DESCENT || r.kind == Kind.VAULT || r.kind == Kind.ATRIUM) {
            return;
        }
        // 1. Plate-triggered dart trap inside a room's approach (~1 in 3 rooms)
        if ((r.kind == Kind.PLAIN || r.kind == Kind.LOOT || r.kind == Kind.THEMED || r.kind == Kind.COLLAPSE)
                && b.chance(r.cx, r.f + 77, r.cz, 3)) {
            placeDartTrap(r);
        }
        // 2. Recessed 3x3 dripstone spike pit with narrow catwalk on COLLAPSE and deep PLAIN rooms
        if ((r.kind == Kind.COLLAPSE || (r.kind == Kind.PLAIN && r.node.k() >= 1))
                && r.shafts.isEmpty() && r.hx >= 3 && r.hz >= 3 && b.chance(r.cx, r.f + 83, r.cz, 3)) {
            spikePit(r);
        }
    }

    private void placeDartTrap(Room r) {
        int f = r.f;
        // Look for a clear floor spot one block inside a solid wall so a dart trap fires across the room.
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        Direction side = dirs[b.roll(r.cx, f + 79, r.cz, dirs.length)];
        int wx = side.getStepX() != 0 ? r.cx + side.getStepX() * (r.hx + 1) : r.cx;
        int wz = side.getStepZ() != 0 ? r.cz + side.getStepZ() * (r.hz + 1) : r.cz;
        int px = wx - side.getStepX();
        int pz = wz - side.getStepZ();
        if (air(wx, f + 1, wz) || !air(px, f + 1, pz) || air(px, f, pz)) return;
        BlockState trap = com.cybersicilian.exile_core.defense.DefenseRegistry.DART_TRAP.get()
                .defaultBlockState()
                .setValue(com.cybersicilian.exile_core.defense.TurretBlock.FACING, side.getOpposite());
        b.set(wx, f + 1, wz, trap);
        b.set(px, f + 1, pz, Blocks.STONE_PRESSURE_PLATE);
    }

    private void spikePit(Room r) {
        int f = r.f;
        BlockState spike = Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP)
                .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP);
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = r.cx + dx, z = r.cz + dz;
                b.set(x, f - 3, z, style.floorA());
                b.set(x, f - 2, z, spike);
                b.set(x, f - 1, z, Blocks.AIR);
                b.set(x, f, z, dz == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
    }
}
