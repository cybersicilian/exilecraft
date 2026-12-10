package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2045: the Foundry Keeper's shapes that set it apart from the Slag Regent (docs/bosses/06 § Not the Regent). The
 * Tong Clap spares a player hugging it or behind it and hits one in its arc; the Blowout's six lines spare a player
 * standing between two of them and hit one on a line; the Mould Torch covers its lane out to its reach and turns
 * slower than a player walks round it; a Whirligig bursts on its fuse, hitting inside its ring and sparing outside.
 *
 * <p>The tests that put a keeper, a rotor or a snowball in the level do it once every chunk round the template ticks
 * entities ({@link #loaded}): the 1-block template forces only its own chunk, so in a run whose origin falls on a
 * chunk's last column what stood a block over was in an unforced chunk and hidden from entity queries (#2090).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KeeperShapesGameTest {
    private KeeperShapesGameTest() {
    }

    /** Runs {@code body} once every chunk from (-3, -3) to (5, 5) round the template ticks entities. */
    private static void loaded(GameTestHelper helper, Runnable body) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 0, 5), body);
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_keeper_shapes")
    public static void keeperClapSparesTheHug(GameTestHelper helper) {
        // Facing yaw 0, ahead is +z.
        GroundArc arc = new GroundArc(Vec3.ZERO, 0.0F, FoundryKeeperEntity.CLAP_INNER, FoundryKeeperEntity.CLAP_OUTER,
                FoundryKeeperEntity.CLAP_HALF_ANGLE, FoundryKeeperEntity.FX.get("mark"));
        helper.assertTrue(arc.contains(new Vec3(0.0, 0.0, 3.0)), "a player 3 ahead was not in the clap");
        helper.assertTrue(arc.contains(new Vec3(2.4, 0.0, 1.4)), "a player 60 degrees off its facing was not in the clap");
        helper.assertFalse(arc.contains(new Vec3(0.0, 0.0, 1.5)), "a player hugging it was in the clap");
        helper.assertFalse(arc.contains(new Vec3(0.0, 0.0, -3.0)), "a player behind it was in the clap");
        helper.assertFalse(arc.contains(new Vec3(3.0, 0.0, 0.0)), "a player square to its side was in the clap");
        helper.assertFalse(arc.contains(new Vec3(0.0, 0.0, 4.0)), "a player past its reach was in the clap");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "boss_keeper_shapes")
    public static void keeperBlowoutBetweenLines(GameTestHelper helper) {
        loaded(helper, () -> blowoutBetweenLines(helper));
    }

    private static void blowoutBetweenLines(GameTestHelper helper) {
        FoundryKeeperEntity keeper = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(1, 2, 1));
        Vec3 at = keeper.position();
        // Its lines run from yaw 0 (+z) every 60 degrees; half way between two is 30 degrees off.
        Vec3 onLine = at.add(Vec3.directionFromRotation(0.0F, 0.0F).scale(4.0));
        Vec3 between = at.add(Vec3.directionFromRotation(0.0F, 30.0F).scale(4.0));
        Vec3 behindOnLine = at.add(Vec3.directionFromRotation(0.0F, 180.0F).scale(5.0));
        Vec3 pastTheEnd = at.add(Vec3.directionFromRotation(0.0F, 0.0F).scale(8.5));
        helper.assertTrue(keeper.onBlowoutLine(onLine), "a player on a line at 4 blocks was spared");
        helper.assertTrue(keeper.onBlowoutLine(behindOnLine), "a player on the line behind it was spared");
        helper.assertFalse(keeper.onBlowoutLine(between), "a player between two lines was hit");
        helper.assertFalse(keeper.onBlowoutLine(pastTheEnd), "a player past the lines' end was hit");
        keeper.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_keeper_shapes")
    public static void keeperTorchTurnsSlowerThanAWalk(GameTestHelper helper) {
        FlameJet jet = KeeperRanged.mouldTorch();
        jet.light(0.0F, 50); // facing +z
        double reach = KeeperRanged.TORCH_LENGTH;
        helper.assertTrue(jet.covers(Vec3.ZERO, reach, new Vec3(0.0, 0.0, 5.0)), "a player on the jet's line was spared");
        helper.assertFalse(jet.covers(Vec3.ZERO, reach, new Vec3(1.5, 0.0, 5.0)), "a player beside the jet was burned");
        helper.assertFalse(jet.covers(Vec3.ZERO, reach, new Vec3(0.0, 0.0, -2.0)), "a player behind the nozzle was burned");
        helper.assertFalse(jet.covers(Vec3.ZERO, reach, new Vec3(0.0, 0.0, 9.5)), "a player past its end was burned");
        helper.assertFalse(jet.covers(Vec3.ZERO, 4.0, new Vec3(0.0, 0.0, 6.0)), "a block in the way gave no cover");
        jet.turnToward(Vec3.ZERO, new Vec3(5.0, 0.0, 0.0));
        helper.assertTrue(Math.abs(Math.abs(jet.yaw()) - KeeperRanged.TORCH_TURN) < 1.0E-3F,
                "the jet turned " + jet.yaw() + " degrees in a tick, not its rate");
        // A walking player (4.317 blocks a second) 6 blocks off circles at about 41 degrees a second.
        double walkDegrees = Math.toDegrees(4.317 / 6.0);
        helper.assertTrue(KeeperRanged.TORCH_TURN * 20.0 < walkDegrees, "the jet turns faster than a player walks round it");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 160, batch = "boss_keeper_shapes")
    public static void keeperWhirligigBurstRing(GameTestHelper helper) {
        loaded(helper, () -> whirligigBurstRing(helper));
    }

    private static void whirligigBurstRing(GameTestHelper helper) {
        Whirligigs rotors = KeeperRanged.whirligigs();
        Vec3 ground = Vec3.ZERO;
        helper.assertTrue(rotors.covers(ground, new Vec3(1.9, 0.0, 0.0)), "a player in the ring was spared");
        helper.assertFalse(rotors.covers(ground, new Vec3(2.5, 0.0, 0.0)), "a player outside the ring was hit");
        Vec3 from = helper.absoluteVec(new Vec3(1.5, 4.0, 1.5));
        rotors.fling(from, List.of(), 1, helper.getLevel().getRandom());
        double floor = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5)).y;
        int bursts = 0;
        for (int t = 1; t <= KeeperRanged.WHIRL_FUSE; t++) {
            List<Vec3> burst = rotors.tick(helper.getLevel(), floor);
            if (!burst.isEmpty() && t < KeeperRanged.WHIRL_FUSE) {
                helper.fail("a rotor burst at tick " + t + ", before its fuse ran out");
            }
            bursts += burst.size();
        }
        helper.assertTrue(bursts == 1, "the rotor burst " + bursts + " times, not once on its fuse");
        helper.assertTrue(rotors.size() == 0, "a burst rotor stayed in the air");
        helper.succeed();
    }

    /** Cold quenches a rotor (#2054): a snowball in its way puts it out, and it never bursts. */
    @GameTest(template = "empty", timeoutTicks = 160, batch = "boss_keeper_shapes")
    public static void keeperWhirligigColdQuenches(GameTestHelper helper) {
        loaded(helper, () -> whirligigColdQuenches(helper));
    }

    private static void whirligigColdQuenches(GameTestHelper helper) {
        Whirligigs rotors = KeeperRanged.whirligigs();
        Vec3 from = helper.absoluteVec(new Vec3(1.5, 4.0, 1.5));
        rotors.fling(from, List.of(), 1, helper.getLevel().getRandom());
        double floor = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5)).y;
        int bursts = 0;
        for (int t = 1; t <= KeeperRanged.WHIRL_FUSE; t++) {
            if (t == 20) {
                Vec3 at = rotors.at(0);
                net.minecraft.world.entity.projectile.Snowball ball =
                        new net.minecraft.world.entity.projectile.Snowball(helper.getLevel(), at.x, at.y, at.z);
                ball.setNoGravity(true);
                helper.getLevel().addFreshEntity(ball);
            }
            bursts += rotors.tick(helper.getLevel(), floor).size();
            if (t == 20) helper.assertTrue(rotors.size() == 0, "a snowball beside the rotor didn't put it out");
        }
        helper.assertTrue(bursts == 0, "a quenched rotor still burst");
        helper.succeed();
    }

    /** Its strings (KeeperCombos) read every distance out to the vault's reach, and the slop covers the clap's hole. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_keeper_shapes")
    public static void keeperStringsReadEveryRange(GameTestHelper helper) {
        helper.assertTrue(KeeperSlop.RADIUS >= FoundryKeeperEntity.CLAP_INNER,
                "a player hugging it is safe from both the clap and the slop");
        helper.assertTrue(KeeperVault.MIN_RANGE > FoundryKeeperEntity.CLAP_OUTER, "the vault starts inside the clap's reach");
        for (int i = 0; i <= KeeperVault.MAX_RANGE * 10; i++) {
            KeeperCombos.Read r = new KeeperCombos.Read(i / 10.0);
            helper.assertTrue(r.hugging() || r.inClap() || r.midRange() || r.far(), "a player " + i / 10.0 + " off reads as no band");
        }
        helper.succeed();
    }
}
