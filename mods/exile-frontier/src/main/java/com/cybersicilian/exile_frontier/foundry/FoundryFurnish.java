package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Room;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Theme;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Furnishes the Foundry from its decor palettes ({@link FoundrySuite}): floor pieces along the walls, fittings on
 * them, and what hangs from the ceiling. Pieces stand only where there is something to stand on, hang from or lean
 * against, and never in a way in, on a stair or where a ladder will come down, so furnishing can't close a route.
 * Barrels, crates and pots get the place's loot, in what Lootr makes per-player: a cupboard, urn or other piece Lootr
 * can't take stays furniture, empty ({@code LootHolds}). Every choice is a hash of the position.
 */
final class FoundryFurnish {
    private static final Set<String> STORES = Set.of("barrel", "crate", "cask", "cabinet");
    private static final Set<String> POTS = Set.of("pot", "urn");

    private final FoundryBuilder b;
    private final ServerLevel level;
    private Set<Long> clear = Set.of(); // the columns to leave open in the room being furnished

    FoundryFurnish(FoundryBuilder b) {
        this.b = b;
        this.level = b.level();
    }

    // ---- one piece ------------------------------------------------------------------------------------------

    /** The block a palette's role has at a position, or null when nothing fills it. */
    BlockState pick(ResourceLocation palette, String role, int x, int y, int z, Direction facing) {
        return DecorPalettes.state(palette, role, Map.of(), facing,
                RandomSource.create(b.roll(x, y, z, Integer.MAX_VALUE)));
    }

    /** Places a palette's piece, whole when it takes two blocks; false when it doesn't fit or nothing fills the role. */
    boolean put(ResourceLocation palette, String role, int x, int y, int z, Direction facing) {
        BlockState s = pick(palette, role, x, y, z, facing);
        BlockPos pos = new BlockPos(x, y, z);
        if (s == null || s.isAir() || !level.getBlockState(pos).isAir() || !s.canSurvive(level, pos)) {
            return false;
        }
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            if (!level.getBlockState(pos.above()).isAir()) {
                return false;
            }
            b.set(x, y, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
            b.set(x, y + 1, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            return true;
        }
        if (s.hasProperty(BlockStateProperties.BED_PART)) {
            return bed(s, pos, facing);
        }
        b.set(x, y, z, s);
        return true;
    }

    /** Joins a piece with what stands beside it (a run of tables or benches): the builder sets no neighbour updates. */
    void join(int x, int y, int z) {
        BlockPos at = new BlockPos(x, y, z);
        b.set(x, y, z, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(level.getBlockState(at), level, at));
    }

    /** A bed, or a sarcophagus, along the wall it lies against. */
    private boolean bed(BlockState s, BlockPos foot, Direction facing) {
        if (facing == null || !s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return false;
        }
        for (Direction along : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            BlockPos head = foot.relative(along);
            if (level.getBlockState(head).isAir() && sturdy(head.below(), Direction.UP)
                    && !clear.contains(BlockPos.asLong(head.getX(), 0, head.getZ()))) {
                BlockState laid = s.setValue(BlockStateProperties.HORIZONTAL_FACING, along);
                b.set(foot.getX(), foot.getY(), foot.getZ(), laid.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
                b.set(head.getX(), head.getY(), head.getZ(), laid.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
                return true;
            }
        }
        return false;
    }

    /** Places a piece and, when it is a store or a pot, puts the place's loot in it. */
    boolean stocked(ResourceLocation palette, String role, int x, int y, int z, Direction facing, ResourceKey<LootTable> store) {
        if (!put(palette, role, x, y, z, facing)) {
            return false;
        }
        ResourceKey<LootTable> loot = STORES.contains(role) ? store : POTS.contains(role) ? FoundryLoot.POT : null;
        BlockPos at = new BlockPos(x, y, z);
        BlockState hold = loot != null ? LootHolds.findFor(level.getBlockState(at)) : null; // a store becomes a find
        if (hold != null) {                                                                   // (docs/loot-finds.md);
            if (hold != level.getBlockState(at)) level.setBlock(at, hold, net.minecraft.world.level.block.Block.UPDATE_CLIENTS); // furniture stays empty
            RandomizableContainer.setBlockEntityLootTable(level, level.random, at, loot);
        }
        return true;
    }

    /** A floor piece with what stands on it and, when {@code front} allows, what stands before it. */
    private boolean piece(FoundrySuite suite, FoundrySuite.Piece p, int x, int y, int z, Direction facing, boolean front,
                          ResourceKey<LootTable> store) {
        if (!stocked(suite.palette, p.base(), x, y, z, facing, store)) {
            return false;
        }
        if (p.on() != null) {
            put(suite.palette, p.on(), x, y + 1, z, facing);
        }
        if (p.front() != null && front) {
            int fx = x + facing.getStepX(), fz = z + facing.getStepZ();
            if (sturdy(new BlockPos(fx, y - 1, fz), Direction.UP) && !clear.contains(BlockPos.asLong(fx, 0, fz))) {
                put(suite.palette, p.front(), fx, y, fz, facing.getOpposite());
            }
        }
        return true;
    }

    private boolean sturdy(BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face);
    }

    private boolean air(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z)).isAir();
    }

    // ---- a labyrinth room --------------------------------------------------------------------------------------

    /**
     * Furnishes a room: of the open wall cells, {@code floorPercent} in a hundred get a floor piece and
     * {@code wallPercent} a fitting; {@code ceilingPercent} of the open ceiling gets something hung; {@code middle}
     * sets the suite's piece in the middle.
     */
    void room(Room r, FoundrySuite suite, Theme theme, List<int[]> openings, int floorPercent, int wallPercent,
              int ceilingPercent, boolean middle) {
        clear = keepClear(r, openings);
        ResourceKey<LootTable> store = FoundryLoot.store(theme);
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                if (clear.contains(BlockPos.asLong(x, 0, z))) {
                    continue;
                }
                Direction in = facingIn(r, x, z);
                if (in != null) {
                    // A chair stands out from the wall only in a room wide enough to walk round it, off the middle lines.
                    boolean front = r.hx >= 3 && r.hz >= 3
                            && Math.abs(in.getAxis() == Direction.Axis.X ? z - r.cz : x - r.cx) > 1;
                    wallCell(suite, x, r.f, z, in, floorPercent, wallPercent, front, store);
                }
                if (b.roll(x, r.f + 41, z, 100) < ceilingPercent) {
                    hang(suite, x, r.f + r.h, z, r.h);
                }
            }
        }
        if (middle && !clear.contains(BlockPos.asLong(r.cx, 0, r.cz)) && air(r.cx, r.f + 2, r.cz)
                && sturdy(new BlockPos(r.cx, r.f, r.cz), Direction.UP)) {
            Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
            piece(suite, suite.middle, r.cx, r.f + 1, r.cz, sides[b.roll(r.cx, r.f + 2, r.cz, 4)], false, store);
        }
        clear = Set.of();
    }

    /** One cell along a wall, over a floor at f and facing {@code in}: perhaps a floor piece, perhaps a fitting on the wall. */
    void wallCell(FoundrySuite suite, int x, int f, int z, Direction in, int floorPercent, int wallPercent, boolean front,
                  ResourceKey<LootTable> store) {
        BlockPos behind = new BlockPos(x - in.getStepX(), f + 1, z - in.getStepZ());
        boolean stood = false;
        if (b.roll(x, f + 31, z, 100) < floorPercent && air(x, f + 1, z) && air(x, f + 2, z)
                && sturdy(new BlockPos(x, f, z), Direction.UP) && sturdy(behind, in)) {
            FoundrySuite.Piece p = suite.floor.get(b.roll(x, f + 32, z, suite.floor.size()));
            stood = piece(suite, p, x, f + 1, z, in, front, store);
        }
        int y = stood ? f + 3 : f + 2 + b.roll(x, f + 33, z, 2);
        if (b.roll(x, f + 34, z, 100) < wallPercent && sturdy(behind.atY(y), in)) {
            put(suite.palette, suite.wall.get(b.roll(x, f + 35, z, suite.wall.size())), x, y, z, in);
        }
    }

    /** Something hung under the ceiling, on a link or two of chain where the room is high enough to walk under it. */
    private void hang(FoundrySuite suite, int x, int top, int z, int height) {
        if (!air(x, top, z) || !sturdy(new BlockPos(x, top + 1, z), Direction.DOWN)) {
            return;
        }
        String role = suite.ceiling.get(b.roll(x, top, z, suite.ceiling.size()));
        boolean chain = role.equals("chain") || role.equals("hook");
        int links = chain ? Math.max(1, height - 4) : height >= 6 && !role.equals("bell") ? 1 : 0;
        String link = suite.palette.getPath().equals(FoundrySuite.Palette.FORGE) ? "hook" : "chain";
        int y = top;
        for (int i = 0; i < links && put(suite.palette, link, x, y, z, null); i++) {
            y--;
        }
        if (!chain) {
            put(suite.palette, role, x, y, z, Direction.NORTH);
        }
    }

    /** The way a cell by a wall faces, into the room; null for a corner or a cell with no wall behind it. */
    private static Direction facingIn(Room r, int x, int z) {
        boolean wx = Math.abs(x - r.cx) == r.hx, wz = Math.abs(z - r.cz) == r.hz;
        if (wx == wz) {
            return null;
        }
        return wx ? (x < r.cx ? Direction.EAST : Direction.WEST) : (z < r.cz ? Direction.SOUTH : Direction.NORTH);
    }

    /** The columns to leave open: by each way in, round any stair or ladder, and where a shaft will be cut. */
    Set<Long> keepClear(Room r, List<int[]> openings) {
        Set<Long> out = new HashSet<>();
        for (int[] o : openings) {
            around(out, o[0], o[2], 1);
        }
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                for (int y = r.f + 1; y < r.f + r.h; y++) {
                    BlockState s = level.getBlockState(new BlockPos(x, y, z));
                    if (s.is(BlockTags.CLIMBABLE) || s.getBlock() instanceof StairBlock) {
                        around(out, x, z, 1);
                    }
                }
            }
        }
        for (Room o : r.shafts) {
            Room upper = o.f > r.f ? o : r, lower = upper == o ? r : o;
            int[] p = LabyrinthCarver.shaftAt(upper, lower);
            around(out, p[0], p[1], 2);
        }
        return out;
    }

    private static void around(Set<Long> out, int x, int z, int d) {
        for (int dx = -d; dx <= d; dx++) {
            for (int dz = -d; dz <= d; dz++) {
                out.add(BlockPos.asLong(x + dx, 0, z + dz));
            }
        }
    }
}
