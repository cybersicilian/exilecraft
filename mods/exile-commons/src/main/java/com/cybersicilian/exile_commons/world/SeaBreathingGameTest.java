package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runtime gate for gilled residents and the ordinary land-person negative case. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SeaBreathingGameTest {
    private SeaBreathingGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void gillsPreventDrowningButHumansStillDrown(GameTestHelper helper) {
        TownspersonEntity gilled = body(helper, 2, "tidekin");
        TownspersonEntity human = body(helper, 6, "human");
        TownspersonEntity land = body(helper, 10, "mantlefolk");
        if (gilled == null || human == null || land == null) { helper.fail("could not create residents"); return; }
        helper.runAfterDelay(160, () -> {
            if (!gilled.isAlive() || gilled.getHealth() < gilled.getMaxHealth()) {
                helper.fail("gilled resident drowned");
            } else if (human.getHealth() >= human.getMaxHealth()) {
                helper.fail("human should still take drowning damage");
            } else if (land.getHealth() >= land.getMaxHealth()) {
                helper.fail("mantlefolk should still take drowning damage");
            } else helper.succeed();
            gilled.discard();
            human.discard();
            land.discard();
        });
    }

    private static TownspersonEntity body(GameTestHelper helper, int x, String species) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= 4; y++) {
            boolean water = dx == 0 && dz == 0 && y >= 2 && y <= 3;
            helper.setBlock(new BlockPos(x + dx, y, 2 + dz), water ? Blocks.WATER : Blocks.GLASS);
        }
        TownspersonEntity entity = CommonsRegistries.TOWNSPERSON.get().create(helper.getLevel());
        if (entity == null) return null;
        entity.setSpecies(species);
        entity.setNoAi(true);
        entity.setNoGravity(true);
        entity.setAirSupply(20);
        BlockPos at = helper.absolutePos(new BlockPos(x, 2, 2));
        entity.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }
}
