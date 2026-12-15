package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Dread Queen's verb and its edges (docs/bosses/29-dread-queen.md; #3113): an unseating frees Knighted and
 * staggers her; a hand on a struck standard's cloth takes the colours for good; a block set in a horse's lane throws
 * it, and the hall's own stone does not; the Review reckons each rider down as 100 ticks of her helpless; and the Hall
 * of Standards' plan keeps its seat, track, pillars and stable doors where the fight needs them. Each test lays a
 * stone floor 51 across and takes it up again after.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DreadQueenGameTest {
    private static final int FLOOR = 25;

    private DreadQueenGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "queen_knighted")
    public static void anUnseatingFreesKnightedAndStaggersHer(GameTestHelper helper) {
        Hall hall = Hall.open(helper);
        TestPlayer[] p = new TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hall.queen().courts().riders().size() == 4, "her four riders never came out"))
                .thenExecute(() -> {
                    DreadQueenEntity queen = hall.queen();
                    Vec3 ring = queen.position().add(Vec3.directionFromRotation(0.0F, queen.getYRot())
                            .scale(DreadQueenFinisher.RING_FORWARD));
                    p[0] = TestPlayers.spawn(helper, ring, "queen_knighted");
                    p[0].setHealth(p[0].getMaxHealth() * 0.2F);
                    helper.assertTrue(queen.finisher().mark(helper.getLevel(), p[0]), "a spent player wasn't marked");
                })
                .thenIdle(BossFinisher.Rung.MID.tell + 3)
                .thenExecute(() -> {
                    helper.assertTrue(hall.queen().finisher().held() == p[0], "she never took the player up on her sword");
                    helper.assertTrue(hall.queen().commanding(), "no standard flies");
                    hall.queen().courts().ridersOf(0).get(0).unseat();
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    DreadQueenEntity queen = hall.queen();
                    helper.assertTrue(queen.finisher().held() == null, "a rider was unseated, yet she still holds the player");
                    helper.assertTrue(p[0].isAlive(), "the freed player died");
                    helper.assertTrue(queen.staggered(), "a standard was struck, yet she did not stagger");
                    helper.assertTrue(queen.courts().cloth(0) != null, "the struck standard's cloth does not lie");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "queen_colours")
    public static void aHandOnTheClothTakesTheColours(GameTestHelper helper) {
        Hall hall = Hall.open(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hall.queen().courts().riders().size() == 4, "her four riders never came out"))
                .thenExecute(() -> {
                    DreadRiderEntity rider = hall.queen().courts().ridersOf(1).get(0);
                    rider.unseat();
                    Vec3 cloth = hall.queen().courts().cloth(1);
                    helper.assertTrue(cloth != null, "the struck standard's cloth does not lie");
                    TestPlayers.spawn(helper, cloth, "queen_colours");
                })
                .thenIdle(DreadCourts.TAKE + 4)
                .thenExecute(() -> {
                    DreadCourts courts = hall.queen().courts();
                    helper.assertTrue(courts.taken(1), "a player stood at the cloth " + DreadCourts.TAKE + " ticks and the colours lie yet");
                    helper.assertTrue(courts.cloth(1) == null, "taken colours still lie on the floor");
                })
                .thenIdle(DreadRiderEntity.UNSEATED_SOLO + 20)
                .thenExecute(() -> {
                    for (DreadRiderEntity r : hall.queen().courts().ridersOf(1)) {
                        helper.assertFalse(r.isAlive() && r.mounted(), "a rider remounted under colours that were taken");
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "queen_lever")
    public static void aSetBlockThrowsTheHorseAndStoneOnlyStopsIt(GameTestHelper helper) {
        Hall hall = Hall.open(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hall.queen().courts().riders().size() == 4, "her four riders never came out"))
                .thenExecute(() -> {
                    // court 0 meets the hall's own stone, court 2 a block a player set: each four blocks down its lane
                    hall.send(hall.queen().courts().ridersOf(0).get(0), false);
                    hall.send(hall.queen().courts().ridersOf(2).get(0), true);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    DreadCourts courts = hall.queen().courts();
                    DreadRiderEntity stone = courts.ridersOf(0).get(0), lever = courts.ridersOf(2).get(0);
                    helper.assertTrue(stone.mounted(), "the hall's stone threw a rider: only a set block is the lever");
                    helper.assertFalse(stone.charging(), "a horse rode on through stone");
                    helper.assertFalse(lever.mounted(), "a block set in its lane did not throw the horse");
                    helper.assertTrue(hall.queen().staggered(), "the lever struck a standard, yet she did not stagger");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "queen_review")
    public static void theReviewReckonsEachRiderDown(GameTestHelper helper) {
        Hall hall = Hall.open(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hall.queen().courts().riders().size() == 4, "her four riders never came out"))
                .thenExecute(() -> {
                    hall.queen().review().begin(helper.getLevel());
                    helper.assertTrue(hall.queen().courts().riders().size() == 5, "the Review's fifth, white standard never flew");
                })
                .thenIdle(DreadReview.FILE + 10)
                .thenExecute(() -> {
                    List<DreadRiderEntity> file = hall.queen().courts().riders();
                    file.get(0).unseat();
                    file.get(1).unseat();
                    helper.assertFalse(hall.queen().staggered(), "she staggered inside the Review: its reckoning comes after");
                })
                .thenWaitUntil(() -> helper.assertFalse(hall.queen().review().running(), "the drum never stopped"))
                .thenExecute(() -> {
                    int ticks = hall.queen().staggerTicks();
                    helper.assertTrue(ticks > DreadReview.HELPLESS && ticks <= 2 * DreadReview.HELPLESS,
                            "two riders down in the Review, " + ticks + " ticks of her helpless");
                    helper.assertTrue(hall.queen().courts().ridersOf(DreadCourts.WHITE).isEmpty(), "the white rider stayed after the drum");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "queen_hall")
    public static void theHallStandsAsPlanned(GameTestHelper helper) {
        helper.assertTrue(HallOfStandards.at(0, 0, 0).is(Blocks.CHISELED_DEEPSLATE), "no seat in the middle of the dais");
        helper.assertTrue(HallOfStandards.at(0, 1, 0).isAir(), "the empty throne's seat is filled");
        for (int a = 0; a < 360; a += 5) { // the track is clear all the way round, floor to rider's head
            int x = (int) Math.round(Math.cos(Math.toRadians(a)) * DreadQueenEntity.TRACK);
            int z = (int) Math.round(Math.sin(Math.toRadians(a)) * DreadQueenEntity.TRACK);
            for (int y = 0; y <= 4; y++) {
                helper.assertTrue(HallOfStandards.at(x, y, z).isAir(), "the track is blocked at " + x + " " + y + " " + z);
            }
            helper.assertFalse(HallOfStandards.at(x, -1, z).isAir(), "the track has no floor at " + x + " " + z);
        }
        for (int[] p : HallOfStandards.PILLARS) {
            helper.assertFalse(HallOfStandards.at(p[0], 2, p[1]).isAir(), "no pillar at " + p[0] + " " + p[1]);
        }
        for (double door : DreadCourts.DOORS) { // each stable door stands open from the riders' start out through the wall
            for (double r = DreadCourts.DOOR; r <= 30.0; r += 1.0) {
                int x = (int) Math.round(Math.cos(door) * r), z = (int) Math.round(Math.sin(door) * r);
                BlockState at = HallOfStandards.at(x, 1, z);
                helper.assertTrue(at != null && at.isAir(), "a stable door is shut " + r + " out on bearing " + door);
            }
        }
        BlockState chest = HallOfStandards.at(HallOfStandards.CHEST.getX(), HallOfStandards.CHEST.getY(), HallOfStandards.CHEST.getZ());
        helper.assertTrue(chest != null && chest.is(Blocks.CHEST), "no chest in the treasury");
        helper.succeed();
    }

    private record Hall(GameTestHelper helper, ServerLevel level, AABB around, BlockPos floor) {
        static Hall open(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos floor = helper.absolutePos(new BlockPos(1, 2, 1));
            Vec3 at = Vec3.atBottomCenterOf(floor);
            AABB around = new AABB(at, at).inflate(48.0);
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(floor), 3);
            for (int dx = -FLOOR; dx <= FLOOR; dx++) {
                for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                    level.setBlock(floor.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    // The runner's barrier cages (this test's, and those of tests run before it: the grid is never
                    // cleared) are roofed at the riders' feet, and a horse pulls up at any block that isn't a set one:
                    // a rider sent down its lane stopped at a leftover roof before it reached the lever.
                    for (int y = 0; y <= 3; y++) {
                        BlockPos over = floor.offset(dx, y, dz);
                        if (!level.getBlockState(over).isAir()) level.setBlock(over, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            DreadQueenEntity queen = FrontierRegistries.DREAD_QUEEN.get().create(level);
            helper.assertTrue(queen != null, "no Dread Queen made");
            queen.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            queen.setCentre(floor);
            level.addFreshEntity(queen);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(DreadQueenEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(DreadRiderEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(Mob.class, around, m -> DreadCourts.ours(m) || DreadThralls.ours(m)).forEach(Entity::discard);
                for (int dx = -FLOOR; dx <= FLOOR; dx++) {
                    for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                        for (int y = -1; y <= 2; y++) level.setBlock(floor.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                hold.release();
            });
            return new Hall(helper, level, around, floor);
        }

        DreadQueenEntity queen() {
            List<DreadQueenEntity> all = level.getEntitiesOfClass(DreadQueenEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Dread Queen, found " + all.size());
            return all.get(0);
        }

        /**
         * Sends {@code rider} down a lane toward the hall's centre with a stone block four blocks along it: one the
         * queen was told a player set ({@code lever}), or one that is simply there.
         */
        void send(DreadRiderEntity rider, boolean lever) {
            Vec3 from = rider.position();
            Vec3 in = Vec3.atBottomCenterOf(floor).subtract(from);
            Vec3 dir = new Vec3(in.x, 0.0, in.z).normalize();
            BlockPos block = BlockPos.containing(from.add(dir.scale(4.0)).add(0.0, 0.2, 0.0));
            level.setBlock(block, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            if (lever) queen().placed(block);
            rider.charge(new GroundLane(from, from.add(dir.scale(12.0)), DreadRiderEntity.LANE_HALF,
                    DreadQueenRig.fx(DreadQueenRig.P_DUST)), 2);
        }
    }
}
