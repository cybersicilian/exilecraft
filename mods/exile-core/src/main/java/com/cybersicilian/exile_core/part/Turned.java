package com.cybersicilian.exile_core.part;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What is drawn facing north, turned to the side a block faces: points, boxes and shapes inside the unit block. */
public final class Turned {
    private Turned() {}

    /** The side the block faces; north for one that faces nowhere. */
    public static Direction facing(BlockState state) {
        return state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    /** A point of the block facing {@code facing}, where it is while the block faces north. */
    public static Vec3 toNorth(Vec3 p, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(p.z, p.y, 1 - p.x);
            case SOUTH -> new Vec3(1 - p.x, p.y, 1 - p.z);
            case WEST -> new Vec3(1 - p.z, p.y, p.x);
            default -> p;
        };
    }

    /** A point of the block as it faces north, in texels, where it is in the world for the block at {@code pos}. */
    public static Vec3 spot(BlockPos pos, BlockState state, double x, double y, double z) {
        Direction facing = facing(state);
        // turning back from a side is turning on from the one across from it
        Vec3 at = toNorth(new Vec3(x / 16, y / 16, z / 16), facing.getAxis() == Direction.Axis.X ? facing.getOpposite() : facing);
        return at.add(pos.getX(), pos.getY(), pos.getZ());
    }

    /** A side of the block as it faces north ({@code EAST} for its right flank), turned to the side it faces now. */
    public static Direction side(Direction north, Direction facing) {
        if (!north.getAxis().isHorizontal()) return north;
        Direction out = north;
        // 2D values run S, W, N, E: each step past north is a quarter turn clockwise (as toNorth undoes)
        for (int i = 0; i < Math.floorMod(facing.get2DDataValue() - Direction.NORTH.get2DDataValue(), 4); i++) out = out.getClockWise();
        return out;
    }

    /** A north-facing box, turned. */
    public static AABB box(AABB b, Direction facing) {
        return switch (facing) {
            case EAST -> new AABB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
            case SOUTH -> new AABB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY, 1 - b.minZ);
            case WEST -> new AABB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
            default -> b;
        };
    }

    /** A north-facing shape for each side, by {@link Direction#get2DDataValue()}. */
    public static VoxelShape[] shapes(VoxelShape north) {
        VoxelShape[] out = new VoxelShape[4];
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape turned = Shapes.empty();
            for (AABB b : north.toAabbs()) turned = Shapes.or(turned, Shapes.create(box(b, d)));
            out[d.get2DDataValue()] = turned.optimize();
        }
        return out;
    }
}
