package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.WallBlock.*;

/** Two geometry tables. Never retain block, state, property map or definition references. */
public final class WallShapes {
    private static volatile VoxelShape[] outline, collision;
    private WallShapes() {}

    public static int kind(float post, float side, float top, float bottom, float low, float tall) {
        if (post != 4 || side != 3 || Float.floatToRawIntBits(bottom) != 0 || top != tall) return 0;
        return top == 16 && low == 14 ? 1 : top == 24 && low == 24 ? 2 : 0;
    }

    private static boolean eligible(BlockState base) {
        var props = base.getProperties();
        if (props.size() != 6 && props.size() != 7) return false;
        int found = 0;
        for (var p : props) {
            if (p == UP || p == EAST_WALL || p == NORTH_WALL || p == WEST_WALL || p == SOUTH_WALL || p == WATERLOGGED)
                found++;
            else if (!(p instanceof BooleanProperty flag && p.getName().equals("ichorlogged")) || base.getValue(flag))
                return false;
        }
        return found == 6;
    }

    public static Map<BlockState, VoxelShape> lookup(WallBlock block, int kind) {
        var shapes = kind == 1 ? outline : kind == 2 ? collision : null;
        if (shapes == null) return null;
        var base = block.defaultBlockState();
        if (!eligible(base)) return null;
        return build(base, shapes, null);
    }

    public static void capture(WallBlock block, int kind, Map<BlockState, VoxelShape> map) {
        if (kind != 1 && kind != 2 || (kind == 1 ? outline : collision) != null
                || block.getClass() != WallBlock.class || !(map instanceof ImmutableMap) || map.size() != 324) return;
        var base = block.defaultBlockState();
        if (!eligible(base)) return;
        var shapes = new VoxelShape[162];
        if (build(base, shapes, map) == null) return;
        if (kind == 1) outline = shapes;
        else collision = shapes;
    }

    // Same iteration and water-pair order as WallBlock.makeShapes. Certify the first table against
    // every actual key and both values before publication. New walls always get their own map.
    private static Map<BlockState, VoxelShape> build(BlockState base, VoxelShape[] shapes,
                                                     Map<BlockState, VoxelShape> original) {
        var entries = original == null ? null : original.entrySet().iterator();
        var out = entries == null ? ImmutableMap.<BlockState,VoxelShape>builderWithExpectedSize(324) : null;
        int i = 0;
        for (var up : UP.getPossibleValues()) for (var east : EAST_WALL.getPossibleValues())
        for (var north : NORTH_WALL.getPossibleValues()) for (var west : WEST_WALL.getPossibleValues())
        for (var south : SOUTH_WALL.getPossibleValues()) {
            var key = base.setValue(UP, up).setValue(EAST_WALL, east).setValue(WEST_WALL, west)
                    .setValue(NORTH_WALL, north).setValue(SOUTH_WALL, south);
            var dry = key.setValue(WATERLOGGED, false);
            var wet = key.setValue(WATERLOGGED, true);
            if (i >= shapes.length) return null;
            if (entries != null) {
                var a = entries.next();
                var b = entries.next();
                if (a.getKey() != dry || b.getKey() != wet || a.getValue() != b.getValue()) return null;
                shapes[i] = a.getValue();
            } else {
                out.put(dry, shapes[i]);
                out.put(wet, shapes[i]);
            }
            i++;
        }
        if (i != shapes.length) return null;
        return entries == null ? out.buildOrThrow() : original;
    }
}
