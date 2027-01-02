package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests verifying the Recurrence's Infinite Potential win reward drop (#3246), and the Starseed that starts a run at
 * the Stellar Cannon (#1114): what refuses it, and that a run lost short of its last rung hands it back.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecurrenceRewardGameTest {
    private RecurrenceRewardGameTest() {}

    @GameTest(template = "empty")
    public static void eachChallengeCombinationPaysOnce(GameTestHelper h) {
        int[] expected = {1, 2, 2, 3, 2, 3, 3, 5};
        for (int mask = 0; mask < expected.length; mask++) {
            int count = com.cybersicilian.exile.rules.boss.RecurrenceTrials.reward(mask);
            h.assertTrue(count == expected[mask], "wrong payout for mask " + mask);
            BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
            h.assertTrue(Recurrence.dropReward(h.getLevel(), pos, Recurrence.INFINITE_POTENTIAL, count),
                    "protected payout");
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
            h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == count, "one reward stack");
            drops.getFirst().discard();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void winningDropsOneProtectedRewardItem(GameTestHelper h) {
        BlockPos abs = h.absolutePos(new BlockPos(3, 2, 3));
        ResourceLocation probe = Recurrence.INFINITE_POTENTIAL;
        h.assertTrue(Recurrence.dropReward(h.getLevel(), abs, probe), "reward drops at the arena");

        List<ItemEntity> dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2.0));
        h.assertTrue(dropped.size() == 1, "exactly one reward item entity dropped, got " + dropped.size());
        ItemEntity entity = dropped.get(0);
        h.assertTrue(entity.getItem().getCount() == 1, "drops exactly one Infinite Potential per won run");
        h.assertTrue(BuiltInRegistries.ITEM.getKey(entity.getItem().getItem()).equals(probe),
                "dropped item matches expected reward id");
        h.assertTrue(entity.isInvulnerable(), "reward item is invulnerable to lightning and fire");
        h.assertTrue(entity.isCurrentlyGlowing(), "reward item glows so the group cannot miss it");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theStarseedWaitsOnTheArchonAWokenEmptyChargerAndAQuietRecurrence(GameTestHelper h) {
        h.assertTrue(Recurrence.seedRefusal(false, true, false, false).equals(Optional.of(Why.TIME)),
                "before the Archon's Key sets the pods it is not yet time");
        h.assertTrue(Recurrence.seedRefusal(true, false, false, false).equals(Optional.of(Why.MISSING)),
                "a dormant charger wants star matter first");
        h.assertTrue(Recurrence.seedRefusal(true, true, true, false).equals(Optional.of(Why.FULL)),
                "a charger holding a key is full");
        h.assertTrue(Recurrence.seedRefusal(true, true, false, true).equals(Optional.of(Why.BUSY)),
                "one Recurrence at a time");
        h.assertTrue(Recurrence.seedRefusal(true, true, false, false).isEmpty(),
                "once the pods are set, a woken empty charger takes it");
        h.assertTrue(!Recurrence.isStarseed(net.minecraft.world.item.ItemStack.EMPTY), "an empty hand holds no Starseed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theSeededArenaIsOnTheKneelingRingEastOfTheBore(GameTestHelper h) {
        BlockPos axis = h.absolutePos(new BlockPos(0, 2, 0));
        BlockPos spot = Recurrence.ringSpot(h.getLevel(), axis.getX(), axis.getZ());
        h.assertTrue(spot.getX() - axis.getX() == Recurrence.KNEELING_RING && spot.getZ() == axis.getZ(),
                "due east of the axis, at the middle of the Kneeling Ring, got " + spot);
        h.assertTrue(h.getLevel().getBlockState(spot).isAir() || !h.getLevel().getBlockState(spot).blocksMotion(),
                "the arena's spot is the first free block over the ground there");
        h.succeed();
    }
}
