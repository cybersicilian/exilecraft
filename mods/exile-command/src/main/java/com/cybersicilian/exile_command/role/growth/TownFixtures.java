package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.YardPlan;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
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
import net.minecraft.world.item.Items;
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
public final class TownFixtures {
    /** The yard's ground, each way, and its stack height. */
    public static final int YARD_SIDE = 4, YARD_HEIGHT = 2;

    /** Interior cells of the town's own roped yards. Recheck that the rope is still there before using one. */
    public static List<BlockPos> yardCenters(ServerLevel level, java.util.UUID town) {
        var t = TownBuilds.get(level).existing(town).orElse(null);
        if (t == null) return List.of();
        var result = new ArrayList<BlockPos>();
        if (t.yard != null) result.add(t.yard.offset(YARD_SIDE / 2, 0, YARD_SIDE / 2));
        for (var corner : t.yards) result.add(corner.offset(YARD_SIDE / 2, 0, YARD_SIDE / 2));
        return result;
    }
    /** The notice board's length and height at its full size, and the square of ground kept for it. */
    static final int BOARD_SIDE = 3;
    /** How near and how far from the hall each is looked for. */
    static final int BOARD_NEAR = 3, BOARD_FAR = 9, YARD_NEAR = 8, YARD_FAR = 28;
    /** Yards roped beyond the first as the stores fill, before a storehouse must take the rest (#3340). */
    static final int MORE_YARDS = 2;
    /** Four loads of quarry spoil can fill four yards before the first street has its stone. */
    public static final int YARD_LIMIT = 5;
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
        boolean planned = layPlannedYard(level, t, town, ground);
        boolean crowded = !planned && t.yard != null && t.yards.size() < YARD_LIMIT - 1
                && CommonsBuilding.directed(level, town.id()) && CommonsBuilding.active(level, town.id()) && needsSpace(level, town.id());
        // A long stockpile marking may serve several adjacent bays. Use it before spare unzoned ground.
        if (crowded) planned = layPlannedYard(level, t, town, ground, true);
        changed |= planned;
        // Never bypass a pioneer's marked site by dropping the first rope on unmarked land.
        boolean marked = town.districts().largest(DistrictKind.STOCKPILE).isPresent()
                && CommonsBuilding.directed(level, town.id());
        if (t.yard == null && !marked) {
            int across = YARD_SIDE + 2; // the posts stand outside the ground
            Optional<BlockPos> at = spot(level, t, town, ground, across, 2, YARD_NEAR, YARD_FAR);
            if (at.isPresent() && CoreStores.ropeYard(level, at.get(), YARD_SIDE, YARD_HEIGHT)) {
                t.yard = at.get();
                changed = true;
            }
        }
        if (!planned && t.yard != null && (crowded || t.yards.size() < MORE_YARDS && CommonsTowns.storesFull(town.id()))) {
            // Its keepers had goods and no room for them: they rope another yard, farther out (#3340).
            Optional<BlockPos> at = spot(level, t, town, ground, YARD_SIDE + 2, 2, YARD_NEAR, YARD_FAR + 12);
            if (at.isPresent() && CoreStores.ropeYard(level, at.get(), YARD_SIDE, YARD_HEIGHT)) {
                t.yards.add(at.get());
                changed = true;
            }
        }
        return HallSigns.lay(level, t, town, ground) || changed;
    }

    /** A new district can claim a yard, without moving stores or replacing a broken rope. */
    static boolean layPlannedYard(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground) {
        return layPlannedYard(level, t, town, ground, false);
    }

    /** Simulate one more mining trip. A missing rope or unloaded yard is not evidence of a full one. */
    static boolean needsSpace(ServerLevel level, java.util.UUID town) {
        var centers = yardCenters(level, town);
        if (centers.isEmpty()) return false;
        for (var center : centers) {
            if (!level.hasChunkAt(center) || !CoreStores.publicPile(level, center)) return false;
            var load = new ItemStack(Items.COBBLESTONE, 32);
            if (CoreStores.deposit(level, center, YARD_SIDE / 2, load, true).isEmpty()) return false;
        }
        return true;
    }

    private static boolean layPlannedYard(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town,
                                           TownPlan.Ground ground, boolean overflow) {
        boolean pioneer = CommonsBuilding.pioneering(level, town.id());
        Home home = new Home(town.id(), town.hall());
        Optional<BlockPos> choice = plot(level, t, town, overflow, (x, z) -> {
            // The fixture pass must not overwrite a last harvestable plant while a worker is walking.
            if (pioneer) return YardSite.survey(level, home, ground, x, z, 0)
                    .filter(site -> site.work().isEmpty()).map(YardSite::corner);
            return flat(level, ground, x, z, YARD_SIDE + 2, 2)
                    .filter(y -> Math.abs(y - town.hall().getY()) <= TownGrowth.STORES - 2)
                    .map(y -> new BlockPos(x, y, z));
        });
        if (choice.isEmpty() || !CoreStores.ropeYard(level, choice.get(), YARD_SIDE, YARD_HEIGHT)) return false;
        if (t.yard == null) t.yard = choice.get();
        else t.yards.add(choice.get());
        return true;
    }

    /** Survey work and the actual rope share every reservation and road check. */
    static <T> Optional<T> plot(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, boolean overflow,
                                java.util.function.BiFunction<Integer, Integer, Optional<T>> assess) {
        if (t.yards.size() >= YARD_LIMIT - 1 || town.districts().largest(DistrictKind.STOCKPILE).isEmpty()
                || !CommonsBuilding.directed(level, town.id()) || !CommonsBuilding.active(level, town.id())) return Optional.empty();
        int side = YARD_SIDE + 2;
        var hall = town.hall();
        var used = yardCenters(level, town.id()).stream().map(p -> new YardPlan.Point(p.getX(), p.getZ())).toList();
        List<Sites.Rect> reserved = new ArrayList<>(taken(t));
        for (var site : t.sites.values()) Sites.rect(site).ifPresent(reserved::add);
        return YardPlan.choose(town.districts(), overflow ? List.of() : used, new YardPlan.Point(hall.getX(), hall.getZ()),
                side, 48, (x, z) -> {
                    if (!town.contains(x, z) || !town.contains(x + side - 1, z + side - 1)) return Optional.empty();
                    Sites.Rect rect = new Sites.Rect(x, z, x + side, z + side);
                    if (reserved.stream().anyMatch(r -> r.overlaps(rect, 1))) return Optional.empty();
                    return assess.apply(x, z);
                });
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
                    if (worked(town, x, z, across) || across == YARD_SIDE + 2 && civicLot(town, x, z, across)) continue;
                    Optional<Integer> y = flat(level, ground, x, z, across, high);
                    if (y.isPresent()) return Optional.of(new BlockPos(x, y.get(), z));
                }
            }
        }
        return Optional.empty();
    }

    /** Spare storage may never preempt a marked housing, shop or workplace site. */
    private static boolean civicLot(CommonsTowns.View town, int x0, int z0, int across) {
        for (var d : town.districts().all()) {
            if (d.kind != DistrictKind.RESIDENTIAL && d.kind != DistrictKind.COMMERCIAL && d.kind != DistrictKind.WORKSHOP) continue;
            for (int x = x0; x < x0 + across; x++)
                for (int z = z0; z < z0 + across; z++)
                    if (d.cells.contains(x, z)) return true;
        }
        return false;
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
