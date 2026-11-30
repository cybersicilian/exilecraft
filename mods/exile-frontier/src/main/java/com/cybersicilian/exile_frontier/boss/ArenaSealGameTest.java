package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #183: Hollow's arena seal. It forms on the boss's first player target, holds a player who walks into its wall
 * (pushed back in), puts back one who left by teleport, leaves alone a player who was never inside, and drops
 * outside Hollow. The seal is ticked by hand on an unspawned stand-in boss, so the test is independent of the
 * world's Resonance mode and its lock. Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArenaSealGameTest {
    private static final double R = 8.0;

    private ArenaSealGameTest() {
    }

    @GameTest(template = "empty")
    public static void hollowSealHoldsTheGroupIn(GameTestHelper helper) {
        Vec3 c = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
        Zombie boss = new Zombie(EntityType.ZOMBIE, helper.getLevel());
        boss.moveTo(c.x, c.y, c.z);
        TestPlayer inside = TestPlayers.spawn(helper, c.add(3, 0, 0), "seal_inside");
        TestPlayer outsider = TestPlayers.spawn(helper, c.add(0, 0, R + 10), "seal_outsider");
        ArenaSeal seal = new ArenaSeal(R);

        tick(seal, boss, true);
        helper.assertFalse(seal.sealed(), "the seal formed before the boss had a target");
        boss.setTarget(inside);
        tick(seal, boss, true);
        helper.assertTrue(seal.sealed() && seal.holds(inside), "the seal did not form on the boss's first target");
        helper.assertFalse(seal.holds(outsider), "a player who was never inside was sealed in");

        inside.moveTo(c.x + R + 0.5, c.y, c.z);
        inside.setDeltaMovement(Vec3.ZERO);
        tick(seal, boss, true);
        helper.assertTrue(inside.getDeltaMovement().x < 0, "a player at the wall was not pushed back in ("
                + inside.getDeltaMovement() + ")");

        inside.moveTo(c.x + R + 10, c.y, c.z);
        tick(seal, boss, true);
        double back = inside.position().subtract(c).multiply(1, 0, 1).length();
        helper.assertTrue(inside.lastTeleport != null && back < R, "a player who left by teleport was not put back"
                + " inside (at " + back + " blocks)");
        helper.assertTrue(outsider.lastTeleport == null, "a player who was never inside was moved");

        tick(seal, boss, false);
        helper.assertFalse(seal.sealed(), "the seal stayed up outside Hollow");
        TestPlayers.remove(inside);
        TestPlayers.remove(outsider);
        helper.succeed();
    }

    /** One checking tick of the seal (it checks on every fifth boss tick). */
    private static void tick(ArenaSeal seal, Zombie boss, boolean hollow) {
        boss.tickCount = 0;
        seal.tick(boss, hollow);
    }
}
