package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where a town puts a new building (#2508): a footprint on fairly level dry ground inside the town, clear of its other
 * blueprint buildings and of the hall, and inside a district of the blueprint's kind when the town has painted one
 * (houses in the residential quarter, workshops in the workshop quarter, docs/plans/districts.md D8, D9); with none
 * painted, anywhere not claimed by another kind or a road. The search spirals out from that district's middle, else
 * the hall, and turns the building to face back toward it. Uneven ground is taken (#2519): the site's level is the
 * footprint's median height, and the town's builders cut and fill to it before the first stage goes up
 * ({@code BuildWork.groundwork}, Kinniken's terrain levelling done by hand). Ground rising and falling more than
 * {@link #MAX_LEVEL} is passed over, which growth counts as a failed placement. When the town has drawn a road, lots
 * beside it come first (#2748, {@link #roadside}): {@link #GAP} back from its edge, turned to face it, so a quarter's
 * houses line its streets; the spiral is the fallback when no roadside lot fits.
 */
public final class Sites {
    /** Free ground kept round each building, and round the hall. */
    static final int MARGIN = 2, HALL_CLEAR = 6;
    /** The most a footprint's ground may rise and fall: the builders level up to this much. */
    static final int MAX_LEVEL = 5;
    /** Search spacing and how many spots one search tries. */
    static final int STRIDE = 3, TRIES = 600;
    /** Cells left between a roadside building and the road's edge: a doorstep, inside {@link #MARGIN}. */
    static final int GAP = 1;
    /** Millénaire's sides, 0 north, 1 east, 2 south, 3 west, as steps in x and z. */
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    /** Turns by count clockwise. */
    private static final Rotation[] BY_TURNS = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

    private Sites() {
    }

    /** Where a building goes and which way it turns. */
    public record Placement(BlockPos origin, Rotation rotation) {
    }

    /** A footprint on the ground: x and z, from min (inclusive) to max (exclusive). */
    record Rect(int x0, int z0, int x1, int z1) {
        boolean overlaps(Rect o, int margin) {
            return x0 - margin < o.x1 && o.x0 < x1 + margin && z0 - margin < o.z1 && o.z0 < z1 + margin;
        }
    }

    /** The ground a standing site covers. */
    static Optional<Rect> rect(TownBuilds.Site s) {
        return Blueprints.INSTANCE.get(s.blueprint).flatMap(b -> b.variant(s.variant)).flatMap(v -> v.stage(0)).map(st -> {
            int[] fp = StageSteps.footprint(st.size(), s.rotation);
            return new Rect(s.origin.getX(), s.origin.getZ(), s.origin.getX() + fp[0], s.origin.getZ() + fp[1]);
        });
    }

    public static Optional<Placement> find(ServerLevel level, CommonsTowns.View town, Blueprint bp, Blueprint.Variant v,
                                           Collection<TownBuilds.Site> standing) {
        Blueprint.Stage first = v.stage(0).orElse(null);
        if (first == null) return Optional.empty();
        List<Rect> taken = new ArrayList<>();
        for (TownBuilds.Site s : standing) rect(s).ifPresent(taken::add);
        BlockPos hall = town.hall();
        taken.add(new Rect(hall.getX() - HALL_CLEAR, hall.getZ() - HALL_CLEAR, hall.getX() + HALL_CLEAR, hall.getZ() + HALL_CLEAR));
        DistrictKind kind = DistrictKind.of(bp.district()).orElse(DistrictKind.RESIDENTIAL);
        Optional<Districts.District> quarter = town.districts().largest(kind);
        int[] centre = quarter.map(d -> d.cells.middle()).orElse(new int[] {hall.getX(), hall.getZ()});
        Optional<Placement> byRoad = roadside(level, town, first, v.orientation(), taken, kind, quarter.isPresent(), centre);
        if (byRoad.isPresent()) return byRoad;
        int tries = 0;
        for (int ring = 0; ring * STRIDE <= com.cybersicilian.exile_commons.town.TownGround.RADIUS && tries < TRIES; ring++) {
            for (int[] at : ring(centre[0], centre[1], ring * STRIDE)) {
                if (++tries > TRIES) break;
                for (Rotation r : facing(at, hall, v.orientation())) {
                    int[] fp = StageSteps.footprint(first.size(), r);
                    Rect rect = new Rect(at[0], at[1], at[0] + fp[0], at[1] + fp[1]);
                    if (taken.stream().anyMatch(t -> t.overlaps(rect, MARGIN))) continue;
                    if (!ground(town, rect, kind, quarter.isPresent())) continue;
                    Optional<Integer> base = level(level, rect);
                    if (base.isPresent()) return Optional.of(new Placement(new BlockPos(at[0], base.get() + first.ground(), at[1]), r));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * A lot beside one of the town's drawn roads ({@link DistrictKind#crosses()}), nearest {@code centre} first: for each
     * road cell with open ground on a side, the footprint stands {@link #GAP} off that edge, centred on the cell, turned so
     * the plan's front faces the road; held to the same ground, clearance and level as the spiral. Empty with no road.
     */
    static Optional<Placement> roadside(ServerLevel level, CommonsTowns.View town, Blueprint.Stage first, int orientation,
                                        List<Rect> taken, DistrictKind kind, boolean quarter, int[] centre) {
        List<Districts.District> roads = town.districts().all().stream().filter(d -> d.kind.crosses()).toList();
        if (roads.isEmpty()) return Optional.empty();
        List<int[]> edges = new ArrayList<>();   // {x, z, side}: a road cell and the side of it that is off the road
        for (Districts.District d : roads) {
            d.cells.forEach((x, z) -> {
                for (int side = 0; side < 4; side++) {
                    int nx = x + DX[side], nz = z + DZ[side];
                    if (roads.stream().noneMatch(o -> o.cells.contains(nx, nz))) edges.add(new int[] {x, z, side});
                }
            });
        }
        edges.sort(Comparator.comparingLong(e -> (long) (e[0] - centre[0]) * (e[0] - centre[0]) + (long) (e[1] - centre[1]) * (e[1] - centre[1])));
        for (int i = 0; i < Math.min(TRIES, edges.size()); i++) {
            int[] e = edges.get(i);
            Rotation r = BY_TURNS[Math.floorMod((e[2] + 2) % 4 - orientation, 4)];   // front back across, to the road
            int[] fp = StageSteps.footprint(first.size(), r);
            int x0 = switch (e[2]) {
                case 1 -> e[0] + 1 + GAP;
                case 3 -> e[0] - GAP - fp[0];
                default -> e[0] - fp[0] / 2;
            };
            int z0 = switch (e[2]) {
                case 2 -> e[1] + 1 + GAP;
                case 0 -> e[1] - GAP - fp[1];
                default -> e[1] - fp[1] / 2;
            };
            Rect rect = new Rect(x0, z0, x0 + fp[0], z0 + fp[1]);
            if (taken.stream().anyMatch(t -> t.overlaps(rect, MARGIN))) continue;
            if (!ground(town, rect, kind, quarter)) continue;
            Optional<Integer> base = level(level, rect);
            if (base.isPresent()) return Optional.of(new Placement(new BlockPos(x0, base.get() + first.ground(), z0), r));
        }
        return Optional.empty();
    }

    /** The side (0 north, 1 east, 2 south, 3 west) a plan's front faces once turned: its orientation plus the turns. */
    static int faces(int orientation, Rotation r) {
        return Math.floorMod(orientation + Arrays.asList(BY_TURNS).indexOf(r), 4);
    }

    /** The points on a square ring of half-width {@code r} round (x, z); the centre alone at 0. */
    static List<int[]> ring(int x, int z, int r) {
        if (r == 0) return List.of(new int[] {x, z});
        List<int[]> out = new ArrayList<>();
        for (int d = -r; d < r; d += STRIDE) {
            out.add(new int[] {x + d, z - r});
            out.add(new int[] {x + r, z + d});
            out.add(new int[] {x - d, z + r});
            out.add(new int[] {x - r, z - d});
        }
        return out;
    }

    /**
     * Turns to try, best first: the one that sets the plan's front ({@code orientation}, Millénaire's 0 north, 1 east,
     * 2 south, 3 west) facing the hall, then the others. The reading is checked against the converted plans (#2519):
     * their door points (his path starts) lie on the side the code names, {@code tools/millenaire/test_convert.py}.
     */
    static List<Rotation> facing(int[] at, BlockPos hall, int orientation) {
        int dx = hall.getX() - at[0], dz = hall.getZ() - at[1];
        int want = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : (dz > 0 ? 2 : 0);
        int turns = Math.floorMod(want - orientation, 4);
        List<Rotation> out = new ArrayList<>(Arrays.asList(BY_TURNS));
        out.remove(BY_TURNS[turns]);
        out.add(0, BY_TURNS[turns]);
        return out;
    }

    /** Inside the town; inside the quarter of its kind when there is one, else on nobody else's district or road. */
    static boolean ground(CommonsTowns.View town, Rect r, DistrictKind kind, boolean quarter) {
        for (int x = r.x0(); x < r.x1(); x++) {
            for (int z = r.z0(); z < r.z1(); z++) {
                if (!town.contains(x, z)) return false;
                List<Districts.District> here = town.districts().at(x, z);
                if (quarter) {
                    if (here.isEmpty() || here.stream().anyMatch(d -> d.kind != kind)) return false;
                } else if (!here.isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The level a footprint is built at: the y of the first open block over its ground, the median over its columns
     * (the least earth to move), or empty when the ground rises and falls more than {@link #MAX_LEVEL}, is under water,
     * or is not loaded.
     */
    static Optional<Integer> level(ServerLevel level, Rect r) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        int[] heights = new int[(r.x1() - r.x0()) * (r.z1() - r.z0())];
        int n = 0;
        for (int x = r.x0(); x < r.x1(); x++) {
            for (int z = r.z0(); z < r.z1(); z++) {
                if (!level.isLoaded(new BlockPos(x, 0, z))) return Optional.empty();
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() || !level.getFluidState(new BlockPos(x, y, z)).isEmpty()) {
                    return Optional.empty();
                }
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                if (hi - lo > MAX_LEVEL) return Optional.empty();
                heights[n++] = y;
            }
        }
        if (n == 0) return Optional.empty();
        Arrays.sort(heights, 0, n);
        return Optional.of(heights[n / 2]);
    }
}
