package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile.rules.boss.TrainPath;
import com.cybersicilian.exile.rules.boss.TrainRules;
import com.cybersicilian.exile.rules.boss.TrainSet;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Hundredcar (docs/bosses/30-hundredcar.md, #3078). The cut rule, the pins, the stall and the burnout are the
 * rules' own tests ({@code TrainRulesTest}, {@code TrainSetTest}, {@code TrainPathTest}); here is what the mod adds:
 * a client's mirror of a piece keeps to the server's path, a head turns no faster than its rate, the head's parts
 * fit, a called train is whole and takes no blow while it rises, and the charge is refused where it should be.
 * The fight itself (the breaches, the Coil, a cut made in play, the boxes round a player) is a play check.
 *
 * <p>Not compiled, never run (#3078).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HundredcarGameTest {
    private HundredcarGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_parts")
    public static void theHeadsPartsFit(GameTestHelper helper) {
        helper.assertTrue(HundredcarRig.PARTS.zones().size() <= BossParts.MAX_ZONES,
                "its parts have " + HundredcarRig.PARTS.zones().size() + " zones");
        helper.assertTrue(HundredcarRig.PARTS.zones().size() == HundredcarRig.PETALS + 2, "six petals, the maw and the eye");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_view")
    public static void aClientsMirrorKeepsToTheServersPath(GameTestHelper helper) {
        int boss = -3078; // no entity has this id
        TrainPath path = new TrainPath(20);
        path.lay(new TrainPath.Point(0.0, 64.0, 0.0), 1.0, 0.0, 0.0);
        for (int i = 1; i <= 40; i++) path.advance(new TrainPath.Point(i * 0.5, 64.0 + Math.sin(i * 0.2), i * 0.1));
        TrainPath.Point head = path.head();
        HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, path.cars(),
                (byte) TrainSet.Doing.RUNS.ordinal(), false, path.cars(), head.x(), head.y(), head.z(),
                HundredcarView.PieceState.layout(path), new byte[0], new byte[0]))));
        HundredcarView.PieceView view = HundredcarView.of(boss).iterator().next();
        helper.assertTrue(view.cars() == 20, "the mirror has " + view.cars() + " cars");
        for (int step = 0; step < 30; step++) { // head-only ticks after the layout
            TrainPath.Point next = new TrainPath.Point(20.0 + step * 0.5, 64.0, 4.0 + step * 0.3);
            path.advance(next);
            HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, path.cars(),
                    (byte) TrainSet.Doing.RUNS.ordinal(), false, path.cars(), next.x(), next.y(), next.z(),
                    new float[0], new byte[0], new byte[0]))));
        }
        for (int n = 0; n < 20; n += 3) {
            TrainPath.Point at = path.car(n);
            double off = view.car(n).distanceTo(new Vec3(at.x(), at.y(), at.z()));
            helper.assertTrue(off < 0.75, "car " + n + " drew " + off + " blocks off the server's");
        }
        HundredcarView.accept(new HundredcarView.Sync(boss, List.of()));
        helper.assertTrue(HundredcarView.of(boss).isEmpty(), "a piece left out of the sync stayed");
        HundredcarView.forget(boss);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_pins")
    public static void aRaisedPinComesFromTheLatestServerTick(GameTestHelper helper) {
        int boss = -3079;
        TrainPath path = new TrainPath(TrainRules.WHOLE);
        path.lay(new TrainPath.Point(0, 64, 0), 1, 0, 0);
        BitSet lids = new BitSet(), pins = new BitSet();
        lids.set(99);
        pins.set(87);
        pins.set(88);
        pins.set(98);
        pins.set(99); // invalid coupling, must be dropped
        byte[] tell = HundredcarView.indicators(lids, pins);
        helper.assertTrue(tell.length == 25 && lids.length() == 100, "flags spilled into the old lids");
        byte[] worn = HundredcarView.indicators(lids, pins, n -> n == 87 ? 1 : 2);
        helper.assertTrue(worn.length == 50 && pins.get(99) && !lids.get(100),
                "a worn train changed a caller mask or broke the envelope");
        for (int i = 0; i < 6; i++) {
            TrainSet.Doing state = i == 2 ? TrainSet.Doing.CRAWLS : i == 3 ? TrainSet.Doing.BURNS : TrainSet.Doing.RUNS;
            byte[] marks = i == 1 ? lids.toByteArray() : i == 5 ? HundredcarView.indicators(lids, new BitSet()) : worn;
            HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, path.cars(),
                    (byte) state.ordinal(), i == 1, i == 4 ? 89 : 100, 0, 64, 0,
                    i == 0 ? HundredcarView.PieceState.layout(path) : new float[0], new byte[0], marks))));
            HundredcarView.PieceView v = HundredcarView.of(boss).iterator().next();
            helper.assertTrue(v.lids.equals(lids) && !v.open(-1) && !v.open(99), "lid or end index " + i);
            helper.assertTrue(!v.amber(87) && v.amber(88), "twelve behind vs eleven");
            helper.assertTrue(!v.lastShortPin(87) && v.lastShortPin(88) == (i == 0)
                    && !v.lastShortPin(98) && !v.lastShortPin(99), "eleven-car mark " + i);
            helper.assertTrue(v.open(87) == (i == 0 || i == 4), "dry coupling " + i);
            helper.assertTrue(v.open(88) == (i == 0) && v.open(98) == (i == 0), "buried or stale coupling " + i);
            helper.assertTrue(v.wear(87) == (v.open(87) ? 1 : 0) && v.wear(88) == (i == 0 ? 2 : 0)
                    && v.wear(98) == (i == 0 ? 2 : 0) && v.wear(99) == 0 && v.wear(-1) == 0, "stale wear " + i);
        }
        byte runs = (byte) TrainSet.Doing.RUNS.ordinal();
        for (byte[] mask : List.of(worn, tell)) {
            HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, 100,
                    runs, false, 100, 0, 64, 0, new float[0], new byte[0], mask))));
            var current = HundredcarView.of(boss).iterator().next();
            helper.assertTrue(current.open(88) && current.wear(88) == (mask == worn ? 2 : 0),
                    "authoritative legacy packet retained a newer wear mark");
        }
        for (float[] missing : List.of(new float[0], new float[0], new float[3])) {
            HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, 89,
                    runs, true, 89, 0, 64, 0, missing, new byte[0], worn))));
            helper.assertTrue(HundredcarView.of(boss).isEmpty(), "old pin outlived a cut without a layout");
        }
        TrainPath cut = new TrainPath(89);
        cut.lay(new TrainPath.Point(0, 64, 0), 1, 0, 0);
        HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, 89,
                runs, true, 89, 0, 64, 0, HundredcarView.PieceState.layout(cut), new byte[0], worn))));
        var current = HundredcarView.of(boss).iterator().next();
        helper.assertTrue(current.wear(87) == 1 && !current.open(88) && current.wear(88) == 0 && current.lids.isEmpty(),
                "whole train did not reappear with the correct bounds");
        // After shortening and rejoining, the mark follows the current piece length.
        for (int cars : new int[] {12, 13, 89, 100}) {
            TrainPath resized = new TrainPath(cars);
            resized.lay(new TrainPath.Point(0, 64, 0), 1, 0, 0);
            BitSet all = new BitSet();
            all.set(0, cars - 1);
            HundredcarView.accept(new HundredcarView.Sync(boss, List.of(new HundredcarView.PieceState(7, cars,
                    runs, true, cars, 0, 64, 0, HundredcarView.PieceState.layout(resized), new byte[0],
                    HundredcarView.indicators(new BitSet(), all)))));
            var resizedView = HundredcarView.of(boss).iterator().next();
            helper.assertTrue(resizedView.lastShortPin(cars - 12) && !resizedView.lastShortPin(cars - 11),
                    "mark did not follow piece length " + cars);
        }
        HundredcarView.forget(boss);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_drive")
    public static void aHeadTurnsNoFasterThanItsRate(GameTestHelper helper) {
        Vec3 east = new Vec3(1.0, 0.0, 0.0), north = new Vec3(0.0, 0.0, -1.0);
        Vec3 turned = HundredcarDrive.turned(east, north, 5.0);
        double angle = Math.toDegrees(Math.acos(turned.dot(east)));
        helper.assertTrue(Math.abs(turned.length() - 1.0) < 1.0E-6, "a turned heading is not a unit");
        helper.assertTrue(angle > 0.0 && angle < 6.5, "five degrees of turn gave " + angle);
        helper.assertTrue(HundredcarDrive.turned(east, north, 120.0).distanceTo(north) < 1.0E-6, "a turn within its rate fell short");
        Vec3 back = HundredcarDrive.turned(east, east.scale(-1.0), 10.0);
        helper.assertTrue(back.distanceTo(east) > 1.0E-3, "straight back never turned aside");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "hundredcar_call")
    public static void aCalledTrainIsWholeAndTakesNoBlowWhileItRises(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        HundredcarEntity head = HundredcarEntity.call(helper.getLevel(), at);
        helper.assertTrue(head != null && head.train() != null, "the charge called nothing");
        TrainSet train = head.train();
        helper.assertTrue(train.pieces().size() == 1 && train.pieces().get(0).cars() == TrainRules.WHOLE,
                "it came up other than one train of " + TrainRules.WHOLE);
        helper.assertTrue(head.carAt(train.pieces().get(0), 10).distanceTo(head.carAt(train.pieces().get(0), 11))
                < TrainPath.SPACING + 0.01, "two cars lie further apart than the spacing");
        float before = head.getHealth();
        head.hurt(helper.getLevel().damageSources().generic(), 50.0F);
        helper.assertTrue(head.getHealth() == before, "it took a blow through its rise");
        head.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_charge")
    public static void theChargeIsRefusedUnderARoofAndOnSetGround(GameTestHelper helper) {
        BlockPos ground = new BlockPos(1, 1, 1), can = ground.above();
        helper.setBlock(ground, Blocks.OAK_PLANKS);
        helper.setBlock(can, HundredcarRegistry.SOUNDING_CHARGE.get());
        Why why = SoundingChargeBlock.refused(helper.getLevel(), helper.absolutePos(can));
        helper.assertTrue(why != null, "a charge on planks sounded");
        helper.setBlock(ground, Blocks.STONE);
        helper.setBlock(can.above(2), Blocks.STONE);
        why = SoundingChargeBlock.refused(helper.getLevel(), helper.absolutePos(can));
        helper.assertTrue(why != null, "a charge under a roof sounded");
        helper.succeed();
    }

    /** #3459: the crown is stamped with its petals, and set on a wall it shows them. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "hundredcar_crown")
    public static void theCrownKeepsItsPetalsOnAWall(GameTestHelper helper) {
        ItemStack crown = new ItemStack(HundredcarRegistry.HUNDREDCAR_CROWN.get());
        HundredcarCrownBlock.stamp(crown, new boolean[] {true, false, true, true, false, true});
        BlockItemStateProperties stamped = crown.get(DataComponents.BLOCK_STATE);
        helper.assertTrue(stamped != null, "the crown carries no petals");
        BlockState hung = stamped.apply(HundredcarRegistry.HUNDREDCAR_CROWN_BLOCK.get().defaultBlockState());
        helper.assertTrue(HundredcarCrownBlock.whole(hung) == 4, "four petals were whole, it shows "
                + HundredcarCrownBlock.whole(hung));
        helper.assertTrue(!hung.getValue(HundredcarCrownBlock.PETALS[1]) && hung.getValue(HundredcarCrownBlock.PETALS[0]),
                "the wrong petals are struck off");
        helper.succeed();
    }
}
