package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.combat.ParryWindow.Outcome;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The parry window (#731): a guard raised 0 to 10 ticks before the impact parries, held 11 or more blocks, a lowered
 * or turned-away guard is hit; a block's share drives through the shield and a parry deals nothing. A shield-bearing
 * zombie stands in for the player (a fake player takes no damage).
 */
@PrefixGameTestTemplate(false)
public final class ParryWindowGameTest {
    private ParryWindowGameTest() {}

    /** A zombie at (1, 1, 1) facing +z (toward the attacker at (1, 1, 3)), its shield raised now. */
    private static Zombie guard(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        face(z, 0);
        z.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        z.startUsingItem(InteractionHand.OFF_HAND);
        return z;
    }

    private static void face(Zombie z, float yaw) {
        z.setYRot(yaw);
        z.setYHeadRot(yaw);
        z.yBodyRot = yaw;
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void raisingTheGuardIsRecorded(GameTestHelper h) {
        Zombie z = guard(h);
        h.assertTrue(ParryWindow.guarding(z), "the shield is up");
        h.assertTrue(ParryWindow.raisedAt(z) == h.getLevel().getGameTime(), "raised this tick");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void theWindowParriesThenBlocks(GameTestHelper h) {
        Zombie z = guard(h);
        Zombie foe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        long now = h.getLevel().getGameTime();
        for (int before = 1; before <= 10; before++) {
            ParryWindow.raised(z, now - before);
            h.assertTrue(ParryWindow.judge(z, foe) == Outcome.PARRY, "raised " + before + " ticks before parries");
        }
        ParryWindow.raised(z, now - 11);
        h.assertTrue(ParryWindow.judge(z, foe) == Outcome.BLOCK, "raised 11 ticks before blocks");
        face(z, 180);
        h.assertTrue(ParryWindow.judge(z, foe) == Outcome.HIT, "turned away is hit");
        face(z, 0);
        z.stopUsingItem();
        h.assertTrue(ParryWindow.judge(z, foe) == Outcome.HIT, "lowered is hit");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aBlockDrivesThroughAndAParryDealsNothing(GameTestHelper h) {
        Zombie z = guard(h);
        Zombie foe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        float full = z.getHealth();
        h.assertTrue(ParryWindow.strike(z, foe, Outcome.PARRY, 6, 3) == 0 && z.getHealth() == full, "a parry deals nothing");
        ParryWindow.strike(z, foe, Outcome.BLOCK, 6, 3);
        h.assertTrue(z.getHealth() < full, "a block's share drives through the raised shield");
        h.succeed();
    }
}
