package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A part's 16x16 sprite laid flat on a block's top face, the way the worker sees it: sprite row 0 lies away from them,
 * column 0 on their left. {@code facing} is the way the worker faced when the piece was laid. Carving and the anvil
 * both work a sprite this way, so a hit, a cell drawn and a pixel on the item are the same pixel.
 */
public final class PixelFace {
    private PixelFace() {
    }

    /** The sprite pixel (column, row) a hit on the block at {@code pos} lands on. */
    public static int[] pixel(Direction facing, BlockPos pos, Vec3 hit) {
        int n = PixelMask.SIZE;
        int cx = Mth.clamp((int) Math.floor((hit.x - pos.getX()) * n), 0, n - 1);
        int cz = Mth.clamp((int) Math.floor((hit.z - pos.getZ()) * n), 0, n - 1);
        return toSprite(facing, cx, cz);
    }

    /** Keep fractions within the pixel for tools that give a little leeway at a marked edge. */
    public static PixelMask.Hit aim(Direction facing, BlockPos pos, Vec3 hit) {
        int[] xy = pixel(facing, pos, hit);
        int[] block = toBlock(facing, xy[0], xy[1]);
        double dx = (hit.x - pos.getX()) * PixelMask.SIZE - block[0] - 0.5;
        double dz = (hit.z - pos.getZ()) * PixelMask.SIZE - block[1] - 0.5;
        return switch (facing) {
            case SOUTH -> new PixelMask.Hit(xy[0], xy[1], -dx, -dz);
            case EAST -> new PixelMask.Hit(xy[0], xy[1], dz, -dx);
            case WEST -> new PixelMask.Hit(xy[0], xy[1], -dz, dx);
            default -> new PixelMask.Hit(xy[0], xy[1], dx, dz);
        };
    }

    /** The block cell (x, z) to the sprite pixel (column, row). */
    public static int[] toSprite(Direction facing, int cx, int cz) {
        int m = PixelMask.SIZE - 1;
        return switch (facing) {
            case SOUTH -> new int[]{m - cx, m - cz};
            case EAST -> new int[]{cz, m - cx};
            case WEST -> new int[]{m - cz, cx};
            default -> new int[]{cx, cz};
        };
    }

    /** The sprite pixel (column, row) to the block cell (x, z): the inverse of {@link #toSprite}. */
    public static int[] toBlock(Direction facing, int x, int y) {
        int m = PixelMask.SIZE - 1;
        return switch (facing) {
            case SOUTH -> new int[]{m - x, m - y};
            case EAST -> new int[]{m - y, x};
            case WEST -> new int[]{y, m - x};
            default -> new int[]{x, y};
        };
    }

    /** The rotation about Y, in degrees, that turns a sprite laid for a worker facing north to one facing {@code facing}. */
    public static float yaw(Direction facing) {
        return 180.0F - facing.toYRot();
    }
}
