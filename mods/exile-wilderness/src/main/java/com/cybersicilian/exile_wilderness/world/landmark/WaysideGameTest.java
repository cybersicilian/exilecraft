package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every wayside kind builds on open ground, in each facing, with the things that make it what it is: the camp's
 * dead fire and pack, the shrine's candles, the well's water at the bottom of its shaft, the stand's ladder, bees
 * in the apiary's hives, a flock in the fold, copper pylons in a line, the survey note on its lectern, a fallen bell
 * by the tuning tower and the workshop's brick kiln, each with its log on a lectern. Each is
 * built with the build command's live ground on a field of earth laid in the void test world.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WaysideGameTest {
    private WaysideGameTest() {
    }

    @GameTest(template = "empty")
    public static void waysidesBuild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(400, 0, 400);
        int i = 0;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            check(helper, level, LandmarkKind.COLD_CAMP, base, i++, facing, s -> s.is(Blocks.CAMPFIRE), 1, true);
            check(helper, level, LandmarkKind.WAYSIDE_SHRINE, base, i++, facing, s -> s.is(Blocks.CANDLE), 1, false);
            check(helper, level, LandmarkKind.OLD_WELL, base, i++, facing, s -> s.is(Blocks.WATER), 2, false);
            check(helper, level, LandmarkKind.HUNTERS_STAND, base, i++, facing, s -> s.is(Blocks.LADDER), 5, true);
            check(helper, level, LandmarkKind.APIARY, base, i++, facing, s -> s.is(Blocks.BEEHIVE), 3, true);
            check(helper, level, LandmarkKind.SHEEPFOLD, base, i++, facing, s -> s.is(Blocks.SPRUCE_FENCE_GATE), 1, true);
            check(helper, level, LandmarkKind.RELAY_PYLON, base, i++, facing, s -> s.is(Blocks.OXIDIZED_CUT_COPPER)
                    || s.is(Blocks.WEATHERED_CUT_COPPER), 5, false);
            check(helper, level, LandmarkKind.SURVEY_POST, base, i++, facing, s -> s.is(Blocks.LECTERN), 1, true);
            check(helper, level, LandmarkKind.TUNING_TOWER, base, i++, facing, s -> s.is(Blocks.BELL), 1, true);
            check(helper, level, LandmarkKind.WORKSHOP_RUIN, base, i++, facing, s -> s.is(Blocks.BRICKS), 12, true);
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, ServerLevel level, LandmarkKind kind, BlockPos base, int slot, Direction facing,
                              Predicate<BlockState> mark, int atLeast, boolean container) {
        BlockPos at = base.offset((slot % 8) * 96, 0, (slot / 8) * 96);
        // The test world is void: lay a field of earth to build on, deep enough for the well.
        int r = kind.reach + 3;
        BlockPos ground = new BlockPos(at.getX(), level.getMinBuildHeight() + 10, at.getZ());
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - r, level.getMinBuildHeight(), at.getZ() - r,
                at.getX() + r, ground.getY() - 1, at.getZ() + r)) {
            level.setBlock(p, p.getY() == ground.getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
        }
        LandmarkPiece piece = LandmarkCommands.buildAt(level, kind, ground, facing, 0xC0FFEEL + slot);
        BoundingBox box = piece.getBoundingBox();
        int marks = 0;
        boolean bees = false;
        boolean book = false;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState s = level.getBlockState(p);
            if (mark.test(s)) {
                marks++;
            }
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof BeehiveBlockEntity hive && hive.getOccupantCount() > 0) {
                bees = true;
            }
            if (be instanceof LecternBlockEntity lectern && lectern.hasBook()) {
                book = true;
            }
        }
        String what = kind.id() + " facing " + facing;
        helper.assertTrue(marks >= atLeast, what + ": " + marks + " marks, wanted " + atLeast);
        if (container) {
            boolean loot = false;
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null) {
                    loot = true;
                    break;
                }
            }
            helper.assertTrue(loot, what + ": no container with a loot table");
        }
        if (kind == LandmarkKind.APIARY) {
            helper.assertTrue(bees, what + ": no bees in the hives");
        }
        if (kind == LandmarkKind.SURVEY_POST || kind == LandmarkKind.TUNING_TOWER || kind == LandmarkKind.WORKSHOP_RUIN) {
            helper.assertTrue(book, what + ": no log on the lectern");
        }
        if (kind == LandmarkKind.SHEEPFOLD) {
            AABB inside = AABB.of(box).inflate(1);
            int sheep = level.getEntitiesOfClass(Sheep.class, inside).size();
            helper.assertTrue(sheep >= 3, what + ": " + sheep + " sheep in the fold");
        }
    }
}
