package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.foundry.ColdRoom;
import com.cybersicilian.exile_frontier.foundry.PodLog;
import com.cybersicilian.exile_frontier.foundry.WakeLogText;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Archon's rules against mock players (docs/bosses/22-archon.md § GameTests; #3454): the put-back and the broken
 * pattern, the two-tells rule and the put-back's grace, home-and-heal, placed blocks at zero, Iteration One, phase 4
 * only when Dissonant, the Hollow retake, the lanes a vent mask names, and the Pod Log's last entry. He is put on the
 * test's floor, outside the Cold Room, where the spot he wakes on stands for the plinth. The plan's 10,000-tick
 * soak is not here: a GameTest that long would hold the batch for minutes, so the scheduler's rule is tested on
 * its own.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchonRulesGameTest {
    private ArchonRulesGameTest() {
    }

    private static ArchonEntity archon(GameTestHelper helper) {
        ArchonEntity archon = helper.spawn(FrontierRegistries.ARCHON.get(), new BlockPos(1, 2, 1));
        TestEnd.then(helper, archon::discard);
        return archon;
    }

    private static TestPlayer player(GameTestHelper helper, int x, int z, String name) {
        return TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, 2, z))), name);
    }

    private static void breakPattern(GameTestHelper helper, TestPlayer of) {
        ServerLevel level = helper.getLevel();
        List<ArchonPattern> casts = level.getEntitiesOfClass(ArchonPattern.class, of.getBoundingBox().inflate(0.5),
                p -> of.getUUID().equals(p.owner()));
        helper.assertTrue(casts.size() == 1, "the player's pattern stands where they stood, found " + casts.size());
        casts.get(0).hurt(level.damageSources().playerAttack(of), 2.0F);
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "archon_rules")
    public static void zeroPutsAPlayerBackUnlessTheyBrokeTheirPattern(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchonEntity archon = archon(helper);
        TestPlayer kept = player(helper, 3, 1, "archon_kept");
        TestPlayer broke = player(helper, 1, 3, "archon_broke");
        helper.runAfterDelay(2, () -> {
            Vec3 keptAt = kept.position();
            float whole = kept.getHealth();
            archon.patterns().take(level, false);
            helper.assertTrue(archon.patterns().holds(kept.getUUID()) && archon.patterns().holds(broke.getUUID()),
                    "the Take leaves a pattern of each player in the room");
            breakPattern(helper, broke);
            archon.patterns().tick(level);
            helper.assertTrue(!archon.patterns().holds(broke.getUUID()), "one hit breaks a player's pattern");
            kept.moveTo(keptAt.x + 2.0, keptAt.y, keptAt.z + 1.0, 90.0F, 0.0F);
            kept.setHealth(whole - 6.0F);
            Vec3 brokeAt = broke.position().add(1.0, 0.0, 1.0);
            broke.moveTo(brokeAt.x, brokeAt.y, brokeAt.z, 0.0F, 0.0F);
            archon.patterns().putBack(level);
            helper.assertTrue(kept.position().distanceTo(keptAt) <= ArchonPatterns.CLEAR + 0.01,
                    "the unbroken pattern puts its player back where they stood, was " + kept.position());
            helper.assertTrue(kept.getHealth() >= whole - 0.01F, "with the health they had, was " + kept.getHealth());
            helper.assertTrue(broke.position().distanceTo(brokeAt) < 0.01, "a player who broke theirs stays where they are");
            helper.assertTrue(!archon.patterns().holds(kept.getUUID()), "and the pattern shatters");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "archon_rules")
    public static void noPlayerTakesThreeTellsInTwentyTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchonEntity archon = archon(helper);
        TestPlayer p = player(helper, 3, 3, "archon_tells");
        ArchonAttacks attacks = archon.attacks();
        helper.runAfterDelay(2, () -> {
            p.invulnerableTime = 0;
            helper.assertTrue(attacks.hit(level, p, ArchonAttacks.Blow.VENT, 0.01F, true, null, 0.0), "a first tell lands");
        });
        helper.runAfterDelay(7, () -> {
            p.invulnerableTime = 0;
            helper.assertTrue(attacks.hit(level, p, ArchonAttacks.Blow.STROKE, 0.01F, true, null, 0.0), "and a second, 5 ticks on");
        });
        helper.runAfterDelay(12, () -> {
            p.invulnerableTime = 0;
            helper.assertTrue(!attacks.hit(level, p, ArchonAttacks.Blow.STAR, 0.01F, true, null, 0.0),
                    "a third tell inside 20 ticks of both does not land");
            helper.assertTrue(attacks.hit(level, p, ArchonAttacks.Blow.FROST, 0.01F, false, null, 0.0),
                    "what burns or chills on is not a tell, and does");
        });
        helper.runAfterDelay(30, () -> {
            p.invulnerableTime = 0;
            helper.assertTrue(attacks.hit(level, p, ArchonAttacks.Blow.STAR, 0.01F, true, null, 0.0),
                    "once the first is 20 ticks old a tell lands again");
            attacks.putBack(p);
            p.invulnerableTime = 0;
            helper.assertTrue(!attacks.hit(level, p, ArchonAttacks.Blow.FROST, 0.01F, false, null, 0.0),
                    "after a put-back nothing of his lands");
        });
        helper.runAfterDelay(30 + ArchonAttacks.GRACE + 2, () -> {
            p.invulnerableTime = 0;
            helper.assertTrue(attacks.hit(level, p, ArchonAttacks.Blow.FROST, 0.01F, false, null, 0.0), "for 20 ticks, no more");
            helper.succeed();
        });
    }

    /**
     * In a batch of its own: a batch's tests run at once, six blocks apart, and his room is everyone within 32 blocks,
     * so the other rules' players stood in it and his 200 empty ticks started late or never.
     */
    @GameTest(template = "empty", timeoutTicks = 320, batch = "archon_home")
    public static void withNobodyInTheRoomHeGoesHomeAndHeals(GameTestHelper helper) {
        // He stands a block east and south of the template, whose chunk is the only one the runner keeps ticking: on
        // a plot at a chunk's last column or row he never ticked, and so never counted the empty room (2026-12-15).
        ChunkHold.around(helper.getLevel(), new ChunkPos(helper.absolutePos(new BlockPos(1, 2, 1))), 1).untilEnd(helper);
        ArchonEntity archon = archon(helper);
        helper.runAfterDelay(5, () -> archon.setHealth(archon.getMaxHealth() * 0.9F));
        helper.runAfterDelay(ArchonAttacks.EMPTY - 20, () ->
                helper.assertTrue(!archon.attacks().atHome(), "under 200 empty ticks he has not gone home"));
        helper.runAfterDelay(ArchonAttacks.EMPTY + 70, () -> {
            helper.assertTrue(archon.attacks().atHome(), "with nobody in the room for 200 ticks he is home: he ticked "
                    + archon.tickCount + " times, revealing " + archon.revealing() + ", his chunk ticks entities "
                    + helper.getLevel().isPositionEntityTicking(archon.blockPosition()) + ", in his room "
                    + archon.players().stream().map(q -> q.getScoreboardName() + " " + q.getClass().getSimpleName()
                            + " at " + q.blockPosition()).toList() + ", the test stands at "
                    + helper.absolutePos(BlockPos.ZERO));
            helper.assertTrue(archon.getHealth() > archon.getMaxHealth() * 0.9F, "and healing, at " + archon.getHealth());
            helper.assertTrue(archon.count() == 0 || archon.toZero() < 0, "and the Count has started over");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "archon_rules")
    public static void placedBlocksBreakAtZero(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchonEntity archon = archon(helper);
        TestPlayer p = player(helper, 3, 3, "archon_builder");
        BlockPos mine = helper.absolutePos(new BlockPos(3, 2, 1)), old = helper.absolutePos(new BlockPos(1, 2, 3));
        helper.runAfterDelay(2, () -> {
            archon.centre(); // the spot he stands on is the plinth from now
            level.setBlockAndUpdate(old, Blocks.COBBLESTONE.defaultBlockState()); // nobody placed this one
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, mine);
            level.setBlockAndUpdate(mine, Blocks.COBBLESTONE.defaultBlockState());
            NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(before, Blocks.STONE.defaultBlockState(), p));
            archon.attacks().zero(level);
            helper.assertTrue(level.getBlockState(mine).isAir(), "a block a player placed in his room breaks at the Count's zero");
            helper.assertTrue(level.getBlockState(old).is(Blocks.COBBLESTONE), "a block nobody placed does not");
            level.setBlockAndUpdate(old, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 220, batch = "archon_rules")
    public static void iterationOneIsUntouchableAndClearsTheRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchonEntity archon = archon(helper);
        TestPlayer p = player(helper, 3, 3, "archon_iteration");
        helper.runAfterDelay(2, () -> {
            archon.patterns().take(level, false);
            archon.setHealth(archon.getMaxHealth() * 0.25F);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(archon.phase() == 3, "under 30% he is in phase 3, was " + archon.phase());
            helper.assertTrue(!archon.patterns().holds(p.getUUID()), "every pattern shatters without putting anyone back");
            helper.assertTrue(archon.ventMask() == 0, "and no lane is venting");
            helper.assertTrue(archon.shelled(), "he still wears the shell while the cradle has him");
            float before = archon.getHealth();
            archon.hurt(level.damageSources().generic(), 50.0F);
            helper.assertTrue(archon.getHealth() == before, "nothing lands on him through Iteration One");
        });
        helper.runAfterDelay(8 + ArchonRig.ITERATION_TICKS + 10, () -> {
            helper.assertTrue(!archon.shelled(), "140 ticks on he has stepped out without the shell");
            float before = archon.getHealth();
            archon.invulnerableTime = 0;
            archon.hurt(level.damageSources().generic(), 50.0F);
            helper.assertTrue(archon.getHealth() < before, "and can be hurt again");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "archon_dissonant")
    public static void overAgainStartsOnlyWhenDissonant(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        ArchonEntity archon = archon(helper);
        helper.runAfterDelay(2, () -> archon.setHealth(archon.getMaxHealth() * 0.10F));
        helper.runAfterDelay(12, () -> {
            if (Resonance.dissonant(server)) return; // a Dissonant test world: only the second half applies
            helper.assertTrue(archon.phase() == 3, "at 10% in a Standard world he stays in phase 3, was " + archon.phase());
            helper.assertTrue(Resonance.set(server, Resonance.Mode.DISSONANT), "Dissonant could not be set");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(archon.phase() == 4, "in Dissonant, under 12%, Over Again begins: phase " + archon.phase());
            helper.succeed();
        });
    }

    /**
     * The retake is made by his own AI step ({@code ArchonPatterns.tick}), so he must be ticking: he stands a block
     * east and south of the template, on a plot at a chunk's last column or row the next chunk, which the runner does
     * not keep ticking (as {@link #withNobodyInTheRoomHeGoesHomeAndHeals}). The broken pattern then stayed broken and
     * its mark read null (rerun pass 5). The chunks round him are held, and the steps begin once he has ticked. Each
     * step keeps the first failure, so a later step's message never stands in for it.
     */
    @GameTest(template = "empty", timeoutTicks = 240, batch = "archon_hollow")
    public static void hollowTakesABrokenPatternAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        ChunkHold.around(level, new ChunkPos(helper.absolutePos(new BlockPos(1, 2, 1))), 1).untilEnd(helper);
        ArchonEntity archon = archon(helper);
        TestPlayer p = player(helper, 3, 3, "archon_retaken");
        Vec3[] moved = new Vec3[1];
        String[] first = new String[1];
        java.util.function.Supplier<String> state = () -> " [the world is " + Resonance.mode(server) + "; he ticked "
                + archon.tickCount + " times, his chunk ticks entities " + level.isPositionEntityTicking(archon.blockPosition())
                + ", revealing " + archon.revealing() + ", at home " + archon.attacks().atHome() + ", phase " + archon.phase()
                + ", count " + archon.count() + ", to zero " + archon.toZero() + "; the player at " + p.position() + ", alive "
                + p.isAlive() + ", creative " + p.isCreative() + ", in his room " + archon.players().contains(p) + "; "
                + archon.patterns().stateOf(p.getUUID(), level.getGameTime()) + "]";
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(archon.tickCount >= 2 && level.isPositionEntityTicking(archon.blockPosition())
                        && archon.players().contains(p), "he does not tick with the player in his room yet" + state.get()))
                .thenExecute(keeping(first, () -> {
                    archon.countForTest(ArchonRig.TAKE_AT);
                    archon.patterns().take(level, false);
                    breakPattern(helper, p);
                }))
                .thenIdle(ArchonPatterns.RETAKE + 10)
                .thenExecute(keeping(first, () -> {
                    helper.assertTrue(Resonance.hollow(server) || archon.patterns().markOf(p.getUUID()) == null,
                            "outside Hollow a broken pattern stays broken" + state.get());
                    helper.assertTrue(Resonance.set(server, Resonance.Mode.HOLLOW), "Hollow could not be set");
                    archon.countForTest(ArchonRig.TAKE_AT);
                    archon.patterns().take(level, false);
                    breakPattern(helper, p);
                    moved[0] = p.position().add(1.0, 0.0, -1.0);
                    p.moveTo(moved[0].x, moved[0].y, moved[0].z, 0.0F, 0.0F);
                }))
                .thenIdle(ArchonPatterns.RETAKE + 10)
                .thenExecute(keeping(first, () -> {
                    Vec3 mark = archon.patterns().markOf(p.getUUID());
                    helper.assertTrue(mark != null && mark.distanceTo(moved[0]) < 0.5,
                            "in Hollow, 40 ticks after the break, a fresh Take marks where the player then stands: " + mark
                                    + ", the player was moved to " + moved[0] + state.get());
                }))
                .thenSucceed();
    }

    /**
     * A step that keeps the test's first failure: a failed step fails the test but the sequence runs on, and the
     * message reported is the last one thrown, so every later step throws the first again instead of its own.
     */
    private static Runnable keeping(String[] first, Runnable step) {
        return () -> {
            if (first[0] != null) throw new net.minecraft.gametest.framework.GameTestAssertException(first[0]);
            try {
                step.run();
            } catch (net.minecraft.gametest.framework.GameTestAssertException e) {
                first[0] = e.getMessage();
                throw e;
            }
        };
    }

    @GameTest(template = "empty", batch = "archon_rules")
    public static void aVentMaskNamesItsLanes(GameTestHelper helper) {
        helper.assertTrue(ArchonEntity.ventPlaces(0).isEmpty(), "no bit, no lane");
        helper.assertTrue(ArchonEntity.ventPlaces(1 | 1 << 4 | 1 << 11).equals(List.of(0, 4, 11)), "bit i is the pod at place i");
        Vec3 c = new Vec3(10.0, 64.0, -30.0);
        for (int place : new int[] {0, 3, 7}) {
            List<Vec3> edges = ArchonEntity.laneEdges(c, place, 1.5);
            helper.assertTrue(!edges.isEmpty(), "a lane has edges to draw");
            for (Vec3 at : edges) {
                double dx = at.x - c.x, dz = at.z - c.z, r = Math.sqrt(dx * dx + dz * dz);
                helper.assertTrue(r >= ColdRoom.LANE_FROM - 0.01 && r <= Math.hypot(ColdRoom.R, ColdRoom.LANE_HALF) + 0.01,
                        "an edge spot lies between the plinth's lip and the wall, at " + r);
                double[] u = ColdRoom.toward(place);
                double off = Math.abs(dx * -u[1] + dz * u[0]);
                helper.assertTrue(Math.abs(off - ColdRoom.LANE_HALF) < 0.01, "and half a lane off its middle, was " + off);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "archon_rules")
    public static void thePodLogGainsItsLastEntryWhenHeFalls(GameTestHelper helper) {
        WakeLogText.Book text = WakeLogText.INSTANCE.get(WakeLogText.WAKE_HALL);
        List<String> before = PodLog.pages(text, flag -> false), after = PodLog.pages(text, ArchonEntity.FLAG::equals);
        helper.assertTrue(before.equals(text.pages()), "with no boss fallen the log is the Wake Log");
        helper.assertTrue(after.size() > before.size(), "the Archon's fall adds his entry");
        helper.assertTrue(after.subList(0, before.size()).equals(before), "after the Wake Log's own pages");
        helper.assertTrue(after.get(after.size() - 1).startsWith("exile_frontier.pod_log.archon"),
                "and it is the last, was " + after.get(after.size() - 1));
        helper.succeed();
    }
}
