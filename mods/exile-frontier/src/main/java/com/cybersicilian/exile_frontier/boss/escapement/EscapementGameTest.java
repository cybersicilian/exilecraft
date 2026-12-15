package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TimeStop;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementSetPieces.Piece;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Escapement's rules, headless and without the clock (docs/bosses/16-escapement.md § GameTests; #3144): stopped
 * time hangs an arrow and lets it fly on; the dial's rings carry the right way at the right speed and its hours read
 * clockwise from north; a hand meets what stands on its line but not in its spade's hole; the Striking Hour lights
 * every wedge but the hour hand's, in clock order after it; after every Set Strike of a lock is laid, everyone still
 * has a way out; the Winders' cap is 2, 4 and 6.
 *
 * <p>The leftovers (#3453): a placed block breaks at the next lock; the Split Second's halves and their swap, and a
 * stop over half a sphere; the Winding Key's clicks and sweep, and the arbor that opens and shuts.
 *
 * <p>Left for a live fight: banking at release, the scenes at 65% and 30%, the falling ring and the catch, the Winders'
 * winding, Hollow's mark.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EscapementGameTest {
    private EscapementGameTest() {
    }

    /**
     * The owner and the arrow stand a block east and south of the 1-block template, so in a run whose origin falls on
     * a chunk's last column or row they are in a chunk the runner never forced: the arrow is in the level but never
     * ticks, and "a released arrow did not fly on" in that run only. The test waits for those chunks
     * ({@link Arena#whenLoaded}).
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "escapement_lock")
    public static void stoppedTimeHangsAnArrowAndLetsItFly(GameTestHelper helper) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(2, 4, 3), () -> stoppedTimeHangsAnArrow(helper));
    }

    private static void stoppedTimeHangsAnArrow(GameTestHelper helper) {
        ArmorStand owner = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
        Arrow arrow = helper.spawn(EntityType.ARROW, new BlockPos(1, 4, 1));
        arrow.setNoGravity(true);
        Vec3 speed = new Vec3(0.0, 0.0, 0.05);
        arrow.setDeltaMovement(speed);
        Vec3 from = arrow.position();
        TimeStop.stop(helper.getLevel(), owner, owner.position(), 8.0, 200, null);
        // Released whatever the test's end: a failed assertion once left the stop up, and the next tests' mobs hung in it.
        TestEnd.then(helper, () -> release(owner, arrow));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(TimeStop.stopped(arrow), "an arrow in the stop was not stopped");
            helper.assertTrue(!TimeStop.stopped(owner), "the stop's owner was stopped by its own stop");
            helper.assertTrue(arrow.position().distanceTo(from) < 0.06, "a stopped arrow moved: " + arrow.position());
            helper.assertTrue(arrow.getDeltaMovement().distanceTo(speed) < 1.0E-6, "a stopped arrow lost its speed");
            Vec3 held = arrow.position();
            TimeStop.release(owner);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(arrow.position().distanceTo(held) > 0.2, "a released arrow did not fly on");
                helper.succeed();
            });
        });
    }

    /** Lets go of {@code owner}'s stop and takes the test's entities out of the level, at a test's end. */
    private static void release(Entity owner, Entity... others) {
        TimeStop.release(owner);
        owner.discard();
        for (Entity e : others) e.discard();
    }

    @GameTest(template = "empty", batch = "escapement_dial")
    public static void ringsCarryAndHoursReadClockwise(GameTestHelper helper) {
        helper.assertTrue(GreatDial.ring(1.0) == 0 && GreatDial.ring(5.0) == 1 && GreatDial.ring(12.0) == 2
                && GreatDial.ring(20.0) == 3 && GreatDial.ring(30.0) == 4, "the rings' radii are off");
        helper.assertTrue(GreatDial.hour(0.5, -10.0) == 0 && GreatDial.hour(10.0, 0.5) == 3
                && GreatDial.hour(-0.5, 10.0) == 6 && GreatDial.hour(-10.0, -0.5) == 9, "the hours do not run clockwise from north");
        Vec3 centre = new Vec3(0.0, 64.0, 0.0);
        // North of the arbor on the inner ring's edge: clockwise carries east, at 1.5 blocks a second.
        Vec3 inner = GreatDial.carried(centre, new Vec3(0.0, 64.0, -(GreatDial.INNER - 0.01)));
        helper.assertTrue(inner.x > 0.0 && Math.abs(inner.length() * 20.0 - 1.5) < 0.05, "the inner ring's carry: " + inner);
        Vec3 middle = GreatDial.carried(centre, new Vec3(0.0, 64.0, -(GreatDial.MIDDLE - 0.01)));
        helper.assertTrue(middle.x < 0.0 && Math.abs(middle.length() * 20.0 - 2.0) < 0.05, "the middle ring's carry: " + middle);
        helper.assertTrue(GreatDial.carried(centre, new Vec3(0.0, 64.0, -20.0)).lengthSqr() == 0.0
                && GreatDial.carried(centre, new Vec3(1.0, 64.0, 1.0)).lengthSqr() == 0.0, "the outer ring or the hub carried");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "escapement_dial")
    public static void aHandMeetsItsLineButNotItsSpade(GameTestHelper helper) {
        double east = Math.PI / 2.0; // 3 o'clock
        helper.assertTrue(EscapementHands.touches(east, EscapementHands.MINUTE, EscapementHands.MINUTE_HOLE, 9.0, 0.3),
                "the minute hand missed a spot on its line");
        helper.assertTrue(!EscapementHands.touches(east, EscapementHands.MINUTE, EscapementHands.MINUTE_HOLE, 12.0, 0.0),
                "the minute hand caught its own spade's hole");
        helper.assertTrue(!EscapementHands.touches(east, EscapementHands.HOUR, EscapementHands.HOUR_HOLE, 15.0, 0.0),
                "the hour hand reached past its length");
        helper.assertTrue(!EscapementHands.touches(east, EscapementHands.MINUTE, EscapementHands.MINUTE_HOLE, 2.0, 0.0),
                "a hand swept the hub ring, inside its pivot");
        helper.assertTrue(!EscapementHands.touches(east, EscapementHands.MINUTE, EscapementHands.MINUTE_HOLE, -9.0, 0.0),
                "a hand caught what stands behind it");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "escapement_dial")
    public static void theStrikingHourSparesTheHourHandsWedge(GameTestHelper helper) {
        for (int spared = 0; spared < GreatDial.SEGMENTS; spared++) {
            int[] order = EscapementHour.order(spared);
            helper.assertTrue(order.length == 11 && order[0] == (spared + 1) % 12, "the cascade does not start after the hour hand");
            for (int wedge : order) helper.assertTrue(wedge != spared, "the hour hand's wedge was lit");
        }
        helper.assertTrue(EscapementHour.inWedge(3, 10.0, 1.0) && !EscapementHour.inWedge(3, 2.0, 0.2)
                && !EscapementHour.inWedge(3, 20.0, 1.0) && !EscapementHour.inWedge(2, 10.0, 1.0), "a wedge's bounds are off");
        helper.assertTrue(EscapementWinders.cap(1) == 2 && EscapementWinders.cap(4) == 4 && EscapementWinders.cap(8) == 6,
                "the Winders' cap is not 2, 4 and 6");
        helper.succeed();
    }

    /**
     * The plan's SafeCell test: 200 seeded layouts of a clumped group, every Set Strike of a walking lock. The first
     * strike is always laid, and a strike is laid only where everyone still has a way out in the ticks left; one that
     * would close someone in is moved aside or not laid.
     */
    @GameTest(template = "empty", batch = "escapement_dial")
    public static void everySetStrikeLeavesAWayOut(GameTestHelper helper) {
        RandomSource random = RandomSource.create(3144L);
        for (int layout = 0; layout < 200; layout++) {
            int n = 1 + random.nextInt(8);
            List<Vec3> players = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                players.add(new Vec3(random.nextDouble() * 6.0 - 3.0, 64.0, random.nextDouble() * 6.0 - 3.0)); // clumped
            }
            Vec3 clock = new Vec3(random.nextDouble() * 20.0 - 10.0, 64.0, random.nextDouble() * 20.0 - 10.0);
            List<Piece> laid = new ArrayList<>();
            int strikes = Math.min(EscapementSetPieces.SET_MAX, Math.max(EscapementSetPieces.SET_MIN, n + 1));
            for (int i = 0; i < strikes; i++) {
                int left = EscapementAttacks.LOCK_TICKS_2 - EscapementSetPieces.SET_FROM - i * EscapementSetPieces.SET_EVERY;
                if (left < EscapementSetPieces.LAST_GAP + 5) break;
                double budget = EscapementSetPieces.budget(left);
                Vec3 at = players.get(i % n);
                Vec3 dir = at.subtract(clock).multiply(1.0, 0.0, 1.0).normalize();
                Piece aimed = new Piece(at.subtract(dir.scale(EscapementSetPieces.SET_LONG / 2.0)), dir);
                Piece fair = EscapementSetPieces.fair(aimed, laid, players, budget);
                helper.assertTrue(i > 0 || fair != null, "layout " + layout + ": the lock's first strike could not be laid");
                if (fair == null) continue;
                laid.add(fair);
                for (Vec3 p : players) {
                    helper.assertTrue(EscapementSetPieces.wayOut(p, laid, budget),
                            "layout " + layout + ": a player at " + p + " was closed in by strike " + i);
                }
            }
        }
        helper.assertTrue(EscapementSetPieces.wayOut(new Vec3(0.0, 64.0, 0.0), List.of(), 0.0), "open ground is no way out");
        helper.assertTrue(!EscapementSetPieces.wayOut(new Vec3(4.0, 64.0, 0.0),
                List.of(new Piece(new Vec3(0.0, 64.0, 0.0), new Vec3(1.0, 0.0, 0.0))), 0.5), "a strip's middle is a way out");
        helper.succeed();
    }

    /** #3453: a block placed on the dial breaks when the next lock starts; one off the dial is not the clock's to break. */
    @GameTest(template = "empty", batch = "escapement_placed")
    public static void aPlacedBlockBreaksAtTheNextLock(GameTestHelper helper) {
        BlockPos rel = new BlockPos(2, 2, 2);
        BlockPos abs = helper.absolutePos(rel);
        Vec3 centre = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        helper.assertTrue(EscapementPlaced.onDial(centre, abs), "a block beside the arbor is not on the dial");
        helper.assertTrue(!EscapementPlaced.onDial(centre, abs.offset(40, 0, 0)), "a block 40 out is on the dial");
        helper.assertTrue(!EscapementPlaced.onDial(centre, abs.above(40)), "a block 40 over the dial is on the dial");
        EscapementPlaced.Note note = new EscapementPlaced.Note();
        helper.setBlock(rel, net.minecraft.world.level.block.Blocks.COBBLESTONE);
        note.note(helper.getLevel(), abs);
        helper.assertTrue(note.size() == 1, "the placed block was not noted");
        helper.assertTrue(note.breakAll(helper.getLevel()) == 1, "the lock's start did not break the placed block");
        helper.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.COBBLESTONE, rel);
        helper.assertItemEntityPresent(net.minecraft.world.item.Items.COBBLESTONE, rel, 2.0);
        helper.assertTrue(note.size() == 0 && note.breakAll(helper.getLevel()) == 0, "a broken block was kept on the note");
        helper.succeed();
    }

    /** #3453: Dissonant's Split Second stops one half of the dial at a time, and a stop over a half holds only it. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "escapement_split")
    public static void theSplitSecondStopsOneHalfAtATime(GameTestHelper helper) {
        helper.assertTrue(EscapementSplit.east(0.5) && !EscapementSplit.east(-0.5), "east of the arbor is not the east half");
        helper.assertTrue(EscapementSplit.eastLockedAt(0) && EscapementSplit.eastLockedAt(EscapementSplit.SWAP - 1),
                "the east half is not the first stopped");
        helper.assertTrue(!EscapementSplit.eastLockedAt(EscapementSplit.SWAP) && EscapementSplit.eastLockedAt(2 * EscapementSplit.SWAP),
                "the halves do not swap every " + EscapementSplit.SWAP + " ticks");
        helper.assertTrue(EscapementSplit.untilSwap(EscapementSplit.SWAP - 20) == 20, "the first tock is not 20 ticks before a swap");
        helper.assertTrue(EscapementSplit.teeth(1) == 3 && EscapementSplit.teeth(4) == 6 && EscapementSplit.teeth(12) == 8,
                "a swap's teeth are not players + 2, from 3 to 8");
        ArmorStand owner = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 2, 2));
        ArmorStand east = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 2, 2));
        ArmorStand west = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(0, 2, 2));
        Vec3 centre = owner.position();
        TimeStop.stop(helper.getLevel(), owner, centre, 8.0, 200, null, at -> EscapementSplit.east(at.x - centre.x));
        TestEnd.then(helper, () -> release(owner, east, west));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(TimeStop.stopped(east), "what stands in the stopped half was not stopped");
            helper.assertTrue(!TimeStop.stopped(west), "what stands in the running half was stopped");
            TimeStop.release(owner);
            helper.succeed();
        });
    }

    /**
     * #3453: the Winding Key winds for 100 ticks, clicks five times, and its hand sweeps from 12 back to 12. An open
     * arbor looks for its clock {@link DialKeyholeBlock#LOOK} ticks on, so the test runs past that (the default 100
     * ticks ended it two ticks before the look), in a chunk held loaded so the block's tick comes.
     */
    @GameTest(template = "empty", timeoutTicks = DialKeyholeBlock.LOOK + 60, batch = "escapement_key")
    public static void theWindingKeyClicksFiveTimesAndSweepsOnce(GameTestHelper helper) {
        Arena.forceLoad(helper, BlockPos.ZERO, new BlockPos(2, 2, 2));
        int clicks = 0;
        for (int left = WindingKeyItem.WIND; left >= 0; left--) if (WindingKeyItem.clicks(left)) clicks++;
        helper.assertTrue(clicks == 5, "a full wind clicked " + clicks + " times, not 5");
        helper.assertTrue(WindingKeyItem.swept(WindingKeyItem.WIND) == 0.0 && WindingKeyItem.swept(0) == 1.0
                && Math.abs(WindingKeyItem.swept(WindingKeyItem.WIND / 2) - 0.5) < 1.0E-9, "the hand does not sweep once in a wind");
        BlockPos rel = new BlockPos(1, 2, 1);
        helper.setBlock(rel, EscapementRegistry.DIAL_KEYHOLE.get());
        BlockPos abs = helper.absolutePos(rel);
        helper.assertTrue(!helper.getLevel().getBlockState(abs).getCollisionShape(helper.getLevel(), abs).isEmpty(),
                "a shut keyhole is not solid");
        DialKeyholeBlock.open(helper.getLevel(), abs);
        helper.assertTrue(helper.getLevel().getBlockState(abs).getValue(DialKeyholeBlock.OPEN), "the arbor did not open");
        helper.assertTrue(helper.getLevel().getBlockState(abs).getCollisionShape(helper.getLevel(), abs).isEmpty(),
                "an open arbor still blocks the clock");
        helper.runAfterDelay(DialKeyholeBlock.LOOK + 2, () -> { // no clock stands near: it shuts again
            helper.assertTrue(!helper.getLevel().getBlockState(abs).getValue(DialKeyholeBlock.OPEN),
                    "an arbor with no clock near stayed open");
            helper.succeed();
        });
    }
}
