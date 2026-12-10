package com.cybersicilian.exile_wilderness.world.keep;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;

/**
 * Where the keep is drawn: keep coordinates ({@link KeepPlan}: x east, z south, y absolute) clipped to the chunk
 * being generated, with the few shapes the masons use. Every pick that varies is a hash of its position, so a block is
 * the same whichever chunk draws it. Shared by every one-copy structure drawn from a fixed plan, one piece per chunk
 * column: Kaplan's Keep and the Stellar Cannon (world/cannon).
 */
public final class KeepCanvas {
    public static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final WorldGenLevel level;
    private final BoundingBox box;
    private final BlockPos origin;

    public KeepCanvas(WorldGenLevel level, BoundingBox box, BlockPos origin) {
        this.level = level;
        this.box = box;
        this.origin = origin;
    }

    /** Whether any column of r falls in this chunk. */
    public boolean touches(Rect r) {
        int x0 = box.minX() - origin.getX();
        int z0 = box.minZ() - origin.getZ();
        return r.maxX() >= x0 && r.minX() <= x0 + 15 && r.maxZ() >= z0 && r.minZ() <= z0 + 15;
    }

    public boolean touches(int cx, int cz, int r) {
        return touches(new Rect(cx - r, cx + r, cz - r, cz + r));
    }

    public void set(int x, int y, int z, BlockState s) {
        BlockPos p = origin.offset(x, y, z);
        if (box.isInside(p)) {
            level.setBlock(p, s, 2);
            Block b = s.getBlock();
            if (b instanceof CrossCollisionBlock || b instanceof WallBlock) {
                level.getChunk(p).markPosForPostprocessing(p); // bars and walls join up when the chunk is done
            }
        }
    }

    public BlockState get(int x, int y, int z) {
        return level.getBlockState(origin.offset(x, y, z));
    }

    public boolean inside(int x, int z) {
        BlockPos p = origin.offset(x, box.minY(), z);
        return p.getX() >= box.minX() && p.getX() <= box.maxX() && p.getZ() >= box.minZ() && p.getZ() <= box.maxZ();
    }

    /** Fills the box from (x0, y0, z0) to (x1, y1, z1), inclusive, with what {@code pick} chooses per block. */
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Pick pick) {
        int ax = Math.max(x0, box.minX() - origin.getX());
        int bx = Math.min(x1, box.maxX() - origin.getX());
        int az = Math.max(z0, box.minZ() - origin.getZ());
        int bz = Math.min(z1, box.maxZ() - origin.getZ());
        for (int x = ax; x <= bx; x++) {
            for (int z = az; z <= bz; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState s = pick.at(x, y, z);
                    if (s != null) {
                        set(x, y, z, s);
                    }
                }
            }
        }
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        fill(x0, y0, z0, x1, y1, z1, (x, y, z) -> s);
    }

    /** Lays rock under a column from just below y down to the first solid block (at most depth), so nothing floats. */
    public void found(int x, int y, int z, int depth, BlockState s) {
        if (!inside(x, z)) {
            return;
        }
        for (int d = 1; d <= depth; d++) {
            BlockState below = get(x, y - d, z);
            if (!below.isAir() && below.getFluidState().isEmpty()) {
                return;
            }
            set(x, y - d, z, s);
        }
    }

    /** Merlons along the top edge of a wall box: every other block on its rim, one course up. */
    public void crenels(Rect r, int y, Pick pick, IntPredicate skipX) {
        for (int x = r.minX(); x <= r.maxX(); x++) {
            for (int z = r.minZ(); z <= r.maxZ(); z++) {
                boolean rim = x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ();
                if (rim && ((x + z) & 1) == 0 && !skipX.test(x)) {
                    set(x, y, z, pick.at(x, y, z));
                }
            }
        }
    }

    /** An eternal brazier: netherrack burning on a stone, as the Core's infiniburn allows. */
    public void brazier(int x, int y, int z) {
        set(x, y, z, Blocks.NETHERRACK.defaultBlockState());
        set(x, y + 1, z, Blocks.FIRE.defaultBlockState());
    }

    /** A lectern facing {@code facing} with {@code book} open on it (a structure's lore book is read where it stands). */
    public void lectern(int x, int y, int z, Direction facing, ItemStack book) {
        set(x, y, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
        BlockPos p = origin.offset(x, y, z);
        if (box.isInside(p) && level.getBlockEntity(p) instanceof LecternBlockEntity lectern) {
            lectern.setBook(book);
        }
    }

    /** A lava source that falls from (x, y, z); its flow is scheduled so it runs once the chunk is live. */
    public void lavaSource(int x, int y, int z) {
        BlockPos p = origin.offset(x, y, z);
        if (box.isInside(p)) {
            level.setBlock(p, Blocks.LAVA.defaultBlockState(), 2);
            level.scheduleTick(p, Fluids.LAVA, 0);
        }
    }

    /** Hangs a chain from y up to the cavern roof (the first solid block, no higher than top). */
    public void chainUp(int x, int y, int z, int top) {
        if (!inside(x, z)) {
            return;
        }
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        for (int h = y; h <= top; h++) {
            BlockState here = get(x, h, z);
            if (!here.isAir()) {
                return;
            }
            set(x, h, z, chain);
        }
    }

    /** Blocks within radius of the segment from a to b: arms, hafts, straps. */
    public void limb(double ax, double ay, double az, double bx, double by, double bz, double radius, Pick pick) {
        int x0 = (int) Math.floor(Math.min(ax, bx) - radius);
        int x1 = (int) Math.ceil(Math.max(ax, bx) + radius);
        int y0 = (int) Math.floor(Math.min(ay, by) - radius);
        int y1 = (int) Math.ceil(Math.max(ay, by) + radius);
        int z0 = (int) Math.floor(Math.min(az, bz) - radius);
        int z1 = (int) Math.ceil(Math.max(az, bz) + radius);
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double len2 = dx * dx + dy * dy + dz * dz;
        fill(x0, y0, z0, x1, y1, z1, (x, y, z) -> {
            double t = len2 == 0 ? 0 : Math.clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / len2, 0.0, 1.0);
            double ex = x - (ax + t * dx);
            double ey = y - (ay + t * dy);
            double ez = z - (az + t * dz);
            return ex * ex + ey * ey + ez * ez <= radius * radius ? pick.at(x, y, z) : null;
        });
    }

    public static BlockState axis(BlockState log, Direction.Axis a) {
        return log.hasProperty(BlockStateProperties.AXIS) ? log.setValue(BlockStateProperties.AXIS, a) : log;
    }

    public static BlockState facing(BlockState s, Direction d) {
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        }
        return s.hasProperty(BlockStateProperties.FACING) ? s.setValue(BlockStateProperties.FACING, d) : s;
    }

    /** A position hash in [0, 100). */
    public static int roll(int x, int y, int z) {
        int h = x * 73856093 ^ y * 83492791 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return Math.floorMod(h, 100);
    }

    /** What a shape lays at one block; null leaves it as it is. */
    @FunctionalInterface
    public interface Pick {
        BlockState at(int x, int y, int z);
    }
}
