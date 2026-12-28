package net.minecraft.world.phys.shapes;

import net.minecraft.core.Direction;

/** Same package to check the protected coordinate arrays directly. */
public final class AxisCheck {
    public static void compare(VoxelShape a, VoxelShape b) {
        assert a.getClass() == b.getClass();
        for (var axis : Direction.Axis.values()) {
            var left = a.getCoords(axis);
            var right = b.getCoords(axis);
            assert left.size() == right.size() : axis;
            for (int i = 0; i < left.size(); i++) {
                assert Double.doubleToRawLongBits(left.getDouble(i)) ==
                        Double.doubleToRawLongBits(right.getDouble(i)) : axis + " " + i;
            }
        }
        assert a.toAabbs().equals(b.toAabbs());
        assert !Shapes.joinIsNotEmpty(a, b, BooleanOp.NOT_SAME);
    }
}
