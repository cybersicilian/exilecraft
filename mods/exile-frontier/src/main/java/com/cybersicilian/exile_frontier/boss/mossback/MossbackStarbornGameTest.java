package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile.rules.boss.Tempered;
import com.cybersicilian.exile.rules.boss.Tempered.Lodestar;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Tempering;
import com.cybersicilian.exile_frontier.dissonance.SourSpread;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Mossback Engine returned Starborn (#3380), headless: a part broken off the returned form drops one Starborn
 * Plate, once however often the part regrows, and the form the world first met drops none; the Lodestar draws a
 * player the heart can see and leaves alone one with a pier between them, and only the returned form has it; the heart
 * plinth wakes the returned form once the Seal is broken and the Engine has been beaten, and the first form before.
 *
 * <p>No player is in the world near it, so it starts nothing of its own: each test drives the one thing it reads.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MossbackStarbornGameTest {
    private MossbackStarbornGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "mossback_starborn_plates")
    public static void brokenPartsDropPlatesOnce(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        MossbackEngineEntity[] engine = new MossbackEngineEntity[1];
        helper.startSequence()
                .thenExecute(() -> {
                    engine[0] = floor.engine();
                    engine[0].temper();
                    engine[0].wakeForTest();
                    helper.assertTrue(engine[0].form() == Tempered.Form.STARBORN, "tempered, it is not the Starborn form");
                    helper.assertTrue(MobLevels.levelOf(engine[0]).orElse(0) == Tempered.level(MossbackEngineEntity.HOME_ACT),
                            "it did not return at the Seal's level");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    engine[0].parts().shatter("leg_l2", false);
                    helper.assertTrue(floor.plates() == 1, "one leg off the Starborn form dropped " + floor.plates() + " plates");
                    MossbackRig.LIMBS.regrow(engine[0], engine[0].parts());
                    engine[0].parts().shatter("leg_l2", false);
                    helper.assertTrue(floor.plates() == 1, "a regrown leg paid a second plate");
                    engine[0].parts().shatter("leg_r3", false);
                    helper.assertTrue(floor.plates() == 2, "a second leg did not pay its own plate");
                    engine[0].discard();
                    floor.clearPlates();
                    engine[0] = floor.engine();
                    engine[0].wakeForTest();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(engine[0].form() == Tempered.Form.BASE, "an Engine nobody tempered is Starborn");
                    engine[0].parts().shatter("leg_l2", false);
                    helper.assertTrue(floor.plates() == 0, "the first form dropped a Starborn Plate");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "mossback_lodestar")
    public static void lodestarDrawsOnlyWhatItSees(GameTestHelper helper) {
        helper.assertTrue(Lodestar.TELL >= 20, "the Lodestar reads in " + Lodestar.TELL + " ticks");
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        BlockPos centre = floor.centre();
        // A pier: three wide and four high, six blocks north of the heart.
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 0; y < 4; y++) level.setBlock(centre.offset(dx, y, 6), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        MossbackEngineEntity[] engine = new MossbackEngineEntity[1];
        helper.startSequence()
                .thenExecute(() -> {
                    engine[0] = floor.engine();
                    MossbackLodestar first = engine[0].attacks().lodestar();
                    for (int i = 0; i < Lodestar.FIRST; i++) first.cool();
                    helper.assertFalse(first.ready(), "the form the world first met has a Lodestar");
                    engine[0].temper();
                    engine[0].wakeForTest();
                    helper.assertTrue(first.ready(), "returned Starborn and cooled, its Lodestar is not due");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    MossbackLodestar lodestar = engine[0].attacks().lodestar();
                    Player open = stand(helper, centre.offset(8, 0, 0));
                    Player behind = stand(helper, centre.offset(0, 0, 9));
                    Player far = stand(helper, centre.offset(-(int) Lodestar.REACH - 3, 0, 0));
                    helper.assertFalse(lodestar.sheltered(level, open), "open floor hid a player from the heart");
                    helper.assertTrue(lodestar.sheltered(level, behind), "a pier did not hide a player from the heart");
                    double drawn = lodestar.pull(level, open, false);
                    helper.assertTrue(Math.abs(drawn - Lodestar.PULL) < 1.0E-6, "seen in the open, drawn " + drawn);
                    helper.assertTrue(open.getDeltaMovement().x < 0.0 && Math.abs(open.getDeltaMovement().z) < 1.0E-6,
                            "the draw is not toward the heart: " + open.getDeltaMovement());
                    helper.assertTrue(lodestar.pull(level, behind, false) == 0.0, "the heart drew a player behind a pier");
                    helper.assertTrue(behind.getDeltaMovement().horizontalDistanceSqr() < 1.0E-9, "a sheltered player was moved");
                    helper.assertTrue(lodestar.pull(level, far, false) == 0.0, "the heart drew a player past its reach");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "mossback_starborn_shrine")
    public static void plinthWakesItStarbornAfterTheSeal(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        BlockPos plinthAt = floor.centre();
        FoundryData flags = FoundryData.get(level.getServer());
        boolean hadSeal = flags.hasFlag(SourSpread.SEAL_FLAG), hadKill = flags.hasFlag(MossbackEngineEntity.FLAG);
        TestEnd.then(helper, () -> {
            if (hadSeal) flags.setFlag(SourSpread.SEAL_FLAG);
            else flags.clearFlag(SourSpread.SEAL_FLAG);
            if (hadKill) flags.setFlag(MossbackEngineEntity.FLAG);
            else flags.clearFlag(MossbackEngineEntity.FLAG);
        });
        level.setBlock(plinthAt, MossbackRegistry.MOSSBACK_PLINTH.get().defaultBlockState()
                .setValue(MossbackPlinthBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        MossbackPlinthBlockEntity plinth = (MossbackPlinthBlockEntity) level.getBlockEntity(plinthAt);
        helper.assertTrue(plinth != null, "the plinth has no frame");
        helper.startSequence()
                .thenExecute(() -> {
                    flags.setFlag(SourSpread.SEAL_FLAG);
                    flags.clearFlag(MossbackEngineEntity.FLAG);
                    helper.assertFalse(plinth.returnsStarborn(level), "never beaten, it returns");
                    MossbackEngineEntity engine = plinth.wake(level);
                    helper.assertTrue(engine != null && !engine.tempered(), "the Seal broken but the Engine unbeaten, it woke Starborn");
                    engine.discard();
                    flags.setFlag(MossbackEngineEntity.FLAG);
                    flags.clearFlag(SourSpread.SEAL_FLAG);
                    // The Seal is also read from Commons' kill flags, which this test does not own.
                    if (!SourSpread.sealBroken(level)) {
                        helper.assertFalse(plinth.returnsStarborn(level), "the Seal holds and it returns");
                    }
                    flags.setFlag(SourSpread.SEAL_FLAG);
                    helper.assertTrue(plinth.returnsStarborn(level), "the Seal broken and the Engine beaten, it does not return");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    MossbackEngineEntity engine = plinth.wake(level);
                    helper.assertTrue(engine != null && engine.tempered(), "beaten and past the Seal, it woke in its first form");
                    helper.assertTrue(engine.getName().getString().contains("Starborn") || engine.getName().getString().contains("starborn"),
                            "its name does not say it returned: " + engine.getName().getString());
                })
                .thenSucceed();
    }

    /** A survival player standing on the floor of {@code at} (not in the world: the Engine does not see it). */
    private static Player stand(GameTestHelper helper, BlockPos at) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    /** A stone floor round the test's centre, its chunks held, cleared of Engines, plates and what the test built. */
    private record Floor(GameTestHelper helper, ServerLevel level, BlockPos centre, AABB around) {
        static final int RADIUS = 21;

        static Floor lay(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 2);
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // The runner cages every template in barriers and nothing clears what earlier tests built: open the air
            // over the floor, as MossbackShrineGameTest does.
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, 6, RADIUS))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(48.0);
            Floor floor = new Floor(helper, level, centre.immutable(), around);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(MossbackEngineEntity.class, around).forEach(Entity::discard);
                floor.clearPlates();
                for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, 6, RADIUS))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                hold.release();
            });
            return floor;
        }

        /** An Engine on the floor's centre, its arena centred there, asleep until the test wakes it. */
        MossbackEngineEntity engine() {
            MossbackEngineEntity engine = FrontierRegistries.MOSSBACK_ENGINE.get().create(level);
            helper.assertTrue(engine != null, "no Mossback Engine made");
            Vec3 at = Vec3.atBottomCenterOf(centre);
            engine.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            engine.setCentre(centre);
            level.addFreshEntity(engine);
            return engine;
        }

        /** Starborn Plates lying round the floor. */
        int plates() {
            int n = 0;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Tempering.STARBORN_PLATE.get()))) {
                n += drop.getItem().getCount();
            }
            return n;
        }

        void clearPlates() {
            level.getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Tempering.STARBORN_PLATE.get()))
                    .forEach(Entity::discard);
        }
    }
}
