package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The Foundry's stair: a step per block down, walking the ring round a solid 3x3 column, from the Wake Hall's
 * floor to the labyrinth. Between the halls it runs in a walled well that reads as a catacomb: damp, mossy brick
 * near the top, burial niches at eye level with bones and skulls in them, now and then a barred slot onto a
 * sealed cell, and light only in pools (a lantern in a niche, a candle by a skull, a lamp hung on a chain from
 * the turn above), so the way down is dark between them.
 */
final class FoundryStair {
    private static final int S = FoundryBuilder.SHAFT;
    private static final int DAMP = 10; // this many blocks under the Wake Hall, the wall is wet and mossy

    private FoundryStair() {
    }

    static void spiral(FoundryBuilder b, int topY, int bottomY) {
        int[][] ring = ring();
        for (int y = topY + 1; y >= bottomY; y--) {
            for (int x = -S; x <= S; x++) {
                for (int z = -S; z <= S; z++) {
                    boolean core = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    if (y == topY + 1 && !core) {
                        continue; // keep the Wake Hall floor's opening as the shaft's mouth
                    }
                    if (!core) {
                        b.set(x, y, z, Blocks.AIR);
                    } else if (x == 0 && z == 0) {
                        b.set(x, y, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
                    } else if (x != 0 && z != 0) {
                        b.set(x, y, z, FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                    } else {
                        b.set(x, y, z, FrontierRegistries.FOUNDRY_BRICKS.get());
                    }
                }
            }
            if (walled(b, y) && y <= topY) {
                int depth = topY - y;
                for (int x = -S - 1; x <= S + 1; x++) {
                    for (int z = -S - 1; z <= S + 1; z++) {
                        if (Math.abs(x) == S + 1 || Math.abs(z) == S + 1) {
                            if (depth % 12 == 0) {
                                b.set(x, y, z, FoundryPalette.copperTrim(depth / 120.0));
                            } else {
                                b.mix(x, y, z, depth < DAMP ? FoundryPalette.DAMP_WALL : FoundryPalette.CRYPT_WALL);
                            }
                        }
                    }
                }
            }
        }
        // Clear the opening in the Wake Hall floor, and rail it, open by the first step.
        for (int x = -S; x <= S; x++) {
            for (int z = -S; z <= S; z++) {
                if (Math.abs(x) > 1 || Math.abs(z) > 1) {
                    b.set(x, topY + 1, z, Blocks.AIR);
                }
            }
        }
        for (int x = -S - 1; x <= S + 1; x++) {
            for (int z = -S - 1; z <= S + 1; z++) {
                boolean edge = Math.abs(x) == S + 1 || Math.abs(z) == S + 1;
                if (edge && Math.max(Math.abs(x - ring[0][0]), Math.abs(z - ring[0][1])) > 1) {
                    b.set(x, topY + 2, z, Blocks.DEEPSLATE_BRICK_WALL);
                }
            }
        }
        Block steps = FoundryPalette.shape("polished_foundry_stone_stairs");
        Block slab = FoundryPalette.shape("polished_foundry_stone_slab");
        for (int i = 0, y = topY; y >= bottomY; i++, y--) {
            int[] p = ring[i % ring.length];
            int[] prev = ring[Math.floorMod(i - 1, ring.length)];
            Direction up = Direction.fromDelta(prev[0] - p[0], 0, prev[1] - p[1]);
            b.set(p[0], y, p[1], up == null ? FrontierRegistries.POLISHED_FOUNDRY_STONE.get().defaultBlockState()
                    : FoundryBuilder.stair(steps, up, false));
            if (y - 1 >= bottomY) {
                b.set(p[0], y - 1, p[1], slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
        }
        for (int i = 2, y = topY - 2; y - 3 >= bottomY; i++, y--) {
            if (i % 12 == 6 && !b.inAnyHall(0, y - 3, 0)) {
                int[] p = ring[i % ring.length]; // a lamp hung from under this step, over the turn below
                FoundryDecor.chainDown(b, p[0], y - 1, p[1], 1, Blocks.LANTERN);
            }
            if (i % 3 == 2) {
                niche(b, ring, i, y, (i / 3) % 6);
            }
        }
        vines(b, topY);
    }

    /** Vines down the wet top of the well, on the wall's inner face, where the cell before it is open. */
    private static void vines(FoundryBuilder b, int topY) {
        for (int y = topY - 1; y > topY - DAMP; y--) {
            if (!walled(b, y)) {
                continue;
            }
            for (Direction out : Direction.Plane.HORIZONTAL) {
                for (int t = -S; t <= S; t++) {
                    int x = out.getStepX() * S + (out.getStepX() == 0 ? t : 0);
                    int z = out.getStepZ() * S + (out.getStepZ() == 0 ? t : 0);
                    BlockPos at = new BlockPos(x, y, z);
                    if (b.chance(x, y, z, 3) && b.level().getBlockState(at).isAir()
                            && b.level().getBlockState(at.relative(out)).isSolidRender(b.level(), at.relative(out))) {
                        b.set(x, y, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(out), true));
                    }
                }
            }
        }
    }

    /** Whether the shaft has its own wall at y: everywhere outside the halls. */
    private static boolean walled(FoundryBuilder b, int y) {
        return !b.inAnyHall(0, y, -S - 1) && !b.inAnyHall(0, y + 1, -S - 1) && !b.inAnyHall(0, y - 1, -S - 1);
    }

    /**
     * A feature in the well's wall beside the step at y, at the walker's eye: a niche of bones, a lantern, an
     * empty slot, a skull with a candle, or a barred slot onto a sealed cell; every sixth turn of the cycle,
     * plain wall. Only where the wall is the shaft's own, clear of the halls, so no niche cuts into a hall.
     */
    private static void niche(FoundryBuilder b, int[][] ring, int i, int y, int kind) {
        int[] p = ring[i % ring.length];
        Direction out = outward(p);
        if (out == null || kind == 5) {
            return;
        }
        int[] prev = ring[Math.floorMod(i - 1, ring.length)];
        Direction back = outward(prev) == out ? Direction.fromDelta(prev[0] - p[0], 0, prev[1] - p[1]) : null;
        int wx = p[0] + out.getStepX(), wz = p[1] + out.getStepZ();
        int e = y + 2; // eye level for someone standing on this step
        for (int yy = y; yy <= y + 3; yy++) {
            if (!walled(b, yy) || b.inHallShell(wx + 2 * out.getStepX(), yy, wz + 2 * out.getStepZ())) {
                return;
            }
        }
        FoundryPalette.Mix wall = FoundryPalette.CRYPT_WALL;
        FoundryFurnish furnish = new FoundryFurnish(b);
        switch (kind) {
            case 0 -> { // the crew's bones, laid in the wall
                b.mix(wx + out.getStepX(), e, wz + out.getStepZ(), wall);
                FoundryDecor.bones(b, wx, e, wz, out.getClockWise().getAxis());
                if (back != null) {
                    b.mix(wx + back.getStepX() + out.getStepX(), e, wz + back.getStepZ() + out.getStepZ(), wall);
                    FoundryDecor.wallSkull(b, wx + back.getStepX(), e, wz + back.getStepZ(), out.getOpposite());
                }
            }
            case 1 -> {
                b.mix(wx + out.getStepX(), e, wz + out.getStepZ(), wall);
                b.set(wx, e, wz, Blocks.AIR);
                if (!furnish.put(FoundrySuite.ARCHIVE.palette, "lamp_table", wx, e, wz, out.getOpposite())) {
                    b.set(wx, e, wz, Blocks.LANTERN);
                }
            }
            case 2 -> { // an urn's slot: dark, or holding what was left in it
                b.mix(wx + out.getStepX(), e, wz + out.getStepZ(), wall);
                b.set(wx, e, wz, b.chance(wx, e, wz, 3) ? Blocks.COBWEB : Blocks.AIR);
                if (b.chance(wx, e + 1, wz, 2)) {
                    furnish.put(FoundrySuite.CRYPT.palette, b.chance(wx, e + 2, wz, 2) ? "skull" : "pot", wx, e, wz,
                            out.getOpposite());
                }
            }
            case 3 -> {
                b.mix(wx + out.getStepX(), e, wz + out.getStepZ(), wall);
                FoundryDecor.wallSkull(b, wx, e, wz, out.getOpposite());
                if (back != null) {
                    b.mix(wx + back.getStepX() + out.getStepX(), e, wz + back.getStepZ() + out.getStepZ(), wall);
                    FoundryDecor.candleCluster(b, wx + back.getStepX(), e, wz + back.getStepZ());
                }
            }
            case 4 -> cellSlot(b, wx, y, wz, out);
            default -> {
            }
        }
    }

    /** A slot of bars in the wall onto a cell no wider than a coffin, sealed on every side, with someone in it. */
    private static void cellSlot(FoundryBuilder b, int wx, int y, int wz, Direction out) {
        int cx = wx + out.getStepX(), cz = wz + out.getStepZ();
        Direction side = out.getClockWise();
        FoundryPalette.Mix wall = FoundryPalette.CRYPT_WALL;
        for (int yy = y + 1; yy <= y + 2; yy++) {
            b.set(wx, yy, wz, Blocks.IRON_BARS);
            b.mix(cx + out.getStepX(), yy, cz + out.getStepZ(), wall);
            b.mix(cx + side.getStepX(), yy, cz + side.getStepZ(), wall);
            b.mix(cx - side.getStepX(), yy, cz - side.getStepZ(), wall);
        }
        b.mix(cx, y, cz, wall);
        b.mix(cx, y + 3, cz, wall);
        FoundryDecor.skull(b, cx, y + 1, cz);
        b.set(cx, y + 2, cz, b.chance(cx, y + 2, cz, 2) ? Blocks.COBWEB : Blocks.AIR);
    }

    /** The way out of the ring from one of its edge cells, or null at a corner. */
    private static Direction outward(int[] p) {
        boolean xEdge = Math.abs(p[0]) == S, zEdge = Math.abs(p[1]) == S;
        if (xEdge == zEdge) {
            return null;
        }
        return xEdge ? (p[0] > 0 ? Direction.EAST : Direction.WEST) : (p[1] > 0 ? Direction.SOUTH : Direction.NORTH);
    }

    /** In each hall the shaft stands free, so ring it with a low wall, open where the stair meets the floor. */
    static void railings(FoundryBuilder b, int topY, FoundryBuilder.Hall... hs) {
        int[][] ring = ring();
        int r = S + 1;
        Block rail = FoundryPalette.shape("polished_foundry_stone_wall");
        for (FoundryBuilder.Hall h : hs) {
            int floor = h.minY() - 1;
            int[] landing = ring[(topY - floor) % ring.length];
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) != r && Math.abs(z) != r) {
                        continue;
                    }
                    if (Math.max(Math.abs(x - landing[0]), Math.abs(z - landing[1])) <= 1) {
                        continue;
                    }
                    b.set(x, floor + 1, z, rail);
                }
            }
        }
    }

    /** The 16 cells of the 5x5 ring around the core, in walking order. */
    static int[][] ring() {
        List<int[]> cells = new ArrayList<>();
        for (int x = -S; x < S; x++) cells.add(new int[]{x, -S});
        for (int z = -S; z < S; z++) cells.add(new int[]{S, z});
        for (int x = S; x > -S; x--) cells.add(new int[]{x, S});
        for (int z = S; z > -S; z--) cells.add(new int[]{-S, z});
        return cells.toArray(new int[0][]);
    }
}
