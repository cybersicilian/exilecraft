package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runtime gates for the Carcini resident body and pre-species saves. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarciniGameTest {
    private CarciniGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void shellfolkSaveAndBreathe(GameTestHelper helper) {
        TownspersonEntity original = CommonsRegistries.TOWNSPERSON.get().create(helper.getLevel());
        TownspersonEntity restored = CommonsRegistries.TOWNSPERSON.get().create(helper.getLevel());
        if (original == null || restored == null) { helper.fail("could not create residents"); return; }
        original.setSpecies("crustfolk");
        CompoundTag saved = new CompoundTag();
        original.addAdditionalSaveData(saved);
        restored.readAdditionalSaveData(saved);
        if (!"crustfolk".equals(restored.species())) { helper.fail("species did not round-trip"); return; }
        restored.readAdditionalSaveData(new CompoundTag());
        if (!"human".equals(restored.species())) { helper.fail("old save did not fall back to human"); return; }
        restored.setSpecies("crustfolk");
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= 4; y++) {
            boolean water = dx == 0 && dz == 0 && y >= 2 && y <= 3;
            helper.setBlock(new BlockPos(3 + dx, y, 3 + dz), water ? Blocks.WATER : Blocks.GLASS);
        }
        restored.setNoAi(true);
        restored.setNoGravity(true);
        restored.setAirSupply(20);
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        restored.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        helper.getLevel().addFreshEntity(restored);
        helper.runAfterDelay(160, () -> {
            if (!restored.isAlive() || restored.getHealth() < restored.getMaxHealth()) helper.fail("Carcini drowned");
            else helper.succeed();
            restored.discard();
        });
    }
}
