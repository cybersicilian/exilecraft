package com.cybersicilian.exile_wilderness.world.landform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The tree shapes (#1671): {@link #snag}, a standing dead trunk with a wild hive in it (a bee tree). Kept apart from
 * the earth and rock shapes, since a tree reads its wood's axis and a hive keeps live bees.
 */
final class TreeShapes {
    private TreeShapes() {
    }

    /**
     * A snag {@code height} tall of one {@code body} wood, two or three stubs of branch on its upper half, and
     * {@code inner} in place of the trunk two thirds up, facing out one way; a bee nest or hive there holds {@code rim}
     * bees (at least one) and some honey. {@code dressing} (flowers) round its foot out to {@code radius}.
     */
    static void snag(LandformFeature.Site s) {
        int h = Math.max(4, s.c.height().sample(s.random));
        BlockState wood = s.pick(s.c.body(), new BlockPos(s.x, s.y0 + 1, s.z));
        for (int y = s.y0 + 1; y <= s.y0 + h; y++) {
            s.set(new BlockPos(s.x, y, s.z), axis(wood, Direction.Axis.Y));
        }
        int stubs = 2 + s.random.nextInt(2);
        for (int i = 0; i < stubs; i++) {
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(s.random);
            int y = s.y0 + h / 2 + 1 + s.random.nextInt(Math.max(1, h / 2 - 1));
            int len = 1 + s.random.nextInt(2);
            for (int k = 1; k <= len; k++) {
                BlockPos pos = new BlockPos(s.x + d.getStepX() * k, y, s.z + d.getStepZ() * k);
                if (s.level.isEmptyBlock(pos)) {
                    s.set(pos, axis(wood, d.getAxis()));
                }
            }
        }
        Direction face = Direction.Plane.HORIZONTAL.getRandomDirection(s.random);
        BlockPos nest = new BlockPos(s.x, s.y0 + 1 + (2 * h) / 3, s.z);
        BlockState hive = s.pick(s.c.inner(), nest);
        if (hive.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            hive = hive.setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        }
        if (hive.hasProperty(BeehiveBlock.HONEY_LEVEL)) {
            hive = hive.setValue(BeehiveBlock.HONEY_LEVEL, 2 + s.random.nextInt(4));
        }
        s.set(nest, hive);
        int bees = Math.max(1, s.c.rim().sample(s.random));
        s.level.getBlockEntity(nest, BlockEntityType.BEEHIVE).ifPresent(be -> {
            for (int i = 0; i < bees; i++) {
                be.storeBee(BeehiveBlockEntity.Occupant.create(s.random.nextInt(599)));
            }
        });
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                if ((dx != 0 || dz != 0) && s.d(dx, dz) <= 1) {
                    s.dress(s.x + dx, s.z + dz, s.ground(s.x + dx, s.z + dz) + 1);
                }
            }
        }
    }

    private static BlockState axis(BlockState wood, Direction.Axis axis) {
        return wood.hasProperty(BlockStateProperties.AXIS) ? wood.setValue(BlockStateProperties.AXIS, axis) : wood;
    }
}
