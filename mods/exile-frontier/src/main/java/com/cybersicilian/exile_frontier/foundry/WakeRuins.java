package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The order's ruins along the Wake Road (Ian, 2026-12-02), in the Wake Hall's own vanilla stone, so they can be
 * worked. Each stands on a pad beside the road, level with it, with its open side to it and nothing on it: a cart
 * passes them all and can pull into the shed. Every world has the arch over the road and the open geode; the other
 * three sites take three of the four ruins, in an order the world's seed picks:
 *
 * <ul>
 *   <li>a <b>waystation</b>: four walls broken to different heights, a doorway to the road, a cold hearth;</li>
 *   <li>a <b>cart shed</b>: open to the road, timber posts and a beam, its roof half fallen in, hay and a barrel;</li>
 *   <li>a <b>shrine</b>: a stepped plinth, a broken column, two candles long out;</li>
 *   <li>a <b>colonnade</b>: four columns along the road, two still bearing their lintel, one fallen;</li>
 *   <li>the <b>geode</b>: a boulder of smooth basalt sunk half into the ground (Ian, 2026-12-03) and split open to
 *       the road, calcite inside it and a lining of depleted Resonance crystal, the Resonance in it long gone,
 *       clusters still standing in the hollow, whose floor dips below the road's.</li>
 * </ul>
 */
final class WakeRuins {
    enum Kind {
        WAYSTATION(6), CART_SHED(5), SHRINE(4), COLONNADE(4), GEODE(11);

        /** How far the pad runs out from the road's verge. */
        final int out;

        Kind(int out) {
            this.out = out;
        }
    }

    /**
     * The rows the four ruins' middles are meant for, counted from the road's first row. The road is laid first, to
     * the land, and each ruin then takes the row nearest its own where the road runs level ({@link WakeRoad}).
     */
    static final int[] MIDDLES = {18, 27, 37, 45};
    /** Which side of the road each site stands on (+1 east), alternating. */
    static final int[] SIDES = {-1, 1, -1, 1};
    /** How many rows each site's pad runs either way from its middle; the second is the geode's. */
    static final int[] HALVES = {3, 5, 3, 3};
    /** The farthest any pad reaches from the road's middle. */
    static final int OUT = WakeRoad.VERGE + Kind.GEODE.out;
    private static final double GEODE_R = 5.5;

    /** A ruin's pad: on the given side of the road (+1 east), centred on row zc, half rows either way, at floor. */
    record Site(Kind kind, int side, int zc, int half, int floor) {
        /** The world x of the pad's column u out from the verge (0 is next to it). */
        int x(int u) {
            return side * (WakeRoad.VERGE + 1 + u);
        }

        boolean covers(int x, int z) {
            int u = side * x - WakeRoad.VERGE - 1;
            return u >= 0 && u < kind.out && Math.abs(z - zc) <= half;
        }

        /** The way the ruin faces: toward the road. */
        Direction toRoad() {
            return side > 0 ? Direction.WEST : Direction.EAST;
        }
    }

    private WakeRuins() {
    }

    /**
     * The sites along the road, alternating sides, their middles at the given rows (counted from the road's first),
     * given the road's full-block level at each row.
     */
    static List<Site> sites(FoundryBuilder b, int[] middles, IntUnaryOperator base) {
        Kind[] pool = {Kind.WAYSTATION, Kind.CART_SHED, Kind.SHRINE, Kind.COLONNADE};
        for (int i = pool.length - 1; i > 0; i--) {
            int j = b.roll(i, 0, 1843, i + 1);
            Kind t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        Kind[] kinds = {pool[0], Kind.GEODE, pool[1], pool[2]};
        Site[] sites = new Site[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            int zc = WakeRoad.START + middles[i];
            sites[i] = new Site(kinds[i], SIDES[i], zc, HALVES[i], base.applyAsInt(zc));
        }
        return List.of(sites);
    }

    static void build(FoundryBuilder b, Site s) {
        switch (s.kind()) {
            case WAYSTATION -> waystation(b, s);
            case CART_SHED -> cartShed(b, s);
            case SHRINE -> shrine(b, s);
            case COLONNADE -> colonnade(b, s);
            case GEODE -> geode(b, s);
        }
    }

    // ---- helpers: (u, dy, v) is out from the verge, up from the pad, along the road from the site's middle row

    private static void put(FoundryBuilder b, Site s, int u, int dy, int v, BlockState state) {
        b.set(s.x(u), s.floor() + dy, s.zc() + v, state);
    }

    private static void put(FoundryBuilder b, Site s, int u, int dy, int v, Block block) {
        put(b, s, u, dy, v, block.defaultBlockState());
    }

    private static void stone(FoundryBuilder b, Site s, int u, int dy, int v) {
        b.mix(s.x(u), s.floor() + dy, s.zc() + v, FoundryPalette.BARROW_WALL);
    }

    private static void worn(FoundryBuilder b, Site s, int u, int v) {
        b.mix(s.x(u), s.floor(), s.zc() + v, FoundryPalette.APRON);
    }

    /** A hashed 0 to n - 1 for a spot of this site: the same world breaks its ruins the same way. */
    private static int roll(FoundryBuilder b, Site s, int u, int v, int n) {
        return b.roll(s.x(u), s.floor(), s.zc() + v, n);
    }

    private static BlockState slab(Block slab, SlabType type) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    // ---- the ruins

    private static void waystation(FoundryBuilder b, Site s) {
        int back = s.kind().out - 1;
        int h = s.half();
        for (int u = 0; u <= back; u++) {
            for (int v = -h; v <= h; v++) {
                boolean wall = u == 0 || u == back || Math.abs(v) == h;
                if (!wall) {
                    worn(b, s, u, v);
                } else if (u != 0 || Math.abs(v) > 1) { // a doorway three wide to the road
                    boolean corner = (u == 0 || u == back) && Math.abs(v) == h;
                    int top = Math.max(1, (u == back ? 4 : u == 0 ? 2 : 3) - roll(b, s, u, v, 3));
                    for (int dy = 1; dy <= top; dy++) {
                        if (corner) {
                            put(b, s, u, dy, v, Blocks.DEEPSLATE_BRICKS);
                        } else {
                            stone(b, s, u, dy, v);
                        }
                    }
                }
            }
        }
        put(b, s, back - 1, 1, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false)
                .setValue(CampfireBlock.FACING, s.toRoad()));
        put(b, s, back - 1, 1, 1, Blocks.BARREL);
        put(b, s, 2, 1, -2, slab(Blocks.MOSSY_COBBLESTONE_SLAB, SlabType.BOTTOM)); // fallen from the walls
        put(b, s, 3, 1, 1, slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
    }

    private static void cartShed(FoundryBuilder b, Site s) {
        int back = s.kind().out - 1;
        int h = s.half();
        Direction.Axis along = Direction.Axis.Z;
        for (int u = 0; u <= back; u++) {
            for (int v = -h; v <= h; v++) {
                if (u < back && Math.abs(v) < h) {
                    worn(b, s, u, v); // flush with the road, for a cart to pull in
                }
                int wall = u == back ? 3 - roll(b, s, u, v, 2) : u > 0 && Math.abs(v) == h ? 2 - roll(b, s, u, v, 3) : 0;
                for (int dy = 1; dy <= wall; dy++) {
                    stone(b, s, u, dy, v);
                }
                if (u > 0 && v <= 0) {
                    put(b, s, u, 4, v, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM)); // the roof still up
                }
            }
        }
        for (int v : new int[] {-h, h}) {
            for (int dy = 1; dy <= 3; dy++) {
                put(b, s, 0, dy, v, Blocks.STRIPPED_DARK_OAK_LOG);
            }
        }
        for (int v = -h; v <= 1; v++) { // the beam, its far end down
            put(b, s, 0, 4, v, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along));
        }
        put(b, s, 2, 1, 1, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM)); // the roof that fell in
        put(b, s, 1, 1, 2, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        put(b, s, back - 1, 1, -2, Blocks.HAY_BLOCK);
        put(b, s, back - 1, 2, -2, Blocks.HAY_BLOCK);
        put(b, s, back - 1, 1, -1, Blocks.HAY_BLOCK);
        put(b, s, back - 1, 1, 2, Blocks.BARREL);
    }

    private static void shrine(FoundryBuilder b, Site s) {
        for (int v = -1; v <= 1; v++) {
            put(b, s, 0, 1, v, slab(Blocks.POLISHED_ANDESITE_SLAB, SlabType.BOTTOM)); // a step up from the road
            for (int u = 1; u <= 3; u++) {
                put(b, s, u, 1, v, Blocks.POLISHED_ANDESITE);
            }
        }
        put(b, s, 2, 2, 0, Blocks.CHISELED_STONE_BRICKS);
        put(b, s, 2, 3, 0, Blocks.STONE_BRICK_WALL);
        if (roll(b, s, 2, 0, 2) == 0) {
            put(b, s, 2, 4, 0, Blocks.STONE_BRICK_WALL);
        } else {
            put(b, s, 3, 1, 2, Blocks.CHISELED_STONE_BRICKS); // its top, fallen
        }
        put(b, s, 1, 2, -1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2));
        put(b, s, 1, 2, 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1));
        for (int u = 0; u < s.kind().out; u++) {
            for (int v = -s.half(); v <= s.half(); v++) {
                if (Math.abs(v) >= 2 && roll(b, s, u, v, 3) == 0) {
                    put(b, s, u, 1, v, Blocks.MOSS_CARPET);
                }
            }
        }
    }

    private static void colonnade(FoundryBuilder b, Site s) {
        int[] at = {-3, -1, 1, 3};
        for (int i = 0; i < at.length; i++) {
            int v = at[i];
            put(b, s, 1, 1, v, Blocks.CHISELED_STONE_BRICKS);
            int shaft = i < 2 ? 4 : 1 + roll(b, s, 1, v, 3); // the first two still bear their lintel
            for (int dy = 2; dy <= shaft + 1; dy++) {
                stone(b, s, 1, dy, v);
            }
            if (i < 2) {
                put(b, s, 1, 6, v, Blocks.CHISELED_STONE_BRICKS);
            }
        }
        for (int v = -3; v <= -1; v++) {
            put(b, s, 1, 7, v, slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
        }
        put(b, s, 3, 1, -2, Blocks.CHISELED_STONE_BRICKS); // a fallen column, along the road
        for (int v = -1; v <= 1; v++) {
            stone(b, s, 3, 1, v);
        }
    }

    /** The arch over the road at row z, its road level y: piers on the verges' far sides, a lintel high over a cart. */
    static void arch(FoundryBuilder b, int z, int y) {
        int pier = WakeRoad.VERGE + 1;
        for (int side : new int[] {-1, 1}) {
            int x = side * pier;
            b.set(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
            for (int dy = 2; dy <= 5; dy++) {
                b.mix(x, y + dy, z, FoundryPalette.BARROW_WALL);
            }
            b.set(x - side, y + 5, z, FoundryBuilder.stair(Blocks.STONE_BRICK_STAIRS,
                    side > 0 ? Direction.EAST : Direction.WEST, true)); // a springer, over the verge only
        }
        boolean broken = b.roll(0, y, z, 2) == 0;
        for (int x = -pier; x <= pier; x++) {
            if (broken && x >= pier - 1) {
                continue; // its east end has fallen
            }
            if (x == 0) {
                b.set(x, y + 6, z, Blocks.CHISELED_STONE_BRICKS);
            } else {
                b.mix(x, y + 6, z, FoundryPalette.BARROW_WALL);
            }
        }
    }

    /** The open geode: a basalt boulder sunk to its middle and split along the road, lined with depleted Resonance. */
    private static void geode(FoundryBuilder b, Site s) {
        int mid = s.kind().out / 2;
        int lift = 0; // the hollow's middle, at the pad: the lower half is in the ground
        BlockState crystal = FrontierRegistries.DEPLETED_RESONANCE_CRYSTAL.get().defaultBlockState();
        for (int u = mid; u < s.kind().out; u++) { // the half toward the road is gone: it opens to it
            for (int v = -s.half(); v <= s.half(); v++) {
                for (int dy = lift - 6; dy <= lift + 6; dy++) {
                    double d = Math.sqrt((u - mid) * (u - mid) + (dy - lift) * (dy - lift) + v * v);
                    if (d > GEODE_R) {
                        continue;
                    }
                    put(b, s, u, dy, v, d > GEODE_R - 1 ? Blocks.SMOOTH_BASALT.defaultBlockState()
                            : d > GEODE_R - 2 ? Blocks.CALCITE.defaultBlockState()
                            : d > GEODE_R - 3 ? crystal : Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int u = mid; u < s.kind().out; u++) { // clusters on the lining, standing into the hollow
            for (int v = -s.half(); v <= s.half(); v++) {
                for (int dy = lift - 3; dy <= lift + 3; dy++) {
                    double d = Math.sqrt((u - mid) * (u - mid) + (dy - lift) * (dy - lift) + v * v);
                    if (d > GEODE_R - 3 || roll(b, s, u, v * 31 + dy, 3) != 0) {
                        continue;
                    }
                    for (Direction to : Direction.values()) {
                        int du = to.getStepX() * s.side();
                        if (u + du < mid) {
                            continue;
                        }
                        double e = Math.sqrt((u + du - mid) * (u + du - mid) + (dy + to.getStepY() - lift)
                                * (dy + to.getStepY() - lift) + (v + to.getStepZ()) * (v + to.getStepZ()));
                        if (e > GEODE_R - 3 && e <= GEODE_R - 2) { // the lining is that way: grow away from it
                            put(b, s, u, dy, v, FrontierRegistries.DEPLETED_RESONANCE_CLUSTER.get().defaultBlockState()
                                    .setValue(AmethystClusterBlock.FACING, to.getOpposite()));
                            break;
                        }
                    }
                }
            }
        }
    }
}
