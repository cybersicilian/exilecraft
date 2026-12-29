package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The fittings every town has by its hall, whatever its culture (Ian 2026-12-11: "shouldn't settlements have
 * physical stockpiles?" and "we probably will want noticeboards of course too"):
 *
 * <ul>
 *   <li><b>A stockpile yard</b>, roped by the town's folk as a player ropes one (Exile Core's stockpiles): a square of
 *   {@link #YARD_SIDE} by {@link #YARD_SIDE} ground, {@link #YARD_HEIGHT} high, a few steps off the hall. It is where
 *   the town's goods stand where everyone can see them (Exile Commons carries its books' goods out to it,
 *   {@code StoreKeeping}), where its builders take their blocks from, and where a thief can help themselves.</li>
 *   <li><b>A notice board</b> (Exile Legends' {@code notice_board}, three wide and three high) beside the hall, where the town's asks are pinned:
 *   the reeve's, its folk's errands, and the goods its builders are waiting on ({@code BuildAsks}).</li>
 *   <li><b>Town Hall signs</b> along the streets or on the approaches to the hall.</li>
 *   <li><b>A Census Board</b> by the ledger or on clear ground near the hall, including in older towns.</li>
 * </ul>
 *
 * Each is laid once, on the first growth pass the hall is loaded with room for it, and remembered; one a player takes
 * away is not put back. Their footprints are reserved by {@link Sites#cut}. They avoid working ground ({@link #WORKED}: a field, a
 * pit, a woodlot, a pasture, a road): a yard roped over a pit's cells put its posts on blocks the miners then left.
 */
final class TownFixtures {
    /** The yard's ground, each way, and its stack height. */
    static final int YARD_SIDE = 4, YARD_HEIGHT = 2;
    /** The notice board's length and height at its full size, and the square of ground kept for it. */
    static final int BOARD_SIDE = 3;
    /** How near and how far from the hall each is looked for. */
    static final int BOARD_NEAR = 3, BOARD_FAR = 9, YARD_NEAR = 8, YARD_FAR = 28;
    /** Yards roped beyond the first as the stores fill, before a storehouse must take the rest (#3340). */
    static final int MORE_YARDS = 2;
    static final ResourceLocation BOARD = ResourceLocation.fromNamespaceAndPath("exile_legends", "notice_board");
    /** The districts whose painted ground is worked as it lies, so nothing of the town's is stood on it. */
    static final java.util.Set<DistrictKind> WORKED = java.util.EnumSet.of(DistrictKind.FIELD, DistrictKind.MINE,
            DistrictKind.WOODLOT, DistrictKind.PASTURE, DistrictKind.ROAD, DistrictKind.FISHERY, DistrictKind.GARDEN,
            DistrictKind.HUNTING_GROUND);

    private TownFixtures() {
    }

    /** Lays what the town still lacks; true when anything was laid. */
    static boolean lay(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground) {
        boolean changed = CensusFixture.lay(level, t, town);
        if (t.board == null) {
            Optional<Block> board = BuiltInRegistries.BLOCK.getOptional(BOARD);
            if (board.isPresent()) {
                Optional<BlockPos> at = spot(level, t, town, ground, BOARD_SIDE, BOARD_SIDE, BOARD_NEAR, BOARD_FAR).map(c -> c.offset(1, 0, 1))
                        .or(() -> spot(level, t, town, ground, 1, 2, BOARD_NEAR, BOARD_FAR));   // no room for the full size: a small one
                if (at.isPresent()) {
                    BlockState s = facingHall(board.get().defaultBlockState(), at.get(), town.hall());
                    if (s.canSurvive(level, at.get())) {
                        level.setBlock(at.get(), s, Block.UPDATE_ALL);
                        board.get().setPlacedBy(level, at.get(), s, null, ItemStack.EMPTY);   // the board opens to its full size itself
                        t.board = at.get();
                        changed = true;
                    }
                }
            }
        }
        if (t.yard == null) {
            int across = YARD_SIDE + 2; // the posts stand outside the ground
            Optional<BlockPos> at = spot(level, t, town, ground, across, 2, YARD_NEAR, YARD_FAR);
            if (at.isPresent() && CoreStores.ropeYard(level, at.get(), YARD_SIDE, YARD_HEIGHT)) {
                t.yard = at.get();
                changed = true;
            }
        }
        if (t.yard != null && t.yards.size() < MORE_YARDS && CommonsTowns.storesFull(town.id())) {
            // Its keepers had goods and no room for them: they rope another yard, farther out (#3340).
            Optional<BlockPos> at = spot(level, t, town, ground, YARD_SIDE + 2, 2, YARD_NEAR, YARD_FAR + 12);
            if (at.isPresent() && CoreStores.ropeYard(level, at.get(), YARD_SIDE, YARD_HEIGHT)) {
                t.yards.add(at.get());
                changed = true;
            }
        }
        return HallSigns.lay(level, t, town, ground) || changed;
    }

    /** The board's notes turned to the hall, so folk coming out of it read them (a board without a facing as it is). */
    static BlockState facingHall(BlockState s, BlockPos at, BlockPos hall) {
        if (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s;
        int dx = hall.getX() - at.getX(), dz = hall.getZ() - at.getZ();
        Direction d = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? Direction.EAST : Direction.WEST)
                : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
        return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
    }

    /** A clear column with solid, dry support for a freestanding fitting. */
    static boolean floor(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) return false;
        var base = level.getBlockState(p.below());
        return !base.hasBlockEntity() && base.getFluidState().isEmpty() && base.isFaceSturdy(level, p.below(), Direction.UP);
    }

    /** The ground the town's fixtures take, as rects for {@link Sites#cut}. */
    static List<Sites.Rect> taken(TownBuilds.Town t) {
        List<Sites.Rect> out = new ArrayList<>();
        if (t.board != null) {   // its foot is the middle of its ground; a small one keeps the room to grow into
            out.add(new Sites.Rect(t.board.getX() - 1, t.board.getZ() - 1, t.board.getX() + 2, t.board.getZ() + 2));
        }
        List<BlockPos> posts = new ArrayList<>(t.hallSigns);
        if (t.census != null) posts.add(t.census);
        for (BlockPos post : posts) {
            int x = post.getX(), z = post.getZ();
            out.add(new Sites.Rect(x, z, x + 1, z + 1));
        }
        int across = YARD_SIDE + 2;
        List<BlockPos> yards = new ArrayList<>(t.yards);
        if (t.yard != null) yards.add(t.yard);
        for (BlockPos y : yards) out.add(new Sites.Rect(y.getX(), y.getZ(), y.getX() + across, y.getZ() + across));
        return out;
    }

    /**
     * The first corner, nearest the hall, of a flat, dry square {@code across} wide between {@code near} and {@code far}
     * blocks out, clear of every site and fixture, with open air {@code high} blocks up from it; empty when there is none in loaded ground.
     */
    static Optional<BlockPos> spot(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground,
                                   int across, int high, int near, int far) {
        BlockPos hall = town.hall();
        List<Sites.Rect> taken = new ArrayList<>();
        for (TownBuilds.Site s : t.sites.values()) Sites.rect(s).ifPresent(taken::add);
        taken.addAll(taken(t));
        for (int r = near; r <= far; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue; // the ring at r only
                    int x = hall.getX() + dx, z = hall.getZ() + dz;
                    if (!town.contains(x, z) || !town.contains(x + across - 1, z + across - 1)) continue;
                    Sites.Rect here = new Sites.Rect(x, z, x + across, z + across);
                    if (taken.stream().anyMatch(o -> o.overlaps(here, 1))) continue;
                    if (worked(town, x, z, across)) continue;
                    Optional<Integer> y = flat(level, ground, x, z, across, high);
                    if (y.isPresent()) return Optional.of(new BlockPos(x, y.get(), z));
                }
            }
        }
        return Optional.empty();
    }

    /** Whether any column of the square is ground one of the town's {@link #WORKED} districts covers. */
    static boolean worked(CommonsTowns.View town, int x0, int z0, int across) {
        for (int x = x0; x < x0 + across; x++) {
            for (int z = z0; z < z0 + across; z++) {
                for (com.cybersicilian.exile.rules.district.Districts.District d : town.districts().at(x, z)) {
                    if (WORKED.contains(d.kind)) return true;
                }
            }
        }
        return false;
    }

    /** The open level of a square of ground when every column of it is loaded, dry (and off the shore) and level, with air over it. */
    private static Optional<Integer> flat(ServerLevel level, TownPlan.Ground ground, int x0, int z0, int across, int high) {
        if (!TownPlan.dry(new Sites.Rect(x0, z0, x0 + across, z0 + across), ground, 1)) return Optional.empty();
        int y = Integer.MIN_VALUE;
        for (int x = x0; x < x0 + across; x++) {
            for (int z = z0; z < z0 + across; z++) {
                if (!level.isLoaded(new BlockPos(x, level.getMinBuildHeight(), z)) || ground.wet(x, z)) return Optional.empty();
                int h = ground.surface(x, z);
                if (y == Integer.MIN_VALUE) y = h;
                else if (h != y) return Optional.empty();
                BlockPos p = new BlockPos(x, h, z);
                if (!level.getBlockState(p).canBeReplaced()) return Optional.empty();
                for (int up = 1; up < high; up++) if (!level.getBlockState(p.above(up)).isAir()) return Optional.empty();
            }
        }
        return Optional.of(y);
    }
}
