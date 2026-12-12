package com.cybersicilian.exile_wilderness.world.landform;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The cliff-face shapes (#1671): a landform set into the steepest face near its chunk's centre rather than on flat
 * ground. {@link #alcove} hollows the face at its foot (a sea cave, a painted shelter); {@link #curtain} hangs a sheet
 * or ledges down it (a frozen waterfall, a bird cliff). Both place nothing where no face falls at least {@code height}.
 */
final class CliffShapes {
    /** Farthest a write may reach from the chunk centre (LandformFeature's REACH). */
    private static final int REACH = 23;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private CliffShapes() {
    }

    /**
     * A face: the foot column ({@code fx}, {@code fz}) just out from the cliff, the ground there ({@code footY}), the
     * top of the cliff ({@code topY}), and the way out from the cliff ({@code dx}, {@code dz}).
     */
    record Face(int fx, int fz, int footY, int topY, int dx, int dz) {
        int lx() {
            return -dz;
        }

        int lz() {
            return dx;
        }
    }

    /** The steepest fall, sampled every other column, near the centre; null when none falls {@code minDrop} or more. */
    static Face face(LandformFeature.Site s, int minDrop) {
        int lim = Math.max(0, REACH - 4 - s.r);
        int best = 0;
        int bx = 0;
        int bz = 0;
        int[] bd = null;
        for (int px = s.x - lim; px <= s.x + lim; px += 2) {
            for (int pz = s.z - lim; pz <= s.z + lim; pz += 2) {
                int g = s.ground(px, pz);
                for (int[] d : DIRS) {
                    int drop = g - s.ground(px + 3 * d[0], pz + 3 * d[1]);
                    if (drop > best) {
                        best = drop;
                        bx = px;
                        bz = pz;
                        bd = d;
                    }
                }
            }
        }
        if (bd == null || best < minDrop) {
            return null;
        }
        int top = s.ground(bx, bz);
        int fx = bx + 3 * bd[0];
        int fz = bz + 3 * bd[1];
        for (int k = 1; k <= 3; k++) {
            if (s.ground(bx + k * bd[0], bz + k * bd[1]) < top - 2) {
                fx = bx + k * bd[0];
                fz = bz + k * bd[1];
                break;
            }
        }
        return new Face(fx, fz, s.ground(fx, fz), top, bd[0], bd[1]);
    }

    /**
     * A hollow cut into the face at its foot: {@code radius} deep and about as wide, a half dome up to {@code radius}
     * high, always keeping two blocks of roof under the cliff top. Floored with {@code body}; {@code inner} set in its
     * walls and roof now and then ({@code inner_chance}: ochre on a shelter's walls); below sea level it holds
     * {@code fluid} (a sea cave's water). {@code dressing} on its floor.
     */
    static boolean alcove(LandformFeature.Site s) {
        Face f = face(s, s.c.height().sample(s.random));
        if (f == null) {
            return false;
        }
        int r = s.r;
        int high = Math.max(3, r);
        int sea = s.level.getSeaLevel();
        Set<Long> cut = new HashSet<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = 1; k <= r; k++) {
            for (int l = -r; l <= r; l++) {
                int px = f.fx() - k * f.dx() + l * f.lx();
                int pz = f.fz() - k * f.dz() + l * f.lz();
                boolean any = false;
                for (int v = 0; v <= high; v++) {
                    double e = sq(k / (r + 0.5)) + sq(l / (r * 0.8 + 0.5)) + sq(v / (high + 0.5));
                    int y = f.footY() + 1 + v;
                    if (e >= 1 || y > f.topY() - 2) {
                        continue;
                    }
                    p.set(px, y, pz);
                    BlockState fill = y < sea && s.c.fluid().isPresent() ? s.c.fluid().get() : air();
                    s.set(p, fill);
                    cut.add(p.asLong());
                    any = true;
                }
                if (any) {
                    p.set(px, f.footY(), pz);
                    s.set(p, s.pick(s.c.body(), p));
                    if (s.c.dressing().isPresent() && s.random.nextFloat() < s.c.dressingChance()) {
                        BlockPos up = p.above();
                        BlockState d = s.pick(s.c.dressing().get(), up);
                        if (s.level.isEmptyBlock(up) && d.canSurvive(s.level, up)) {
                            s.set(up, d);
                        }
                    }
                }
            }
        }
        // The walls and roof: what borders the hollow and was not cut, now and then inner.
        for (long at : cut) {
            BlockPos c = BlockPos.of(at);
            for (BlockPos n : new BlockPos[]{c.above(), c.relative(Direction.fromDelta(-f.dx(), 0, -f.dz())),
                    c.offset(f.lx(), 0, f.lz()), c.offset(-f.lx(), 0, -f.lz())}) {
                if (!cut.contains(n.asLong()) && s.level.getBlockState(n).blocksMotion()
                        && s.random.nextFloat() < s.c.innerChance()) {
                    s.set(n, s.pick(s.c.inner(), n));
                }
            }
        }
        return !cut.isEmpty();
    }

    /**
     * Down the face, {@code radius} to either side of the fall: without {@code rim}, a sheet of {@code body} hung one
     * block out from the cliff from its top, longest in the middle, with {@code inner} heaped where it meets the ground
     * (a frozen waterfall); with {@code rim}, ledges of {@code body} jutting from the cliff every {@code rim} blocks up,
     * {@code dressing} on them and {@code inner} now and then in the cliff between (a bird cliff's guano).
     */
    static boolean curtain(LandformFeature.Site s) {
        Face f = face(s, s.c.height().sample(s.random));
        if (f == null) {
            return false;
        }
        int r = s.r;
        int rim = s.c.rim().sample(s.random);
        boolean placed = false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int l = -r; l <= r; l++) {
            // This line's wall: the first column in from the foot that stands well above it.
            int wx = 0;
            int wz = 0;
            int wallTop = Integer.MIN_VALUE;
            for (int k = 0; k <= 4; k++) {
                int cx = f.fx() - k * f.dx() + l * f.lx();
                int cz = f.fz() - k * f.dz() + l * f.lz();
                int g = s.ground(cx, cz);
                if (g >= f.footY() + 3) {
                    wx = cx;
                    wz = cz;
                    wallTop = g;
                    break;
                }
            }
            if (wallTop == Integer.MIN_VALUE) {
                continue;
            }
            int ox = wx + f.dx();
            int oz = wz + f.dz();
            int floor = s.surface(ox, oz, wallTop);
            if (rim <= 0) {
                double share = (1 - Math.abs(l) / (r + 1.0)) * (0.6 + 0.4 * s.random.nextDouble());
                int bottom = Math.max(floor + 1, wallTop - (int) Math.round((wallTop - floor) * share));
                for (int y = wallTop; y >= bottom; y--) {
                    p.set(ox, y, oz);
                    if (s.level.isEmptyBlock(p)) {
                        s.set(p, s.pick(s.c.body(), p));
                        placed = true;
                    }
                }
                if (bottom == floor + 1) {
                    p.set(ox, floor + 1, oz);
                    s.set(p, s.pick(s.c.inner(), p));
                }
            } else {
                for (int y = floor + rim; y < wallTop; y++) {
                    p.set(wx, y, wz);
                    if ((y - floor) % rim != 0) {
                        if (s.level.getBlockState(p).blocksMotion() && s.random.nextFloat() < s.c.innerChance()) {
                            s.set(p, s.pick(s.c.inner(), p));
                        }
                        continue;
                    }
                    p.set(ox, y, oz);
                    if (!s.level.isEmptyBlock(p) || s.random.nextFloat() >= 0.7f) {
                        continue;
                    }
                    s.set(p, s.pick(s.c.body(), p));
                    placed = true;
                    BlockPos up = p.above();
                    if (s.c.dressing().isPresent() && s.random.nextFloat() < s.c.dressingChance() && s.level.isEmptyBlock(up)) {
                        BlockState d = s.pick(s.c.dressing().get(), up);
                        if (d.canSurvive(s.level, up)) {
                            s.set(up, d);
                        }
                    }
                }
            }
        }
        return placed;
    }

    private static double sq(double v) {
        return v * v;
    }

    private static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }
}
