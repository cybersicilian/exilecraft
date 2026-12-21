package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CleanerShrimpGameTest {
    private CleanerShrimpGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void injuredSwimmersTakeTurns(GameTestHelper h) {
        for (int x = 1; x <= 8; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 8; z++)
            h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        SeaCreature shrimp = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.CLEANER_SHRIMP).get(), new BlockPos(4, 2, 4));
        SeaCreature first = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.WHALE_SHARK).get(), new BlockPos(4, 2, 4));
        SeaCreature second = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.BASKING_SHARK).get(), new BlockPos(5, 2, 4));
        first.setHealth(first.getMaxHealth() - 2);
        second.setHealth(second.getMaxHealth() - 2);
        h.runAfterDelay(5, () -> {
            shrimp.home = shrimp.blockPosition();
            h.assertTrue(CleaningStation.destination(first, h.getLevel()).equals(shrimp.home.above()), "first swimmer approaches station");
            h.assertFalse(CleaningStation.destination(second, h.getLevel()).equals(shrimp.home.above()), "second swimmer waits away from station");
            shrimp.tickCount = (100 - shrimp.getId() % 100) % 100;
            CleaningStation.tick(shrimp, h.getLevel());
            h.assertTrue(first.getHealth() == first.getMaxHealth(), "first swimmer is healed");
            h.assertTrue(second.getHealth() == second.getMaxHealth() - 2, "waiting swimmer is not healed out of turn");
            h.assertTrue(CleaningStation.destination(first, h.getLevel()) == null, "healed swimmer leaves the queue");
            h.assertTrue(CleaningStation.destination(second, h.getLevel()).equals(shrimp.home.above()), "next swimmer takes its turn");
            h.succeed();
        });
    }
}
