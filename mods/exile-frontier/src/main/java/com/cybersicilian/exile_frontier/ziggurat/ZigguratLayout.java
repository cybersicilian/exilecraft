package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What stands in each floor's room, drawn from the ziggurat's seed (docs/ziggurat.md): the stair up and its seal, the
 * Egress Stone, a layout (a hall of pillars, a cloister or cross walls), lights (fewer from floor 13, none from 24),
 * the haunting (cobwebs, skulls, sand drifts) and the floor's hazards. Cells are relative to the centre column and
 * the plinth top, packed with {@link BlockPos#asLong}; they override {@link ZigguratShell}. A floor's trials
 * ({@link TrialRooms}) shape it too: a glyph floor keeps its panel's wall clear, and a parkour floor is sinking sand
 * round its islands with nothing else on it but the stones and the lanterns.
 */
final class ZigguratLayout {
    private final Map<Long, BlockState> cells = new HashMap<>();
    private final long seed;

    private ZigguratLayout(long seed) {
        this.seed = seed;
    }

    /** Every floor's room, as one map. */
    static Map<Long, BlockState> of(long seed) {
        ZigguratLayout l = new ZigguratLayout(seed);
        for (int f = 1; f <= ZigguratPlan.FLOORS; f++) {
            l.floor(f, RandomSource.create(seed * 31 + f));
        }
        return l.cells;
    }

    private void put(int dx, int dy, int dz, BlockState s) {
        cells.put(BlockPos.asLong(dx, dy, dz), s);
    }

    private void floor(int f, RandomSource rnd) {
        int y = ZigguratPlan.floorY(f);
        int inner = ZigguratPlan.interiorHalf(f);
        Set<Long> kept = reserved(f);
        List<ZigguratTrials.Trial> trials = ZigguratTrials.of(seed, f);
        stair(f);
        put(0, y + 1, 0, ZigguratRegistry.EGRESS_STONE.get().defaultBlockState());
        if (trials.contains(ZigguratTrials.Trial.GLYPHS)) {
            kept.addAll(TrialRooms.panelFront(f));
            TrialRooms.panel(seed, f, this::put);
        }
        if (trials.contains(ZigguratTrials.Trial.PARKOUR)) {
            lights(f, rnd, kept, false);
            TrialRooms.course(seed, f, kept, this::put);
            return;
        }
        layout(f, rnd, kept);
        lights(f, rnd, kept, true);
        haunting(f, rnd, kept);
        List<ZigguratPlan.Hazard> kinds = ZigguratPlan.hazardsAt(f);
        for (int i = 0; i < ZigguratPlan.hazards(f); i++) {
            int cx = rnd.nextInt(2 * (inner - 3) + 1) - (inner - 3);
            int cz = rnd.nextInt(2 * (inner - 3) + 1) - (inner - 3);
            hazard(kinds.get(rnd.nextInt(kinds.size())), f, cx, cz, rnd, kept);
        }
    }

    /** Columns kept clear on a floor: the centre, both stairs and their landings, and floor 1's way in. */
    private static Set<Long> reserved(int f) {
        Set<Long> out = new HashSet<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 3; dz++) {
                out.add(col(dx, dz));
            }
        }
        for (int stairFloor : new int[] {f, f - 1}) {
            if (stairFloor < 1 || stairFloor >= ZigguratPlan.FLOORS) {
                continue;
            }
            int sz = ZigguratPlan.cornerZ(ZigguratPlan.stairCorner(stairFloor));
            for (ZigguratPlan.Step s : ZigguratPlan.stair(stairFloor)) {
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oz = -1; oz <= 2; oz++) {
                        out.add(col(s.dx() + ox, s.dz() + oz * sz));
                    }
                }
            }
        }
        if (f == 1) {
            int inner = ZigguratPlan.interiorHalf(1);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = inner - 4; dz <= inner; dz++) {
                    out.add(col(dx, dz));
                }
            }
        }
        return out;
    }

    private static long col(int dx, int dz) {
        return BlockPos.asLong(dx, 0, dz);
    }

    /** The stair up: six sandstone steps, headroom cut from the slab above and sealed until the floor is cleared. */
    private void stair(int f) {
        if (f >= ZigguratPlan.FLOORS) {
            return;
        }
        int y = ZigguratPlan.floorY(f);
        Direction up = ZigguratPlan.cornerZ(ZigguratPlan.stairCorner(f)) > 0 ? Direction.SOUTH : Direction.NORTH;
        BlockState step = Blocks.SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, up);
        for (ZigguratPlan.Step s : ZigguratPlan.stair(f)) {
            put(s.dx(), y + s.rise(), s.dz(), step);
            for (int h = 1; h <= 2; h++) {
                if (s.rise() + h < ZigguratPlan.FLOOR_HEIGHT) {
                    put(s.dx(), y + s.rise() + h, s.dz(), ZigguratShell.AIR);
                }
            }
        }
        BlockState seal = ZigguratRegistry.ZIGGURAT_SEAL.get().defaultBlockState();
        for (ZigguratPlan.Step s : ZigguratPlan.stairOpening(f)) {
            put(s.dx(), y + s.rise(), s.dz(), seal);
        }
    }

    private void layout(int f, RandomSource rnd, Set<Long> kept) {
        int inner = ZigguratPlan.interiorHalf(f);
        int y = ZigguratPlan.floorY(f);
        int kind = inner < 8 ? 0 : rnd.nextInt(3);
        for (int dx = -inner; dx <= inner; dx++) {
            for (int dz = -inner; dz <= inner; dz++) {
                if (kept.contains(col(dx, dz))) {
                    continue;
                }
                int ax = Math.abs(dx), az = Math.abs(dz);
                boolean pillar = ax % 6 == 3 && az % 6 == 3 && ax <= inner - 2 && az <= inner - 2;
                boolean wall = switch (kind) {
                    case 1 -> { // cloister: a ring at half the room, a doorway in each side
                        int ring = inner / 2;
                        yield Math.max(ax, az) == ring && ax > 1 && az > 1;
                    }
                    case 2 -> { // cross walls, each arm with a doorway halfway
                        int door = inner / 2;
                        boolean arm = (dx == 0 && az >= 3 && az <= inner - 3) || (dz == 0 && ax >= 3 && ax <= inner - 3);
                        yield arm && Math.abs(Math.max(ax, az) - door) > 1;
                    }
                    default -> false;
                };
                if (pillar || wall) {
                    for (int ly = 1; ly < ZigguratPlan.FLOOR_HEIGHT; ly++) {
                        put(dx, y + ly, dz, pillar && (ly == 1 || ly == 5) ? ZigguratShell.CHISELED
                                : pillar ? ZigguratShell.CUT : ZigguratShell.SANDSTONE);
                    }
                }
            }
        }
    }

    /**
     * Soul lanterns hung round the room every six blocks, while the floor is low enough to be lit; and, when the
     * floor has solid walls' feet to stand them on, crystals on the dark floors.
     */
    private void lights(int f, RandomSource rnd, Set<Long> kept, boolean crystalsAtWalls) {
        int inner = ZigguratPlan.interiorHalf(f);
        int y = ZigguratPlan.floorY(f);
        double share = ZigguratPlan.lightShare(f);
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int a = -inner; a <= inner; a += 6) {
            int[][] spots = {{a, -inner}, {a, inner}, {-inner, a}, {inner, a}};
            for (int[] s : spots) {
                if (!kept.contains(col(s[0], s[1])) && rnd.nextDouble() < share) {
                    put(s[0], y + 5, s[1], lantern);
                }
            }
        }
        // Dark floors keep a few crystals at the walls' feet, so the room is never wholly black.
        int crystals = share < 1 && crystalsAtWalls ? 4 : 0;
        for (int i = 0; i < crystals; i++) {
            int along = rnd.nextInt(2 * inner + 1) - inner;
            int side = rnd.nextInt(4);
            int dx = side < 2 ? along : (side == 2 ? -inner : inner);
            int dz = side < 2 ? (side == 0 ? -inner : inner) : along;
            if (!kept.contains(col(dx, dz))) {
                put(dx, y + 1, dz, ZigguratRegistry.GLIMMER_CRYSTAL.get().defaultBlockState());
            }
        }
    }

    /** Cobwebs in the upper corners, skulls on the floor and drifts of sand against the walls. */
    private void haunting(int f, RandomSource rnd, Set<Long> kept) {
        int inner = ZigguratPlan.interiorHalf(f);
        int y = ZigguratPlan.floorY(f);
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                for (int i = 0; i < 3; i++) {
                    int dx = sx * (inner - rnd.nextInt(2)), dz = sz * (inner - rnd.nextInt(2));
                    if (!kept.contains(col(dx, dz))) {
                        put(dx, y + 4 + rnd.nextInt(2), dz, Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
        }
        for (int i = 0; i < 3 + rnd.nextInt(4); i++) {
            int dx = rnd.nextInt(2 * inner - 1) - (inner - 1), dz = rnd.nextInt(2 * inner - 1) - (inner - 1);
            if (!kept.contains(col(dx, dz)) && !cells.containsKey(BlockPos.asLong(dx, y + 1, dz))) {
                put(dx, y + 1, dz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
            }
        }
        BlockState sand = ZigguratRegistry.SCINTILLANT_SAND.get().defaultBlockState();
        for (int i = 0; i < 2 + inner / 6; i++) {
            int along = rnd.nextInt(2 * inner + 1) - inner;
            boolean xWall = rnd.nextBoolean();
            int wall = rnd.nextBoolean() ? inner : -inner;
            for (int k = 0; k < 3; k++) {
                int dx = xWall ? wall : along + k, dz = xWall ? along + k : wall;
                if (Math.abs(dx) <= inner && Math.abs(dz) <= inner && !kept.contains(col(dx, dz))
                        && !cells.containsKey(BlockPos.asLong(dx, y + 1, dz))) {
                    put(dx, y + 1, dz, sand);
                }
            }
        }
    }

    private void hazard(ZigguratPlan.Hazard kind, int f, int cx, int cz, RandomSource rnd, Set<Long> kept) {
        int y = ZigguratPlan.floorY(f);
        if (kind == ZigguratPlan.Hazard.LAVA_BASIN && !clear(f, cx, cz, kept)) {
            return; // a basin goes in whole or not at all, so its rim always holds the lava
        }
        for (int dx = cx - 2; dx <= cx + 2; dx++) {
            for (int dz = cz - 2; dz <= cz + 2; dz++) {
                if (kept.contains(col(dx, dz)) || !ZigguratPlan.inRoom(f, dx, dz)
                        || cells.containsKey(BlockPos.asLong(dx, y + 1, dz))) {
                    continue;
                }
                int r = Math.max(Math.abs(dx - cx), Math.abs(dz - cz));
                switch (kind) {
                    case SOUL_SAND -> put(dx, y, dz, Blocks.SOUL_SAND.defaultBlockState());
                    case WEBS -> {
                        if (rnd.nextFloat() < 0.55F) {
                            put(dx, y + 1 + rnd.nextInt(2), dz, Blocks.COBWEB.defaultBlockState());
                        }
                    }
                    case MAGMA -> {
                        if (r <= 1 || rnd.nextFloat() < 0.5F) {
                            put(dx, y, dz, Blocks.MAGMA_BLOCK.defaultBlockState());
                        }
                    }
                    case SOUL_FIRE -> {
                        if (r <= 1) {
                            put(dx, y, dz, Blocks.SOUL_SOIL.defaultBlockState());
                            if (rnd.nextFloat() < 0.6F) {
                                put(dx, y + 1, dz, Blocks.SOUL_FIRE.defaultBlockState());
                            }
                        }
                    }
                    case LAVA_BASIN -> put(dx, y + 1, dz, r <= 1 ? Blocks.LAVA.defaultBlockState() : ZigguratShell.CUT);
                }
            }
        }
    }

    /** True when the 5x5 round (cx, cz) is all room, unreserved and empty at foot height. */
    private boolean clear(int f, int cx, int cz, Set<Long> kept) {
        int y = ZigguratPlan.floorY(f);
        for (int dx = cx - 2; dx <= cx + 2; dx++) {
            for (int dz = cz - 2; dz <= cz + 2; dz++) {
                if (kept.contains(col(dx, dz)) || !ZigguratPlan.inRoom(f, dx, dz)
                        || cells.containsKey(BlockPos.asLong(dx, y + 1, dz))) {
                    return false;
                }
            }
        }
        return true;
    }
}
