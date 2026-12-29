package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MotorDebitGameTest {
    private MotorDebitGameTest() {}

    @GameTest(template = "empty")
    public static void oneChargePerTurningTick(GameTestHelper h) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("createaddition")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var at = new BlockPos(2, 2, 2);
        var pos = h.absolutePos(at);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createaddition:electric_motor")));
        var motor = level.getBlockEntity(pos);
        var storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.DOWN);
        h.assertTrue(motor != null && storage != null, "motor and FE input installed");
        var rpm = motor.getClass().getMethod("setRPM", float.class);
        var tick = motor.getClass().getMethod("tick");
        var speed = motor.getClass().getMethod("getGeneratedSpeed");
        var cost = motor.getClass().getMethod("getEnergyConsumption");
        // Tick explicitly in one server callback, independent of the test structure's tick order.
        for (int i = 0; i < 16; i++) storage.receiveEnergy(1024, false);
        int start = storage.getEnergyStored();
        rpm.invoke(motor, 256f);
        tick.invoke(motor);
        int fast = (int) cost.invoke(motor);
        h.assertTrue(Math.abs((float) speed.invoke(motor)) == 256 && fast > 0, "fast start");
        h.assertTrue(storage.getEnergyStored() == start - fast, "first turn charged once");
        rpm.invoke(motor, -16f);
        tick.invoke(motor);
        int slow = (int) cost.invoke(motor);
        h.assertTrue(Math.abs((float) speed.invoke(motor)) == 16 && slow > 0, "reverse");
        int remaining = start - fast - slow;
        h.assertTrue(storage.getEnergyStored() == remaining, "running speed charged once");
        h.setBlock(at.above(), Blocks.REDSTONE_BLOCK);
        tick.invoke(motor);
        h.assertTrue((float) speed.invoke(motor) == 0 && storage.getEnergyStored() == remaining, "stop costs nothing");
        h.setBlock(at.above(), Blocks.AIR);
        tick.invoke(motor);
        h.assertTrue(storage.getEnergyStored() == remaining - slow, "restart charged once");
        h.succeed();
    }
}
