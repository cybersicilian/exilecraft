package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.anu.WeighingAltarBlock.Pan;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Weighing Hall, headless (docs/bosses/27-anu.md § Summon and arena, #3099): the hall is read off its altar
 * whichever way it was turned, the Canopic Heart in the altar's pan raises Anu and comes back on a reset, and what a
 * player builds in the fight crumbles. The hall itself is not laid here (it is 48 by 75): only its altar, a floor and,
 * where a test needs them, the Assessors, set in the cells {@link AnuHall} names.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnuHallGameTest {
    private AnuHallGameTest() {
    }

    /** Its frame turns with the altar, and its figures hold: forty-two Assessors, a seal between altar and middle. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "anu_hall")
    public static void theHallIsReadOffItsAltar(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
            helper.assertTrue(AnuHall.at(level, at) == null, "bare air read as a Weighing Hall");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                level.setBlockAndUpdate(at, AnuRegistry.WEIGHING_ALTAR.get().defaultBlockState()
                        .setValue(WeighingAltarBlock.FACING, facing));
                AnuHall hall = AnuHall.at(level, at);
                helper.assertTrue(hall != null, "no hall at an altar facing " + facing);
                List<BlockPos> assessors = hall.assessors();
                Set<BlockPos> cells = new HashSet<>(assessors);
                helper.assertTrue(assessors.size() == AnuHall.ASSESSORS && cells.size() == AnuHall.ASSESSORS,
                        "the Assessors are not forty-two in forty-two cells");
                for (BlockPos p : assessors) {
                    helper.assertTrue(p.getY() - at.getY() == AnuHall.PLINTH, "an Assessor stood off its plinth");
                    helper.assertTrue(hall.holds(Vec3.atBottomCenterOf(p)), "an Assessor stood outside the hall");
                }
                Vec3 centre = hall.centre(), seal = hall.seal();
                helper.assertTrue(hall.holds(centre) && hall.holds(seal), "the hall's middle or its seal is outside it");
                Vec3 down = new Vec3(facing.getStepX(), 0.0, facing.getStepZ());
                double toSeal = seal.subtract(Vec3.atBottomCenterOf(at)).dot(down);
                double toCentre = centre.subtract(Vec3.atBottomCenterOf(at)).dot(down);
                helper.assertTrue(toSeal > 0.0 && toSeal < toCentre, "the seal is not between the altar and the hall's middle");
                helper.assertFalse(hall.holds(Vec3.atBottomCenterOf(at).subtract(down.scale(6.0))), "behind the altar's wall is in the hall");
                Vec3 foot = hall.wall(centre.add(7.0, 0.0, 3.0));
                helper.assertTrue(hall.holds(foot), "the embalmed would climb out outside the hall");
                double fromWall = Math.min((AnuHall.EAST - AnuHall.WEST + 1) / 2.0 - Math.abs(foot.subtract(centre).dot(
                        new Vec3(down.z, 0.0, -down.x))), (AnuHall.SOUTH - AnuHall.NORTH + 1) / 2.0 - Math.abs(foot.subtract(centre).dot(down)));
                helper.assertTrue(Math.abs(fromWall - AnuHall.CLIMB_IN) < 0.01, "the embalmed would not climb out at a wall's foot");
                Vec3 rib = hall.pillarNear(centre);
                helper.assertTrue(hall.holds(rib) && rib.distanceTo(centre) < 12.0, "no rib pillar stands near the hall's middle");
                helper.assertTrue(hall.pastDoor(hall.door().add(down.scale(1.0))) && !hall.pastDoor(centre),
                        "the door is not in the wall across from the altar");
                helper.assertTrue(hall.ground(hall.cell(AnuHall.WEST - 1, 3, 10)) && !hall.ground(hall.cell(AnuHall.WEST - 4, 3, 10)),
                        "the hall's walls are not its ground, or the valley past them is");
            }
            level.removeBlock(at, false);
            helper.succeed();
        });
    }

    /** The Assessors light in their order, a count at a time, and all go dark together. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "anu_hall")
    public static void theAssessorsCountInTurn(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-24, 0, -4), new BlockPos(24, 6, 42), () -> {
            ServerLevel level = helper.getLevel();
            AnuHall hall = altar(helper, new BlockPos(0, 2, 0));
            List<BlockPos> cells = hall.assessors();
            for (BlockPos p : cells) level.setBlockAndUpdate(p, AnuRegistry.ASSESSOR.get().defaultBlockState());
            helper.assertTrue(hall.lit(level) == 0, "an Assessor's eyes were lit at rest");
            BlockPos last = hall.light(level, 5);
            helper.assertTrue(hall.lit(level) == 5 && cells.get(4).equals(last), "five of the count lit other than the first five");
            helper.assertTrue(level.getBlockState(cells.get(0)).getValue(AssessorBlock.LIT)
                    && !level.getBlockState(cells.get(5)).getValue(AssessorBlock.LIT), "they did not light from the door round");
            hall.light(level, AnuHall.ASSESSORS);
            helper.assertTrue(hall.lit(level) == AnuHall.ASSESSORS, "the whole count did not light all forty-two");
            hall.dark(level);
            helper.assertTrue(hall.lit(level) == 0, "their eyes did not close");
            for (BlockPos p : cells) level.removeBlock(p, false);
            level.removeBlock(hall.altar(), false);
            helper.succeed();
        });
    }

    /** The heart sinks the pan and he rises at the seal; a reset gives the heart back; his death spends it. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "anu_hall")
    public static void theHeartWakesHimAndIsSpentOnlyOnHisDeath(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-4, 0, -1), new BlockPos(4, 10, 12), () -> {
            ServerLevel level = helper.getLevel();
            for (int x = -4; x <= 4; x++) {
                for (int z = -1; z <= 12; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.SOUL_SOIL);
            }
            AnuHall hall = altar(helper, new BlockPos(0, 2, 0));
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.assertTrue(hall.pan(level) == Pan.EMPTY, "the pan did not start bare");
            AnuEntity anu = hall.wake(level, player);
            helper.assertTrue(anu != null && anu.hall() != null, "the heart in the pan raised no Anu of this hall");
            helper.assertTrue(hall.pan(level) == Pan.SUNK, "the pan did not sink under the heart");
            helper.assertTrue(anu.position().distanceTo(hall.seal()) < 0.1, "he did not rise at the seal");
            helper.assertTrue(hall.wake(level, player) == null, "a second Anu rose in the same hall");
            anu.discard(); // the hall emptied and he sank
            helper.assertTrue(hall.pan(level) == Pan.HEART, "a reset did not give the heart back to the pan");
            AnuEntity again = hall.wake(level, player);
            helper.assertTrue(again != null && hall.pan(level) == Pan.SUNK, "the heart in its pan did not raise him again");
            again.kill();
            helper.assertTrue(hall.pan(level) == Pan.EMPTY, "his death did not spend the heart");
            again.discard();
            level.removeBlock(hall.altar(), false);
            helper.succeed();
        });
    }

    /** A block set in the fight is a fight block: it is what his bolt may break, and it crumbles when the fight ends. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "anu_hall")
    public static void fightBlocksCrumble(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-4, 0, -1), new BlockPos(4, 10, 12), () -> {
            ServerLevel level = helper.getLevel();
            for (int x = -4; x <= 4; x++) {
                for (int z = -1; z <= 12; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.SOUL_SOIL);
            }
            AnuHall hall = altar(helper, new BlockPos(0, 2, 0));
            AnuEntity anu = hall.wake(level, helper.makeMockPlayer(GameType.SURVIVAL));
            helper.assertTrue(anu != null, "no Anu rose");
            anu.setNoAi(true);
            BlockPos set = hall.cell(2, 0, 3), own = hall.cell(2, -1, 3);
            level.setBlockAndUpdate(set, Blocks.COBBLESTONE.defaultBlockState());
            anu.guard().note(set);
            helper.assertTrue(anu.guard().placed(set) && !anu.guard().placed(own), "the hall's floor read as a fight block, or a set block did not");
            helper.assertTrue(anu.guard().count() == 1, "the fight blocks' count is off");
            anu.discard();
            helper.assertTrue(level.getBlockState(set).isAir(), "a fight block outlived the fight");
            helper.assertTrue(level.getBlockState(own).is(Blocks.SOUL_SOIL), "the hall's floor crumbled with the fight blocks");
            level.removeBlock(hall.altar(), false);
            helper.succeed();
        });
    }

    /** An altar at {@code at} (relative), facing south down the test's ground, and the hall read off it. */
    private static AnuHall altar(GameTestHelper helper, BlockPos at) {
        BlockPos abs = helper.absolutePos(at);
        helper.getLevel().setBlockAndUpdate(abs, AnuRegistry.WEIGHING_ALTAR.get().defaultBlockState()
                .setValue(WeighingAltarBlock.FACING, Direction.SOUTH));
        AnuHall hall = AnuHall.at(helper.getLevel(), abs);
        helper.assertTrue(hall != null, "no hall at the altar");
        return hall;
    }
}
