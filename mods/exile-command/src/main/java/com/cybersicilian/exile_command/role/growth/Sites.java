package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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
 * the hall, and turns the building to face back toward it. Millénaire's terrain planner is not ported: a site that
 * would need levelling is passed over, which growth counts as a failed placement.
 */
public final class Sites {
    /** Free ground kept round each building, and round the hall. */
    static final int MARGIN = 2, HALL_CLEAR = 6;
    /** The most a footprint's ground may rise and fall. */
    static final int MAX_STEP = 2;
    /** Search spacing and how many spots one search tries. */
    static final int STRIDE = 3, TRIES = 600;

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
     * 2 south, 3 west, read as such) facing the hall, then the others.
     */
    static List<Rotation> facing(int[] at, BlockPos hall, int orientation) {
        int dx = hall.getX() - at[0], dz = hall.getZ() - at[1];
        int want = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : (dz > 0 ? 2 : 0);
        int turns = Math.floorMod(want - orientation, 4);
        Rotation[] byTurns = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
        List<Rotation> out = new ArrayList<>(Arrays.asList(byTurns));
        out.remove(byTurns[turns]);
        out.add(0, byTurns[turns]);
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
     * The y of the first open block over the footprint's ground (its most common height), or empty when the ground
     * rises and falls more than {@link #MAX_STEP}, is under water, or is not loaded.
     */
    static Optional<Integer> level(ServerLevel level, Rect r) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        java.util.Map<Integer, Integer> counts = new java.util.HashMap<>();
        for (int x = r.x0(); x < r.x1(); x++) {
            for (int z = r.z0(); z < r.z1(); z++) {
                if (!level.isLoaded(new BlockPos(x, 0, z))) return Optional.empty();
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() || !level.getFluidState(new BlockPos(x, y, z)).isEmpty()) {
                    return Optional.empty();
                }
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                if (hi - lo > MAX_STEP) return Optional.empty();
                counts.merge(y, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey);
    }
}
