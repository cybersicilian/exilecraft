package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Mossback shrine's slice (#2578), headless: the plinth heaps its mound with nobody near, and once fitted a crank
 * worked on it for {@link MossbackPlinthBlockEntity#CRANK} ticks wakes the Engine out of that mound, the plinth its
 * arena's centre; a tossed cog is its own projectile that bounces {@link MossbackCog#BOUNCES} times and stops at a wall;
 * the Gyre buries it for its laps and brings it up where it started; every new blow's tell is 20 ticks or more; a burrow
 * crushes a block placed in its lane and still reaches the pier; the Burn-off burrows to the plinth and docks beside it;
 * the vent cycle finds the shrine's eight grates; a blast in an awake shrine arena takes placed blocks but no shrine
 * stone; vines sprout on whoever stands dug in or on a pier top too long (#2653).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MossbackShrineGameTest {
    private MossbackShrineGameTest() {
    }

    /** The rung's least tell (05-mossback-engine.md § Attacks). */
    private static final int LEAST_TELL = 20;

    @GameTest(template = "empty", timeoutTicks = 20, batch = "mossback_tells")
    public static void tellsAreFair(GameTestHelper helper) {
        helper.assertTrue(MossbackCogToss.TELL >= LEAST_TELL, "the cog toss reads in " + MossbackCogToss.TELL + " ticks");
        helper.assertTrue(MossbackGyre.SPIN >= LEAST_TELL, "the gyre's spin is " + MossbackGyre.SPIN + " ticks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "mossback_plinth")
    public static void crankWakesItFromTheMound(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        BlockPos plinthAt = floor.centre();
        ServerLevel level = floor.level();
        level.setBlock(plinthAt, MossbackRegistry.MOSSBACK_PLINTH.get().defaultBlockState()
                .setValue(MossbackPlinthBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        MossbackPlinthBlockEntity plinth = (MossbackPlinthBlockEntity) level.getBlockEntity(plinthAt);
        helper.assertTrue(plinth != null, "the plinth has no frame");
        BlockPos home = plinth.home();
        // A block entity is ticked only inside the world border (LevelChunk.isTicking), and the runner's grid lies
        // outside Exile Wilderness's, which is on Frontier's dev runtime: the plinth never ticked, so it never heaped
        // its mound (2026-12-15). Out there the test ticks the plinth itself, once a tick, as the level would.
        helper.onEachTick(() -> {
            if (!level.getWorldBorder().isWithinBounds(plinthAt) && !plinth.isRemoved()) plinth.serverTick(level);
        });
        GameTestSequence run = helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(MossbackMound.stands(level, home), "the mound was never heaped: at its"
                        + " foot " + level.getBlockState(home) + ", the plinth inside the world border "
                        + level.getWorldBorder().isWithinBounds(plinthAt) + ", its chunk ticks blocks "
                        + level.shouldTickBlocksAt(ChunkPos.asLong(plinthAt)) + ", an Engine awake " + plinth.awake(level)
                        + ", players within 30 blocks " + level.players().stream()
                                .filter(p -> !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(plinthAt)) < 900.0)
                                .map(p -> p.getScoreboardName() + " at " + p.blockPosition()).toList()))
                .thenExecute(() -> {
                    helper.assertTrue(plinth.awake(level) == null, "an Engine woke unbidden");
                    plinth.fitAll();
                });
        for (int i = 0; i <= MossbackPlinthBlockEntity.CRANK / 4; i++) {
            run = run.thenExecute(() -> plinth.turn(level, level.getGameTime())).thenIdle(4);
        }
        run.thenExecute(() -> {
            MossbackEngineEntity engine = plinth.awake(level);
            helper.assertTrue(engine != null, "the crank woke nothing");
            helper.assertFalse(MossbackMound.stands(level, home), "it woke and left its mound standing");
            helper.assertTrue(engine.blockPosition().closerThan(home, 2.0), "it woke away from its mound");
            helper.assertTrue(engine.nearCentre(Vec3.atBottomCenterOf(plinthAt), 0.5), "its arena is not the plinth's");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_cog")
    public static void cogBouncesToTheWall(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        BlockPos wall = floor.centre().offset(0, 0, 18);
        for (int dx = -2; dx <= 2; dx++) {
            for (int y = 0; y < 3; y++) level.setBlock(wall.offset(dx, y, 0), Blocks.TUFF_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        // A cog flicked 0.6 up comes down 8.1 blocks on and each hop after carries it 6.9 (MossbackCog's SPEED, HOP and
        // GRAVITY), so its second bounce is 15 blocks from the flick. Flicked from the scoop of an Engine on the centre
        // (3.5 out) that is half a block past this wall's face: it met the wall on its second hop, after one bounce, on
        // every run (2026-12-15). Here it leaves from over the centre, with two blocks to spare before the wall. In the
        // shrine the same toss from the centre bounces twice and stops at the arena's edge, 19 out.
        Vec3 from = Vec3.atBottomCenterOf(floor.centre()).add(0.0, 0.6, 0.5);
        MossbackCog cog = MossbackCog.flick(level, engine, from, new Vec3(0.0, 0.0, 1.0));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(cog.bounces() >= MossbackCog.BOUNCES,
                        "it bounced " + cog.bounces() + " times (" + (cog.isRemoved() ? "stopped" : "still going") + " "
                                + (cog.getZ() - from.z) + " blocks from the flick, the wall " + (wall.getZ() - from.z) + ")"))
                .thenWaitUntil(() -> helper.assertTrue(cog.isRemoved(), "it never stopped"))
                .thenExecute(() -> helper.assertTrue(cog.getZ() < wall.getZ(), "it went through the wall"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "mossback_gyre")
    public static void gyreLapsUnderTheFloor(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        engine.moveTo(engine.getX() + 10.0, engine.getY(), engine.getZ(), 0.0F, 0.0F);
        helper.startSequence()
                .thenExecute(() -> {
                    engine.wakeForTest();
                    engine.thrownGearForTest();
                    engine.attacks().gyre().start(level);
                })
                .thenWaitUntil(() -> helper.assertTrue(engine.attacks().gyre().buried(), "it never dug in"))
                .thenExecute(() -> helper.assertTrue(engine.isInvulnerableTo(engine.damageSources().generic()),
                        "under the floor, it can be hurt"))
                .thenWaitUntil(() -> helper.assertFalse(engine.attacks().gyre().running(), "it never came up"))
                .thenExecute(() -> {
                    Vec3 c = Vec3.atBottomCenterOf(floor.centre());
                    double r = Math.hypot(engine.getX() - c.x, engine.getZ() - c.z);
                    helper.assertTrue(Math.abs(r - MossbackGyre.RADIUS) < 1.0, "it came up " + r + " from the centre");
                    helper.assertTrue(engine.getX() > c.x + MossbackGyre.RADIUS - 1.0, "it came up away from where it started");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_crush")
    public static void burrowCrushesPlacedBlocks(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        BlockPos placed = floor.centre().offset(0, 0, 4), pier = floor.centre().offset(0, 0, 8);
        level.setBlock(placed, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 0; y < 3; y++) level.setBlock(pier.offset(dx, y, 0), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        engine.guard().notePlaced(placed);
        helper.startSequence()
                .thenExecute(() -> {
                    engine.wakeForTest();
                    engine.burrow().startAhead(level, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(engine.burrow().flipped(), "the placed block stopped it short of the pier"))
                .thenExecute(() -> helper.assertTrue(level.getBlockState(placed).isAir(), "the placed block still stands"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "mossback_burnoff")
    public static void burnOffBurrowsToThePlinth(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        engine.moveTo(engine.getX() + 12.0, engine.getY(), engine.getZ(), 0.0F, 0.0F);
        helper.startSequence()
                .thenExecute(() -> {
                    engine.wakeForTest();
                    engine.attacks().burnOff(level);
                })
                .thenWaitUntil(() -> helper.assertTrue(engine.burrow().buried(), "it never dug in"))
                .thenWaitUntil(() -> helper.assertTrue(engine.attacks().docking(), "it never docked"))
                .thenExecute(() -> {
                    Vec3 c = Vec3.atBottomCenterOf(floor.centre());
                    double d = Math.hypot(engine.getX() - c.x, engine.getZ() - c.z);
                    helper.assertTrue(Math.abs(d - MossbackAttacks.DOCK_OFF) < 0.5, "it docked " + d + " from the plinth");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "mossback_vents")
    public static void ventsAreTheGrates(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + 45 * k);
            int x = (int) Math.floor(MossbackVents.RING * Math.cos(a)), z = (int) Math.floor(MossbackVents.RING * Math.sin(a));
            for (int i = 0; i < 2; i++) {
                for (int j = 0; j < 2; j++) {
                    level.setBlock(floor.centre().offset(x + i, -1, z + j), Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        int found = engine.attacks().vents().find(level).size();
        helper.assertTrue(found == 8, "found " + found + " vents, not 8");
        engine.attacks().vents().start(level);
        helper.assertTrue(engine.attacks().vents().running(), "the cycle never started");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "mossback_blast")
    public static void blastSparesTheShrine(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        BlockPos stone = floor.centre().offset(6, 0, 0), placed = floor.centre().offset(6, 0, 2);
        level.setBlock(stone, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(placed, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        engine.fromShrine(floor.centre());
        engine.wakeForTest();
        engine.guard().notePlaced(placed);
        Vec3 at = Vec3.atCenterOf(floor.centre().offset(6, 0, 1));
        level.explode(null, at.x, at.y, at.z, 3.0F, Level.ExplosionInteraction.TNT);
        helper.assertTrue(level.getBlockState(stone).is(Blocks.STONE_BRICKS), "the blast broke shrine stone");
        helper.assertTrue(level.getBlockState(floor.centre().offset(6, -1, 1)).is(Blocks.STONE), "the blast broke the floor");
        helper.assertTrue(level.getBlockState(placed).isAir(), "the placed block outlived the blast");
        helper.assertFalse(engine.guard().placed(placed), "the blown block is still noted as placed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "mossback_dug_in")
    public static void vinesFindTheDugIn(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        BlockPos hole = floor.centre().offset(6, -MossbackLinger.DEPTH, 0);
        // The hole is dug whole: the floor block and the block under it, whatever the ground there is.
        level.setBlock(hole.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(hole, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(hole.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        TestEnd.then(helper, () -> level.setBlock(hole.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        engine.fromShrine(floor.centre());
        engine.wakeForTest();
        Player player = stand(helper, hole);
        helper.assertTrue(lingers(level, engine, player, MossbackLinger.DUG_IN), "no vines in " + MossbackLinger.DUG_IN + " ticks dug in");
        helper.assertTrue(sprout(level, hole), "no sprout at the bottom of the hole");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "mossback_pier_top")
    public static void vinesFindThePierTop(GameTestHelper helper) {
        Floor floor = Floor.lay(helper);
        ServerLevel level = floor.level();
        MossbackEngineEntity engine = floor.engine();
        BlockPos pier = floor.centre().offset(8, 0, 8);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 0; y < 3; y++) level.setBlock(pier.offset(dx, y, dz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        engine.fromShrine(floor.centre());
        engine.wakeForTest();
        Player floorPlayer = stand(helper, floor.centre().offset(-6, 0, 0));
        helper.assertFalse(lingers(level, engine, floorPlayer, MossbackLinger.PIER_TOP), "vines found a player on the floor");
        BlockPos top = pier.above(3);
        Player player = stand(helper, top);
        helper.assertTrue(lingers(level, engine, player, MossbackLinger.PIER_TOP), "no vines in " + MossbackLinger.PIER_TOP + " ticks on the pier");
        helper.assertTrue(sprout(level, top) && sprout(level, top.east()), "the pier top did not sprout under and round the player");
        helper.succeed();
    }

    /** A survival player standing on the floor of {@code at}. */
    private static Player stand(GameTestHelper helper, BlockPos at) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    /** Steps {@code player}'s standing {@code ticks} times: true only if vines sprouted on the last step, not before. */
    private static boolean lingers(ServerLevel level, MossbackEngineEntity engine, Player player, int ticks) {
        for (int i = 1; i < ticks; i++) {
            if (engine.guard().linger().step(level, player)) return false;
        }
        return engine.guard().linger().step(level, player);
    }

    private static boolean sprout(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof CogvineBlock && state.getValue(CogvineBlock.STAGE) == CogvineBlock.Stage.SPROUT;
    }

    /** A stone floor 21 blocks round the test's centre, its chunks held, an Engine (asleep) on it. */
    private record Floor(GameTestHelper helper, ServerLevel level, BlockPos centre, AABB around) {
        static final int RADIUS = 21;

        static Floor lay(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 2);
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // The runner cages every template in barriers (walls a block out, a roof at the centre's own height), this
            // test's and its neighbours' six blocks off, and nothing clears them or what earlier tests built. On this
            // floor they stood in the cog's lane and where the mound is heaped, so the air over the floor is opened.
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, 0, -RADIUS), centre.offset(RADIUS, 6, RADIUS))) {
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            Vec3 at = Vec3.atBottomCenterOf(centre);
            AABB around = new AABB(at, at).inflate(48.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(MossbackEngineEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(MossbackCog.class, around).forEach(Entity::discard);
                for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -1, -RADIUS), centre.offset(RADIUS, 4, RADIUS))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                hold.release();
            });
            return new Floor(helper, level, centre.immutable(), around);
        }

        /** An Engine on the floor's centre, its arena centred there, asleep until the test wakes it. */
        MossbackEngineEntity engine() {
            MossbackEngineEntity engine = FrontierRegistries.MOSSBACK_ENGINE.get().create(level);
            helper.assertTrue(engine != null, "no Mossback Engine made");
            Vec3 at = Vec3.atBottomCenterOf(centre);
            engine.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            engine.setCentre(centre);
            level.addFreshEntity(engine);
            List<MossbackEngineEntity> all = level.getEntitiesOfClass(MossbackEngineEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Mossback Engine, found " + all.size());
            return engine;
        }
    }
}
