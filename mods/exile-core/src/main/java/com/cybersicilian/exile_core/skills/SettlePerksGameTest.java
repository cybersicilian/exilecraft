package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Settle perk verbs in {@link SettlePerks} that act on a hit, a target or a worn shield (#98). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SettlePerksGameTest {
    private SettlePerksGameTest() {}

    /** Clean Kill: the first blow on an unhurt animal kills it; without the node it is just a blow. */
    @GameTest(template = "empty")
    public static void cleanKillDropsAnUnawareAnimal(GameTestHelper h) {
        ServerPlayer hunter = FishingPerksGameTest.angler(h, "clean_kill", SettlePerks.CLEAN_KILL);
        ServerPlayer plain = FishingPerksGameTest.angler(h, "plain_hunter");
        Cow struck = h.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        Cow bruised = h.spawn(EntityType.COW, new BlockPos(3, 1, 3));
        struck.hurt(h.getLevel().damageSources().playerAttack(hunter), 1);
        bruised.hurt(h.getLevel().damageSources().playerAttack(plain), 1);
        h.assertTrue(struck.isDeadOrDying(), "a clean kill drops an unaware cow at once");
        h.assertFalse(bruised.isDeadOrDying(), "without Clean Kill one point of damage is one point");
        h.succeed();
    }

    /** Apex: a wolf won't take the hunter as a target until the hunter strikes it. */
    @GameTest(template = "empty")
    public static void apexPredatorsNeverStrikeFirst(GameTestHelper h) {
        ServerPlayer apex = FishingPerksGameTest.angler(h, "apex", SettlePerks.APEX);
        ServerPlayer plain = FishingPerksGameTest.angler(h, "plain_walker");
        Wolf wolf = h.spawn(EntityType.WOLF, new BlockPos(2, 1, 2));
        wolf.setTarget(apex);
        h.assertTrue(wolf.getTarget() == null, "a wolf takes an Apex hunter for one of its own");
        wolf.setTarget(plain);
        h.assertTrue(wolf.getTarget() == plain, "a wolf still targets anyone else");
        h.succeed();
    }

    /** Dust Mask counts as a dust mask, and only against mining dust's tag. */
    @GameTest(template = "empty")
    public static void dustMaskShieldsAgainstMiningDust(GameTestHelper h) {
        ServerPlayer miner = FishingPerksGameTest.angler(h, "dust_mask", SettlePerks.DUST_MASK);
        ServerPlayer plain = FishingPerksGameTest.angler(h, "plain_miner");
        h.assertTrue(SicknessSources.shielded(miner, SettlePerks.DUST_MASKS), "Dust Mask counts as a mask against dust");
        h.assertFalse(SicknessSources.shielded(miner, SicknessSources.RESPIRATORS), "but not as a respirator against smoke");
        h.assertFalse(SicknessSources.shielded(plain, SettlePerks.DUST_MASKS), "a bare face breathes the dust");
        h.succeed();
    }
}
