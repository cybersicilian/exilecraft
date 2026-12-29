package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One census stand per settlement, including towns whose yard and notice board predate the census. */
final class CensusFixture {
    static final ResourceLocation BOARD = ResourceLocation.fromNamespaceAndPath("exile_legends", "census_board");
    private static final ResourceLocation DESK = ResourceLocation.fromNamespaceAndPath("exile_commons", "town_ledger");
    private static final int RANGE = TownFixtures.BOARD_FAR;
    private static final int[] FLOORS = {0, 1, -1, 2, -2};

    private CensusFixture() {}

    /** A dedicated hall can be a separate lot down the street. Use its rotated ledger point. */
    static BlockPos anchor(TownBuilds.Town t, CommonsTowns.View town) {
        return t.sites.values().stream().filter(s -> s.complete && TownPlan.townHall(s.blueprint))
                .flatMap(s -> SitePoints.of(s, t.works.get(s.id)).stream())
                .filter(p -> p.kind().equals("ledger")).map(SitePoints.At::pos)
                .filter(p -> town.contains(p.getX(), p.getZ()))
                .min(Comparator.comparingDouble(p -> p.distSqr(town.hall()))).orElse(town.hall());
    }

    static boolean lay(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town) {
        if (t.census != null || level.getGameTime() < t.retryCensus) return false;
        Block board = BuiltInRegistries.BLOCK.getOptional(BOARD).orElse(null);
        return board != null && lay(level, t, town, board);
    }

    /** The block is supplied separately so Command's own GameTests can run without Legends installed. */
    static boolean lay(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, Block board) {
        if (t.census != null) return false;
        BlockPos hall = anchor(t, town);
        // Never load a chunk for a fitting, or mistake a partially loaded hall for one without a board.
        int edge = RANGE + 1;
        for (int cx = (hall.getX() - edge) >> 4; cx <= (hall.getX() + edge) >> 4; cx++) {
            for (int cz = (hall.getZ() - edge) >> 4; cz <= (hall.getZ() + edge) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
            }
        }
        Block desk = BuiltInRegistries.BLOCK.getOptional(DESK).orElse(null);
        BlockPos nearest = hall;
        boolean foundDesk = false;
        for (BlockPos p : BlockPos.betweenClosed(hall.offset(-RANGE, -3, -RANGE), hall.offset(RANGE, 3, RANGE))) {
            if (!town.contains(p.getX(), p.getZ())) continue;
            Block block = level.getBlockState(p).getBlock();
            if (block == board) {
                t.census = p.immutable();
                return true;
            }
            if (block == desk && (!foundDesk || p.distSqr(hall) < nearest.distSqr(hall))) {
                nearest = p.immutable();
                foundDesk = true;
            }
        }

        BlockPos centre = nearest;
        List<Sites.Rect> taken = Sites.cut(t);
        for (var site : t.sites.values()) {
            // The hall's own finished floor is the one building where we want a fitting.
            Sites.rect(site).filter(r -> !site.complete || !inside(r, hall) && !inside(r, centre)).ifPresent(taken::add);
        }
        for (int[] s : CommonsTowns.shops(level, town.id())) taken.add(new Sites.Rect(s[0], s[1], s[2], s[3]));
        var facing = level.getBlockState(centre).getOptionalValue(BlockStateProperties.HORIZONTAL_FACING);
        if (facing.isPresent()) {
            Direction side = facing.get().getClockWise();
            for (Direction d : List.of(side, side.getOpposite())) {
                if (place(level, t, town, board, taken, hall, centre.relative(d))) return true;
            }
        }
        // Walk the actual floor, not a heightmap which can put the stand on the roof or above an underwater hall.
        for (BlockPos p : BlockPos.withinManhattan(centre, RANGE, 0, RANGE)) {
            if (p.distManhattan(centre) < 2) continue;
            for (int dy : FLOORS) {
                if (place(level, t, town, board, taken, hall, p.offset(0, dy, 0))) return true;
            }
        }
        t.retryCensus = level.getGameTime() + 1200; // No safe spot yet. Retry in a minute, without writing the save.
        return false;
    }

    private static boolean inside(Sites.Rect r, BlockPos p) {
        return p.getX() >= r.x0() && p.getX() < r.x1() && p.getZ() >= r.z0() && p.getZ() < r.z1();
    }

    private static boolean floor(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) return false;
        var base = level.getBlockState(p.below());
        return !base.hasBlockEntity() && base.getFluidState().isEmpty() && base.isFaceSturdy(level, p.below(), Direction.UP);
    }

    private static boolean place(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, Block board,
                                 List<Sites.Rect> taken, BlockPos hall, BlockPos p) {
        int x = p.getX(), z = p.getZ();
        if (Math.abs(x - hall.getX()) > RANGE || Math.abs(z - hall.getZ()) > RANGE
                || Math.abs(p.getY() - hall.getY()) > 3 || !town.contains(x, z) || !floor(level, p)) return false;
        if (TownFixtures.worked(town, x, z, 1) || taken.stream().anyMatch(r -> inside(r, p))) return false;
        // Leave a walkable corner beside the reader. Never plug a door or a one-wide passage.
        boolean ns = false, ew = false;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = p.relative(direction);
            if (level.getBlockState(side).getBlock() instanceof DoorBlock) return false;
            if (!floor(level, side)) continue;
            if (direction.getAxis() == Direction.Axis.X) ew = true;
            else ns = true;
        }
        var state = TownFixtures.facingHall(board.defaultBlockState(), p, hall);
        if (!ns || !ew || !state.canSurvive(level, p) || !level.isUnobstructed(state, p, CollisionContext.empty())) return false;
        if (!level.setBlock(p, state, Block.UPDATE_ALL) || !level.getBlockState(p).is(board)) return false;
        t.census = p.immutable();
        return true;
    }
}
