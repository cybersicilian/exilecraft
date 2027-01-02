package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Identity and passive battery reads only; native operation requires separate tests. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EDGeneratorBatteryIdentityGameTest {
    private EDGeneratorBatteryIdentityGameTest() {}
    private record Device(String id, String owner, boolean battery) {}
    private static final Device[] DEVICES = {
        new Device("batterybox", "batteries.TileBatteryBox", true),
        new Device("lithiumbatterybox", "batteries.TileLithiumBatteryBox", true),
        new Device("carbynebatterybox", "batteries.TileCarbyneBatteryBox", true),
        new Device("coalgenerator", "generators.TileCoalGenerator", false),
        new Device("combustionchamber", "generators.TileCombustionChamber", false),
        new Device("solarpanel", "generators.TileSolarPanel", false),
        new Device("advancedsolarpanel", "generators.TileAdvancedSolarPanel", false),
        new Device("hydroelectricgenerator", "generators.TileHydroelectricGenerator", false),
        new Device("thermoelectricgenerator", "generators.TileThermoelectricGenerator", false),
        new Device("windmill", "generators.TileWindmill", false)
    };
    @GameTest(template = "empty", batch = "equipment_readout")
    public static void identitiesAndPassiveBatteryFaces(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (Device device : DEVICES) {
            var id = ResourceLocation.fromNamespaceAndPath("electrodynamics", device.id());
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(pos, state, 2);
            var tile = world.getBlockEntity(pos);
            h.assertTrue(tile != null && tile.getClass().getName().equals(
                    "electrodynamics.common.tile.electricitygrid." + device.owner()), "Wrong owner " + id);
            if (device.battery()) {
                var before = tile.saveWithoutMetadata(world.registryAccess());
                for (Direction side : Direction.values()) BatteryReadout.read(world, pos, side);
                h.assertTrue(before.equals(tile.saveWithoutMetadata(world.registryAccess())), "Battery read mutated " + id);
                h.assertTrue(BatteryReadout.read(world, pos, null) == null, "Null side " + id);
            }
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            if (device.battery()) h.assertTrue(BatteryReadout.read(world, pos, Direction.UP) == null, "Stale " + id);
        }
        h.succeed();
    }
}
