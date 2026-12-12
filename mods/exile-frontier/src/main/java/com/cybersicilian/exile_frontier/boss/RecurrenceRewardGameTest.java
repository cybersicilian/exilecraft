package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTests verifying the Recurrence's Infinity Ingot win reward drop (#3246). */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecurrenceRewardGameTest {
    private RecurrenceRewardGameTest() {}

    @GameTest(template = "empty")
    public static void winningDropsOneProtectedRewardItem(GameTestHelper h) {
        BlockPos abs = h.absolutePos(new BlockPos(3, 2, 3));
        ResourceLocation probe = BuiltInRegistries.ITEM.containsKey(Recurrence.INFINITY_INGOT)
                ? Recurrence.INFINITY_INGOT
                : ResourceLocation.withDefaultNamespace("nether_star");
        h.assertTrue(Recurrence.dropReward(h.getLevel(), abs, probe), "reward drops at the arena");

        List<ItemEntity> dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2.0));
        h.assertTrue(dropped.size() == 1, "exactly one reward item entity dropped, got " + dropped.size());
        ItemEntity entity = dropped.get(0);
        h.assertTrue(entity.getItem().getCount() == 1, "drops exactly one ingot per won run");
        h.assertTrue(BuiltInRegistries.ITEM.getKey(entity.getItem().getItem()).equals(probe),
                "dropped item matches expected reward id");
        h.assertTrue(entity.isInvulnerable(), "reward item is invulnerable to lightning and fire");
        h.assertTrue(entity.isCurrentlyGlowing(), "reward item glows so the group cannot miss it");
        h.succeed();
    }
}
