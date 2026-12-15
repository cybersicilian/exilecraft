package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The weak points read in a real world (docs/invasions-and-defense.md): a stone-brick wall with a lip and a footing
 * reads hard, lipped and deep; a plank wall on dirt reads soft, lipless and shallow; a log is walked round; a turret
 * near the wall counts as a gun. Barbed coping on a wall's top reads as a lip when its lip leans out, and not when it
 * leans in (#1907). A listening drum near a shallow wall marks its stretch heard, answered against sappers (#1946).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WallSurveyGameTest {
    private WallSurveyGameTest() {
    }

    @GameTest(template = "empty")
    public static void aLippedStoneWallAndAPlankWallReadAsBuilt(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        // z 0: stone bricks three high at x 2, a lip on the outside at the top, and three more under the ground.
        for (int y = -1; y <= 4; y++) h.setBlock(new BlockPos(2, y, 0), Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(3, 4, 0), Blocks.STONE_BRICKS);
        // z 2: a plank wall two high at x 2, standing on dirt.
        h.setBlock(new BlockPos(2, 1, 2), Blocks.DIRT);
        h.setBlock(new BlockPos(2, 2, 2), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(2, 3, 2), Blocks.OAK_PLANKS);
        // z 4: a tree trunk at x 2, which is no wall.
        for (int y = 2; y <= 5; y++) h.setBlock(new BlockPos(2, y, 4), Blocks.OAK_LOG);
        ServerLevel level = h.getLevel();
        Front stone = WallSurvey.front(level, h.absolutePos(new BlockPos(0, 2, 0)), 0, 4, 0, List.of());
        h.assertTrue(stone.walled() && stone.hard() && stone.lip(), "the stone wall reads walled, hard and lipped: " + stone);
        h.assertTrue(stone.footing() == Front.DEEP, "three stone bricks under it are a deep footing: " + stone);
        h.assertTrue(Math.abs(stone.wall() - 3) < 1e-6, "three blocks high: " + stone);
        Front planks = WallSurvey.front(level, h.absolutePos(new BlockPos(0, 2, 2)), 0, 4, 0, List.of());
        h.assertTrue(planks.walled() && !planks.hard() && !planks.lip() && planks.footing() == 0,
                "the plank wall reads soft, lipless and shallow: " + planks);
        Front tree = WallSurvey.front(level, h.absolutePos(new BlockPos(0, 2, 4)), 0, 4, 0, List.of());
        h.assertFalse(tree.walled(), "a tree is walked round: " + tree);
        h.setBlock(new BlockPos(1, 2, 1), DefenseRegistry.ARROW_TURRET.get());
        BlockPos center = h.absolutePos(new BlockPos(0, 2, 0));
        Front guarded = WallSurvey.front(level, center, 0, 4, 0, WallSurvey.turrets(level, center));
        h.assertTrue(guarded.guns() >= 1, "the arrow turret beside it covers it: " + guarded);
        h.assertTrue(WallSurvey.armed(level, WallSurvey.turrets(level, center)).isEmpty(), "a turret with no arrows is no gun (#1924)");
        h.setBlock(new BlockPos(1, 3, 1), Blocks.BARREL);
        ((net.minecraft.world.level.block.entity.BarrelBlockEntity) h.getBlockEntity(new BlockPos(1, 3, 1)))
                .setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW, 8));
        h.assertTrue(WallSurvey.armed(level, WallSurvey.turrets(level, center)).size() == 1, "fed arrows, it is a gun again");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void barbedCopingReadsAsALipWhenItLeansOut(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 2; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        // A stone-brick wall two high at x 2, coped on top: at z 0 its lip leans east, out toward the walk's start;
        // at z 2 it leans west, into the town.
        for (int z = 0; z <= 2; z += 2) {
            h.setBlock(new BlockPos(2, 2, z), Blocks.STONE_BRICKS);
            h.setBlock(new BlockPos(2, 3, z), Blocks.STONE_BRICKS);
            h.setBlock(new BlockPos(2, 4, z), DefenseRegistry.BARBED_COPING.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, z == 0 ? Direction.EAST : Direction.WEST));
        }
        ServerLevel level = h.getLevel();
        Front out = WallSurvey.front(level, h.absolutePos(new BlockPos(0, 2, 0)), 0, 4, 0, List.of());
        h.assertTrue(out.walled() && out.lip(), "coping leaning out is a lip: " + out);
        h.assertTrue(Math.abs(out.wall() - 3) < 1e-6, "the coping is the wall's top course: " + out);
        Front in = WallSurvey.front(level, h.absolutePos(new BlockPos(0, 2, 2)), 0, 4, 0, List.of());
        h.assertTrue(in.walled() && !in.lip(), "coping leaning in is no lip to a climber outside: " + in);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aListeningDrumMarksTheStretchItHears(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 2; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        // A plank wall two high at x 2 on dirt: no footing a sapper can't dig.
        h.setBlock(new BlockPos(2, 1, 0), Blocks.DIRT);
        h.setBlock(new BlockPos(2, 2, 0), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(2, 3, 0), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(2, 2, 2), DefenseRegistry.LISTENING_DRUM.get());
        // A drum signs in with the world's drums as its block entity loads (ListeningDrumBlockEntity.onLoad), which is
        // the tick after it is set down: read in the tick it was placed, no drum hears anything.
        h.startSequence()
                .thenWaitUntil(() -> {
                    Front f = WallSurvey.front(h.getLevel(), h.absolutePos(new BlockPos(0, 2, 0)), 0, 4, 0, List.of());
                    h.assertTrue(f.walled() && f.footing() == 0, "the plank wall reads shallow: " + f);
                    h.assertTrue(f.heard() && f.sapperAnswered(), "the drum two blocks off hears under it: " + f);
                })
                .thenSucceed();
    }
}
