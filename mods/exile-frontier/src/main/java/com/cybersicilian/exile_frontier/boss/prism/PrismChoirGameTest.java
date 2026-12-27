package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Prism Choir's fight beyond its beam rules (docs/bosses/19-prism-choir.md; #3199): its phases at 65% and 30%,
 * the 10 ticks between any two of its blows, the reset (the fork comes back out of the tuning stone, the mirrors
 * sink), a placed block's clouding, Dissonant's Discord and the Flare's wash. The Choir lays its mirrors 11 blocks
 * out, past the test's own box, so every test that calls one ends its fight ({@code endFight}) whatever it finds.
 * The reset test counts on nobody standing within 32 blocks: run it on the test server, not beside it.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PrismChoirGameTest {
    private PrismChoirGameTest() {
    }

    private static PrismChoirEntity choir(GameTestHelper helper) {
        return helper.spawn(FrontierRegistries.PRISM_CHOIR.get(), new BlockPos(1, 6, 1));
    }

    private static void end(GameTestHelper helper, PrismChoirEntity choir) {
        choir.endFight(helper.getLevel());
        choir.discard();
    }

    @GameTest(template = "empty", batch = "prism_choir", timeoutTicks = 120)
    public static void itsPhasesBeginAtSixtyFiveAndThirty(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        helper.runAfterDelay(5, () -> choir.setHealth(choir.getMaxHealth() * 0.60F));
        helper.runAfterDelay(10, () -> {
            if (choir.phase() != 2 || choir.belfry().rim().size() != 8) {
                int phase = choir.phase(), rim = choir.belfry().rim().size();
                end(helper, choir);
                helper.fail("under 65% it is the Choir (phase 2) and the rim mirrors are up: phase " + phase + ", rim " + rim);
                return;
            }
            choir.setHealth(choir.getMaxHealth() * 0.25F);
        });
        // The Ring Remembers holds it 60 ticks; the Octave begins on the first step after.
        helper.runAfterDelay(10 + PrismChoirRig.INVERT_TICKS + 20, () -> {
            int phase = choir.phase();
            boolean octave = choir.song().octave().running() || choir.song().octave().done();
            end(helper, choir);
            helper.assertTrue(phase == 3, "under 30% it is phase 3, was " + phase);
            helper.assertTrue(octave, "and the Octave has begun");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "prism_choir", timeoutTicks = 60)
    public static void twoOfItsBlowsNeverLandWithinTenTicks(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        ServerLevel level = helper.getLevel();
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))), "choir_grace");
        helper.runAfterDelay(2, () -> {
            boolean first = choir.beams().strike(level, player, 0.01F, "prism_choir_beam", ChoirBeams.GRACE);
            boolean second = choir.beams().strike(level, player, 0.01F, "prism_choir_facet", ChoirBeams.GRACE);
            if (!first || second) {
                TestPlayers.remove(player);
                end(helper, choir);
                helper.fail("the first blow lands and one in the same tick does not: " + first + ", " + second);
            }
        });
        helper.runAfterDelay(2 + ChoirBeams.GRACE - 1, () -> {
            if (choir.beams().strike(level, player, 0.01F, "prism_choir_beam", ChoirBeams.GRACE)) {
                TestPlayers.remove(player);
                end(helper, choir);
                helper.fail("a blow landed 9 ticks after another");
            }
        });
        helper.runAfterDelay(2 + ChoirBeams.GRACE + 1, () -> {
            boolean third = choir.beams().strike(level, player, 0.01F, "prism_choir_beam", ChoirBeams.GRACE);
            TestPlayers.remove(player);
            end(helper, choir);
            helper.assertTrue(third, "a blow lands again once 10 ticks have passed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "prism_choir", timeoutTicks = 300)
    public static void aResetGivesTheForkBackAndSinksTheMirrors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(stone, PrismRegistry.TUNING_STONE.get().defaultBlockState(), 3);
        PrismChoirEntity choir = choir(helper);
        choir.setStone(stone);
        TuningStoneBlock.lodge(level, stone);
        helper.assertTrue(level.getBlockState(stone).getValue(TuningStoneBlock.LODGED), "the fork is lodged");
        helper.assertTrue(!TuningStoneBlock.ready(level.getBlockState(stone)), "a second fork will not lodge beside it");
        BlockPos[] mirror = new BlockPos[1];
        helper.runAfterDelay(10, () -> {
            if (choir.belfry().inner().size() == 8) mirror[0] = choir.belfry().inner().get(0);
        });
        // Nobody within 32 blocks for 200 ticks: it rises out of the oculus.
        helper.runAfterDelay(PrismChoirEntity.ALONE_TICKS + 60, () -> {
            BlockState state = level.getBlockState(stone);
            boolean gone = choir.isRemoved();
            if (!gone) end(helper, choir);
            List<ItemEntity> forks = level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(3.0),
                    e -> e.getItem().is(PrismRegistry.MENDED_FORK.get()));
            boolean sunk = mirror[0] != null && !(level.getBlockState(mirror[0]).getBlock() instanceof ChoirMirrorBlock);
            forks.forEach(ItemEntity::discard);
            level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(gone, "with nobody near for 200 ticks the Choir leaves");
            helper.assertTrue(!state.getValue(TuningStoneBlock.LODGED) && state.getValue(TuningStoneBlock.REST) > 0,
                    "the stone has let the fork go and rests");
            helper.assertTrue(!TuningStoneBlock.ready(state), "a resting stone takes no fork");
            helper.assertTrue(forks.size() == 1, "one Mended Fork lies by the stone, found " + forks.size());
            helper.assertTrue(sunk, "the mirrors rose and have sunk again");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "prism_choir")
    public static void aRefusedSummonLeavesNoForkOrChoir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(stone, PrismRegistry.TUNING_STONE.get().defaultBlockState(), 3);
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(stone.above()), "choir_refused");
        try {
            int[] attempts = {0};
            var refused = MendedForkItem.call(level, player, stone, choir -> {
                attempts[0]++;
                return false;
            });
            helper.assertTrue(attempts[0] == 1 && refused == null && TuningStoneBlock.ready(level.getBlockState(stone)),
                    "a rejected spawn committed a fork");
            var seen = new java.util.ArrayList<PrismChoirEntity>();
            var changed = MendedForkItem.call(level, player, stone, choir -> {
                if (!level.addFreshEntity(choir)) return false;
                seen.add(choir);
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                return true;
            });
            helper.assertTrue(changed == null && seen.size() == 1 && seen.getFirst().isRemoved()
                    && level.getBlockState(stone).is(Blocks.STONE), "a hook left the Choir or replaced the new block");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(3.0),
                    e -> e.getItem().is(PrismRegistry.MENDED_FORK.get())).isEmpty(), "a failed call dropped a fork");
        } finally {
            TestPlayers.remove(player);
            level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prism_choir")
    public static void replacingAStoneReturnsOnlyItsLodgedFork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(stone, PrismRegistry.TUNING_STONE.get().defaultBlockState(), 3);
        helper.assertTrue(TuningStoneBlock.lodge(level, stone), "the first fork should lodge");
        helper.assertTrue(!TuningStoneBlock.lodge(level, stone), "a second fork lodged");
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        TuningStoneBlock.giveBack(level, stone);
        level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
        List<ItemEntity> forks = level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(3.0),
                e -> e.getItem().is(PrismRegistry.MENDED_FORK.get()));
        int quantity = forks.stream().mapToInt(e -> e.getItem().getCount()).sum();
        forks.forEach(ItemEntity::discard);
        helper.assertTrue(quantity == 1, "replacement and later reset returned " + quantity + " forks");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prism_choir")
    public static void aKillSpendsTheFork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(stone, PrismRegistry.TUNING_STONE.get().defaultBlockState(), 3);
        TuningStoneBlock.lodge(level, stone);
        TuningStoneBlock.spend(level, stone); // what its death does
        BlockState state = level.getBlockState(stone);
        List<ItemEntity> forks = level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(3.0),
                e -> e.getItem().is(PrismRegistry.MENDED_FORK.get()));
        level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(TuningStoneBlock.ready(state), "after a kill the stone is ready for the next fork at once");
        helper.assertTrue(forks.isEmpty(), "and gives nothing back");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prism_choir", timeoutTicks = 200)
    public static void aPlacedBlockCloudsStopsOneBeamAndGoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // The runner's barrier cage round this 1-block template roofs relative (1, 2, 1), the block the beam starts in:
        // it stopped there, a step from its source, and the shield was never reached.
        Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        BlockPos floor = helper.absolutePos(new BlockPos(1, 0, 1));
        Vec3 centre = Vec3.atBottomCenterOf(floor.above());
        helper.assertTrue(PrismBelfry.onFloor(centre, floor.getY() + 1, floor.offset(20, 1, 0)), "20 blocks out is on the floor");
        helper.assertTrue(!PrismBelfry.onFloor(centre, floor.getY() + 1, floor.offset(25, 1, 0)), "25 blocks out is not");
        PrismBelfry belfry = new PrismBelfry();
        belfry.raise(level, centre, floor.getY());
        BlockPos shield = floor.offset(0, 2, 4), slow = floor.offset(2, 1, 0);
        level.setBlock(shield, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(slow, Blocks.STONE.defaultBlockState(), 3);
        belfry.placed(level, shield);
        belfry.placed(level, slow);
        boolean clouded = belfry.clouded(shield) && belfry.clouded(slow);
        // A beam from the centre, at pane height, south into the shield.
        Vec3 source = centre.add(0.0, LightBeam.PANE_UP, 0.0);
        LightBeam.Trace trace = LightBeam.trace(level, source, Vec3.atCenterOf(shield), source, floor.getY() + 1);
        belfry.shatter(level, BlockPos.containing(trace.points().get(trace.points().size() - 1)));
        boolean stopped = trace.end() == LightBeam.End.STOPPED, shattered = level.getBlockState(shield).isAir();
        if (!clouded || !stopped || !shattered) {
            belfry.lower(level);
            helper.fail("a placed block clouds (" + clouded + "), stops the beam (" + trace.end() + ") and shatters (" + shattered + ")");
            return;
        }
        helper.onEachTick(() -> belfry.tick(level));
        helper.runAfterDelay(PrismBelfry.CLOUD_TICKS - 10, () -> {
            if (level.getBlockState(slow).isAir()) {
                belfry.lower(level);
                helper.fail("a clouded block went before its 100 ticks");
            }
        });
        helper.runAfterDelay(PrismBelfry.CLOUD_TICKS + 5, () -> {
            boolean went = level.getBlockState(slow).isAir();
            belfry.lower(level);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(floor).inflate(8.0)).forEach(ItemEntity::discard);
            helper.assertTrue(went, "left alone, a clouded block shatters after 100 ticks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "prism_choir")
    public static void discordLandsEachBlowOnOneShard(GameTestHelper helper) {
        for (int i = 0; i < 8; i++) {
            helper.assertTrue(PrismChoirDiscord.glaze(i) == i % 3, "the rim is glazed rose, mint, sky, repeating");
        }
        helper.assertTrue(Math.abs(PrismChoirDiscord.turn(0, 100) - Math.PI / 2.0) < 1.0E-9
                && Math.abs(PrismChoirDiscord.turn(0, 400)) < 1.0E-9
                && Math.abs(PrismChoirDiscord.turn(1, 0) - Math.PI * 2.0 / 3.0) < 1.0E-9,
                "the shards stand a third of a turn apart and go round once in 400 ticks");
        Vec3[] at = {new Vec3(3.0, 0.0, 0.0), new Vec3(-3.0, 0.0, 0.0), new Vec3(0.0, 0.0, 3.0)};
        float[] pool = {10.0F, 30.0F, 20.0F};
        Vec3 east = new Vec3(8.0, 0.0, 0.0);
        helper.assertTrue(PrismChoirDiscord.target(pool, new int[]{0, 0, 0}, at, east) == 0, "unlit, the nearest shard takes the blow");
        helper.assertTrue(PrismChoirDiscord.target(pool, new int[]{0, 0, 50}, at, east) == 2, "a lit shard takes it wherever you stand");
        helper.assertTrue(PrismChoirDiscord.target(pool, new int[]{0, 50, 50}, at, east) == 1, "of two lit, the one with most left");
        helper.assertTrue(PrismChoirDiscord.target(new float[]{0.0F, 30.0F, 20.0F}, new int[]{50, 0, 0}, at, east) == 2,
                "a spent shard takes nothing, lit or near: the nearest that is left does");
        helper.assertTrue(PrismChoirDiscord.target(new float[3], new int[3], at, east) == -1, "all spent: none");
        helper.assertTrue(PrismChoirDiscord.scale(true) == 1.0F && PrismChoirDiscord.scale(false) == 0.2F,
                "a lit shard takes the blow whole, an unlit one a fifth");
        float over = PrismChoirDiscord.settle(pool, 0, 15.0F);
        helper.assertTrue(over == 5.0F && pool[0] == 0.0F && pool[1] == 30.0F, "a blow past a shard's last does not carry over");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prism_choir")
    public static void theFlaresWashIsHalfGoneAtTwentyTicks(GameTestHelper helper) {
        float peak = PrismChoirHeart.WASH_PEAK;
        helper.assertTrue(PrismChoirHeart.wash(0.0F) == peak, "whitest as it lands");
        helper.assertTrue(Math.abs(PrismChoirHeart.wash(20.0F) - peak / 2.0F) < 1.0E-5F, "half gone by tick 20");
        helper.assertTrue(Math.abs(PrismChoirHeart.wash(40.0F) - peak / 4.0F) < 1.0E-5F, "a quarter left at tick 40");
        helper.assertTrue(PrismChoirHeart.wash(60.0F) == 0.0F && PrismChoirHeart.wash(-1.0F) == 0.0F, "gone at 60, and never before it lands");
        for (int t = 1; t <= 60; t++) {
            helper.assertTrue(PrismChoirHeart.wash(t) <= PrismChoirHeart.wash(t - 1), "it only fades");
        }
        helper.succeed();
    }
}
