package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.CartWay;
import com.cybersicilian.exile.rules.world.Grading;
import com.cybersicilian.exile_ramps.RampBlock;
import com.cybersicilian.exile_ramps.RampBlockEntity;
import com.cybersicilian.exile_ramps.RampRegistry;
import com.cybersicilian.exile_ramps.RampUnit;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Wake Road (Ian, 2026-12-02): the way a cart can take from the Wake Hall's door down into the world, with the
 * order's ruins along it. It runs straight on from the library's apron, south, three wide in the order's worn cobbles
 * with a verge either side, for {@link #LENGTH} blocks. {@link CartWay#ramped} sets its level: pinned to the door's,
 * level between gradients, and every gradient a cart ramp four blocks long to a block's rise across the paving (Ian,
 * 2026-12-03: "actually use the cart ramps (4 long x 1 down for gradients rather than stairs)"), cut into the land and
 * built up over it so the two balance. The ruins ({@link WakeRuins}) stand on pads level with it at their middles, where
 * no ramp lies, open to it and never on it, and an arch spans it high enough for a horse and cart, on a level row.
 * Then {@link Earthworks} banks and cuts the land beside the road and round the pads on a slope. All of it stays in
 * the chunks the Foundry's build has loaded.
 */
final class WakeRoad {
    static final int START = WakeGround.SOUTH + 1; // the first row past the library's apron
    static final int LENGTH = 50;
    static final int END = START + LENGTH - 1;
    static final int PAVED = 1; // half-width of the paving
    static final int VERGE = 2; // half-width with its verges
    static final int ARCH = START + 12; // the row the arch spans, past the Wake Grove's trees
    private static final int REACH = 6; // how far the earthworks beside it run

    private final FoundryBuilder b;
    private final ServerLevel level;
    private final int floor;
    private CartWay.Cell[] way = new CartWay.Cell[0]; // row by row: its floor, and the ramp piece on it
    private List<WakeRuins.Site> sites = List.of();

    private WakeRoad(FoundryBuilder b, int floor) {
        this.b = b;
        this.level = b.level();
        this.floor = floor;
    }

    /** Lays the road from the door of the hall whose floor is at {@code floor}, with its ruins. */
    static void lay(ServerLevel level, int floor) {
        new WakeRoad(new FoundryBuilder(level), floor).build();
    }

    private void build() {
        int[] land = new int[LENGTH];
        int[] row = new int[2 * VERGE + 1];
        for (int k = 0; k < LENGTH; k++) {
            for (int x = -VERGE; x <= VERGE; x++) {
                row[x + VERGE] = Earthworks.bed(level, x, START + k);
            }
            Arrays.sort(row);
            land[k] = row[VERGE]; // the median column's floor
        }
        boolean[] flat = new boolean[LENGTH]; // rows no ramp may cover: the arch's, and each ruin's middle and either side
        flat[ARCH - START] = true;
        for (int mid : WakeRuins.MIDDLES) {
            for (int k = mid - 1; k <= mid + 1; k++) {
                flat[k] = true;
            }
        }
        way = CartWay.ramped(land, floor, RampBlock.LENGTH, flat);
        sites = WakeRuins.sites(b, this::base);
        for (int z = START; z <= END; z++) {
            for (int x = -VERGE; x <= VERGE; x++) {
                road(x, z);
            }
        }
        for (WakeRuins.Site s : sites) {
            for (int u = 0; u < s.kind().out; u++) {
                for (int v = -s.half(); v <= s.half(); v++) {
                    ground(s.x(u), s.zc() + v, s.floor());
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            ground(side * (VERGE + 1), ARCH, base(ARCH));
        }
        int out = WakeRuins.OUT + REACH;
        Earthworks.grade(b, -out, START - REACH, out, END + REACH, this::footing, REACH);
        for (WakeRuins.Site s : sites) {
            WakeRuins.build(b, s);
        }
        WakeRuins.arch(b, ARCH, base(ARCH));
    }

    private CartWay.Cell cell(int z) {
        return way[Math.max(0, Math.min(LENGTH - 1, z - START))];
    }

    /** The top of the full block under the road at row z (under a ramp, the lower floor it sits on). */
    int base(int z) {
        return cell(z).floor();
    }

    /** One column of the road: cut to it or built up to it, paved, with its piece of a ramp where it climbs. */
    private void road(int x, int z) {
        int y = base(z);
        BlockState skin = Earthworks.skin(level, x, z);
        Earthworks.clear(b, x, z, y + 1);
        Earthworks.found(b, x, z, y);
        if (Math.abs(x) > PAVED) {
            b.set(x, y, z, skin);
            return;
        }
        b.mix(x, y, z, FoundryPalette.ROAD);
        CartWay.Cell c = cell(z);
        if (c.ramp()) {
            ramp(new BlockPos(x, y + 1, z), c);
        }
    }

    /**
     * One cell of a ramp across the paving, as placing a ramp by hand lays it: one straight unit to a column, its
     * material the same in all four cells (the order's cobble stairs), so breaking it takes the four and drops one.
     */
    private void ramp(BlockPos at, CartWay.Cell c) {
        Direction uphill = c.climb() > 0 ? Direction.SOUTH : Direction.NORTH; // the road runs south from the door
        RampUnit unit = RampUnit.straight(at.relative(uphill, RampBlock.LENGTH - c.piece()), uphill);
        BlockPos top = unit.origin();
        BlockState stairs = b.pick(FoundryPalette.ROAD_RAMP, top.getX(), top.getY(), top.getZ());
        b.set(at.getX(), at.getY(), at.getZ(), unit.stateAt(RampRegistry.RAMP.get().defaultBlockState(), at));
        if (level.getBlockEntity(at) instanceof RampBlockEntity be) {
            be.place(stairs.getBlock(), unit);
        }
    }

    /** A column a ruin stands on: cleared over and founded under its floor, topped with the land's own block. */
    private void ground(int x, int z, int y) {
        BlockState skin = Earthworks.skin(level, x, z);
        Earthworks.clear(b, x, z, y + 1);
        Earthworks.found(b, x, z, y);
        b.set(x, y, z, skin);
    }

    /** What the earthworks leave alone: the hall's plots, the road, the ruins' pads and the arch's piers. */
    private int footing(int x, int z) {
        if (WakeGround.founded(x, z)) {
            return floor;
        }
        if (z >= START && z <= END && Math.abs(x) <= VERGE) {
            return base(z);
        }
        if (z == ARCH && Math.abs(x) == VERGE + 1) {
            return base(ARCH);
        }
        for (WakeRuins.Site s : sites) {
            if (s.covers(x, z)) {
                return s.floor();
            }
        }
        return Grading.NONE;
    }
}
