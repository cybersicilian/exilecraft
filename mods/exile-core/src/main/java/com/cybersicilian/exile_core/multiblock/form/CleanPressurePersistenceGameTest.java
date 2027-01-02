package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests service storage independently of room scanning and formation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CleanPressurePersistenceGameTest {
    private CleanPressurePersistenceGameTest() {}

    @GameTest(template = "empty", batch = "clean_pressure_persistence")
    public static void transientHeadAndPaidCharge(GameTestHelper h) {
        var part = new FormedPartBlockEntity(BlockPos.ZERO, Blocks.STONE.defaultBlockState());
        var supply = part.supply;
        h.assertTrue(supply.receiveEnergy(120, false) == 120, "charge setup failed");
        supply.pressure = 19;
        supply.pressureTick = 400;
        var beforeFailure = new CompoundTag();
        supply.save(beforeFailure);
        // Model the fields after a failed fresh probe; the actual probe path is tested separately.
        supply.pressure = 0;
        supply.pressureTick = 401;
        var afterFailure = new CompoundTag();
        supply.save(afterFailure);
        h.assertTrue(beforeFailure.equals(afterFailure), "transient head leaked into service storage");
        supply.pressure = 25;
        supply.pressureTick = 500;
        supply.load(afterFailure);
        h.assertTrue(supply.pressure == 0 && supply.pressureTick == 0,
                "loading restored modeled head");
        h.assertTrue(supply.getEnergyStored() == 120, "loading lost paid charge");
        supply.pressure = 25;
        supply.pressureTick = 500;
        supply.load(beforeFailure);
        h.assertTrue(supply.pressure == 0 && supply.pressureTick == 0
                && supply.getEnergyStored() == 120, "older save restored modeled head or lost charge");
        h.succeed();
    }
}
