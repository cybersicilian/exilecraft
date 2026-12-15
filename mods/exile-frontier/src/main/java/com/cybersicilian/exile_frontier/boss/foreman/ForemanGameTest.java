package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Crane Foreman's lever, headless (docs/bosses/14-crane-foreman.md § GameTests, #3000): two chalked targets on
 * their own heads' sides draw paths that do not knot, swapped they do, whatever the targets are; a strike chalks one
 * head at a time; the last two heads never go limp; Hollow bars a pair that knots twice running; its parts fit the 32
 * zones; a knot bares the hoses for exactly its ticks; Standing Order holds it unhurt.
 *
 * <p>Also: a rigger's splice wrenches a knot early, once. Left for a live fight: the torch stopped by a girder stack, a
 * girder drop lowering its stack, Clamshelled freed by a bucket knot, the empty-yard reset, the Ram and Stride off lanes.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForemanGameTest {
    private ForemanGameTest() {
    }

    private static final Vec3 AT = new Vec3(0.0, 64.0, 0.0);
    /** Facing south (yaw 0): its left is east (+x), its right west. */
    private static final float YAW = 0.0F;

    @GameTest(template = "empty", timeoutTicks = 20, batch = "foreman_knot")
    public static void swappedSidesKnot(GameTestHelper helper) {
        Vec3 bucket = ForemanBooms.shoulder(AT, YAW, Head.BUCKET), torch = ForemanBooms.shoulder(AT, YAW, Head.TORCH);
        helper.assertTrue(bucket.x > AT.x && torch.x < AT.x, "the bucket's shoulder is not on its left: " + bucket);
        Vec3 left = new Vec3(8.0, 64.0, 10.0), right = new Vec3(-8.0, 64.0, 10.0);
        helper.assertFalse(ForemanBooms.crosses(bucket, left, torch, right), "two targets on their own sides knotted");
        helper.assertTrue(ForemanBooms.crosses(bucket, right, torch, left), "two targets who swapped sides did not knot");
        helper.assertTrue(ForemanBooms.gap(new Vec3(0, 0, 0), new Vec3(10, 0, 0), new Vec3(0, 0, 1.4), new Vec3(10, 0, 1.4))
                <= ForemanBooms.KNOT_GAP, "paths 1.4 apart did not foul");
        helper.assertFalse(ForemanBooms.crosses(new Vec3(0, 0, 0), new Vec3(10, 0, 0), new Vec3(0, 0, 1.6), new Vec3(10, 0, 1.6)),
                "paths 1.6 apart fouled");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "foreman_chalk")
    public static void oneChalkAtATimeAndAnyTarget(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
            ForemanBooms booms = new ForemanBooms();
            booms.chalk(Head.HOOK, stand);
            helper.assertTrue(booms.chalkOf(stand) == Head.HOOK, "a struck armour stand was not chalked");
            booms.chalk(Head.BALL, stand);
            helper.assertTrue(booms.chalkOf(stand) == Head.BALL && booms.chalked(Head.HOOK) == null,
                    "a newer strike did not overwrite the older chalk");
            helper.assertTrue(booms.aim(helper.getLevel(), Head.BALL) != null, "the ball does not hunt its chalk");
            booms.miss(Head.TORCH, new Vec3(3, 64, 3), helper.getLevel().getGameTime());
            helper.assertTrue(new Vec3(3, 64, 3).equals(booms.aim(helper.getLevel(), Head.TORCH)), "a miss left no chalk on its spot");
            stand.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "foreman_limp")
    public static void lastTwoNeverLimpAndHollowBars(GameTestHelper helper) {
        ForemanBooms booms = new ForemanBooms();
        helper.assertTrue(booms.mayLame(Head.TORCH), "a first head could not go limp");
        booms.lame(Head.TORCH);
        booms.lame(Head.BALL);
        helper.assertTrue(booms.working().size() == 2, "two limp left " + booms.working().size() + " working");
        helper.assertFalse(booms.mayLame(Head.BUCKET) || booms.mayLame(Head.HOOK), "one of the last two could go limp");
        booms.knotted(Head.BUCKET, Head.HOOK, true);
        helper.assertFalse(booms.barred(Head.BUCKET, Head.HOOK), "one knot barred the pair");
        booms.knotted(Head.HOOK, Head.BUCKET, true);
        helper.assertTrue(booms.barred(Head.BUCKET, Head.HOOK), "the same pair knotting twice was not barred");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "foreman_parts")
    public static void partsFit(GameTestHelper helper) {
        helper.assertTrue(ForemanRig.PARTS.zones().size() <= BossParts.MAX_ZONES,
                "its parts have " + ForemanRig.PARTS.zones().size() + " zones");
        for (Head h : Head.values()) {
            helper.assertTrue(ForemanRig.PARTS.zones().stream().anyMatch(z -> z.name().equals(h.hose()) && z.hitzone() == ForemanRig.HOSE_HIT),
                    h.name + "'s hoses are not ×3");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "foreman_knot_ticks")
    public static void aKnotHoldsForItsTicks(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            CraneForemanEntity crane = helper.spawn(ForemanRegistry.CRANE_FOREMAN.get(), new BlockPos(1, 2, 1));
            crane.knot(Head.BUCKET, Head.TORCH, crane.position());
            helper.runAfterDelay(ForemanRig.KNOT_TICKS - 5, () -> helper.assertTrue(
                    crane.knotted() == (Head.BUCKET.bit() | Head.TORCH.bit()), "the knot tore before its ticks"));
            helper.runAfterDelay(ForemanRig.KNOT_TICKS + 5, () -> {
                helper.assertTrue(crane.knotted() == 0, "the knot held past its ticks");
                crane.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "foreman_stand")
    public static void standingOrderIsUnhurt(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            CraneForemanEntity crane = helper.spawn(ForemanRegistry.CRANE_FOREMAN.get(), new BlockPos(1, 2, 1));
            crane.standingOrder(helper.getLevel());
            float before = crane.getHealth();
            crane.hurt(helper.getLevel().damageSources().generic(), 100.0F);
            helper.assertTrue(crane.getHealth() == before, "Standing Order took a blow");
            helper.assertTrue(crane.inScene(), "Standing Order held nothing");
            crane.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "foreman_splice")
    public static void aSplicedKnotWrenchesEarly(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            CraneForemanEntity crane = helper.spawn(ForemanRegistry.CRANE_FOREMAN.get(), new BlockPos(1, 2, 1));
            crane.knot(Head.HOOK, Head.BALL, crane.position());
            RiggerEntity rigger = RiggerEntity.send(helper.getLevel(), crane, crane.position());
            crane.splice(rigger);
            crane.splice(rigger); // once a knot
            int early = ForemanRig.KNOT_TICKS - RiggerEntity.EARLY;
            helper.runAfterDelay(early - 5, () -> helper.assertTrue(crane.knotted() != 0, "a spliced knot tore too soon"));
            helper.runAfterDelay(early + 5, () -> {
                helper.assertTrue(crane.knotted() == 0, "a spliced knot held its full ticks");
                rigger.discard();
                crane.discard();
                helper.succeed();
            });
        });
    }

    /** The Raising Yard read off its tally board: its middle, its turn, and a rim that is the land round the pit. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "foreman_yard")
    public static void theYardIsReadOffItsBoard(GameTestHelper helper) {
        BlockPos board = new BlockPos(100, 40, -60);
        for (Direction east : Direction.Plane.HORIZONTAL) {
            Vec3 middle = TallyBoardBlock.middle(board, east);
            helper.assertTrue(BlockPos.containing(middle).equals(board.relative(east, ForemanYard.BOARD)),
                    "the yard's middle is not " + ForemanYard.BOARD + " blocks before a board facing " + east);
            int[] bay = ForemanYard.turn(east, 24, 0), right = ForemanYard.turn(east, 0, 20);
            helper.assertTrue(bay[0] == east.getStepX() * 24 && bay[1] == east.getStepZ() * 24, "the bay is not toward " + east);
            Direction south = east.getClockWise();
            helper.assertTrue(right[0] == south.getStepX() * 20 && right[1] == south.getStepZ() * 20,
                    "the yard's right hand is off, facing " + east);
            Vec3 floor = middle.add(east.getStepX() * 26.0, 0.0, east.getStepZ() * 26.0);
            helper.assertFalse(ForemanYard.onRim(true, middle, floor), "the built yard's floor by the wall read as its rim");
            helper.assertTrue(ForemanYard.onRim(false, middle, floor), "an open yard's outer blocks are not its rim");
            Vec3 land = middle.add(east.getStepX() * 30.0, ForemanYard.DEEP, east.getStepZ() * 30.0);
            helper.assertTrue(ForemanYard.onRim(true, middle, land), "the land round the pit is not the built yard's rim");
            helper.assertFalse(ForemanYard.onRim(true, middle, land.add(0.0, -8.0, 0.0)), "someone inside the wall was on the rim");
        }
        helper.succeed();
    }
}
