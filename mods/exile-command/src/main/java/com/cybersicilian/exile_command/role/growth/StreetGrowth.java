package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A full town opens its next street as it grows (#2816): when a building finds no lot beside any of the town's drawn
 * roads ({@link Sites#roadside}), a {@link Districts#NARROW} street branches square off a road edge, nearest the
 * quarter's middle first, runs {@link #LENGTH} out bending with the ground ({@link StreetLine}), and the building takes
 * the first lot beside it, front to it. The street is drawn as one of the town's roads only together with that first
 * house, so a town never opens a street nobody lines; its road gang paves it and later houses line it as they do any
 * road. A branch keeps inside the town, off every road, building and doorstep and any district but the quarter it
 * serves, on dry loaded ground. A town
 * with no drawn road opens none: its first street comes from its founding ({@link SettlementFounding}) or a player.
 */
final class StreetGrowth {
    /** How far a new street runs, the same reach as a hub's cross street arm. */
    static final int LENGTH = TownPlan.CROSS;
    /** Road edges tried as a branch's foot per growth choice, nearest the middle first. */
    static final int TRIES = 48;

    private StreetGrowth() {
    }

    /**
     * A lot beside a new street for a stage of {@code first}, front {@code orientation}; the street is drawn into the
     * town's districts when one is found. Empty when the town has no road or no branch fits.
     */
    static Optional<Sites.Placement> open(ServerLevel level, CommonsTowns.View town, Blueprint.Stage first, int orientation,
                                          List<Sites.Rect> taken, DistrictKind kind, boolean quarter, int[] centre) {
        List<Cells> roads = town.districts().all().stream().filter(d -> d.kind.crosses()).map(d -> d.cells).toList();
        if (roads.isEmpty()) return Optional.empty();
        TownPlan.Ground ground = live(level, town.hall().getY());
        List<int[]> edges = Sites.edges(roads, centre);
        long seed = level.getSeed() ^ town.id().getLeastSignificantBits();
        for (int i = 0; i < Math.min(TRIES, edges.size()); i++) {
            int[] e = edges.get(i);
            int side = e[2];
            int[] foot = {e[0] + Sites.DX[side] * (1 + Districts.NARROW / 2), e[1] + Sites.DZ[side] * (1 + Districts.NARROW / 2)};
            List<int[]> line = StreetLine.plan(foot, side, LENGTH, ground, seed ^ ((long) foot[0] << 32 | foot[1] & 0xFFFFFFFFL)).line(LENGTH);
            Cells street = TownPlan.cells(line);
            if (!clear(level, town, street, taken, ground, kind, quarter)) continue;
            List<Cells> all = new ArrayList<>(roads);
            all.add(street);
            Optional<Sites.Placement> lot = lot(level, town, first, orientation, taken, kind, quarter, centre, street, side, all);
            if (lot.isEmpty()) continue;
            BlockPos hall = town.hall();
            if (town.districts().road(line, Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ()).isEmpty()) continue;
            CommonsDistricts.changed(level);
            return lot;
        }
        return Optional.empty();
    }

    /** The first lot beside the new street's sides (not its ends), clear of {@code taken} and every road, level enough. */
    static Optional<Sites.Placement> lot(ServerLevel level, CommonsTowns.View town, Blueprint.Stage first, int orientation,
                                         List<Sites.Rect> taken, DistrictKind kind, boolean quarter, int[] centre, Cells street,
                                         int side, List<Cells> all) {
        for (int[] f : Sites.edges(all, centre)) {
            if (!street.contains(f[0], f[1]) || f[2] == side || f[2] == (side + 2) % 4) continue;
            Sites.Beside b = Sites.beside(f, orientation, first.size());
            if (taken.stream().anyMatch(t -> t.overlaps(b.rect(), Sites.MARGIN)) || Sites.onRoad(b.rect(), all)) continue;
            if (!Sites.ground(town, b.rect(), kind, quarter)) continue;
            Optional<Integer> base = Sites.level(level, b.rect());
            if (base.isPresent()) {
                return Optional.of(new Sites.Placement(new BlockPos(b.rect().x0(), base.get() + first.ground(), b.rect().z0()), b.rotation()));
            }
        }
        return Optional.empty();
    }

    /**
     * Every cell of the street inside the town, loaded and dry, on no road and on no district but the building's own
     * quarter (a street may run through the quarter it serves), and off every building and its doorstep.
     */
    static boolean clear(ServerLevel level, CommonsTowns.View town, Cells street, List<Sites.Rect> taken, TownPlan.Ground ground,
                         DistrictKind kind, boolean quarter) {
        boolean[] ok = {true};
        street.forEach((x, z) -> {
            if (!ok[0]) return;
            if (!town.contains(x, z) || !level.isLoaded(new BlockPos(x, 0, z)) || ground.wet(x, z)
                    || town.districts().at(x, z).stream().anyMatch(d -> !quarter || d.kind != kind)) ok[0] = false;
        });
        if (!ok[0]) return false;
        return taken.stream().noneMatch(t -> Sites.onRoad(new Sites.Rect(t.x0() - Sites.GAP, t.z0() - Sites.GAP,
                t.x1() + Sites.GAP, t.z1() + Sites.GAP), List.of(street)));
    }

    /** The loaded world's ground as a street's line reads it; a column not loaded reads as wet at {@code y}, so it is skirted. */
    static TownPlan.Ground live(ServerLevel level, int y) {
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
}
