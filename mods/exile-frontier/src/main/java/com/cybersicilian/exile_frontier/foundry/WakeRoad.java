package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.CartWay;
import com.cybersicilian.exile.rules.world.Grading;
import java.util.Arrays;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Wake Road (Ian, 2026-12-02): the way a cart can take from the Wake Hall's door down into the world, with the
 * order's ruins along it. It runs straight on from the library's apron, south, three wide in the order's worn cobbles
 * with a verge either side, for {@link #LENGTH} blocks. {@link CartWay} sets its level: pinned to the door's, never
 * more than a slab's step a block, cut into the land and built up over it half and half. The ruins ({@link WakeRuins})
 * stand on pads level with it, open to it and never on it, and an arch spans it high enough for a horse and cart.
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
    private final int[] way = new int[LENGTH]; // the walking surface in half blocks, row by row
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
            land[k] = 2 * row[VERGE] + 2; // the median column's walking surface
        }
        System.arraycopy(CartWay.profile(land, 2 * floor + 2, 1), 0, way, 0, LENGTH);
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

    /** The road's walking surface at row z, in half blocks. */
    private int surface(int z) {
        return way[Math.max(0, Math.min(LENGTH - 1, z - START))];
    }

    /** The top of the full block under the road at row z. */
    int base(int z) {
        return Math.floorDiv(surface(z), 2) - 1;
    }

    /** One column of the road: cut to it or built up to it, paved, with a slab where it steps half a block. */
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
        if ((surface(z) & 1) == 1) {
            b.mix(x, y + 1, z, FoundryPalette.ROAD_SLAB);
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
