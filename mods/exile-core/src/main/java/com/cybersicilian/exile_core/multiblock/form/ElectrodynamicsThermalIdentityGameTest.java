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

/** Identity and passive-read regression only; native processing is not exercised. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ElectrodynamicsThermalIdentityGameTest {
    private ElectrodynamicsThermalIdentityGameTest() {}

    @GameTest(template = "empty", batch = "electrodynamics_thermal_identity")
    public static void advancedManipulatorOwner(GameTestHelper h) {
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        var id = ResourceLocation.parse("electrodynamics:advancedthermoelectricmanipulator");
        var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
        world.setBlock(at, block.defaultBlockState(), 2);
        var owner = world.getBlockEntity(at);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "electrodynamics.common.tile.pipelines.gas.gastransformer.thermoelectricmanipulator.TileAdvancedThermoelectricManipulator"),
                "Wrong advanced manipulator owner");
        var before = owner.saveWithoutMetadata(world.registryAccess());
        h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP, id, owner) == null,
                "Unexpected manipulator reading");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed manipulator");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "electrodynamics_thermal_identity")
    public static void furnaceTiersKeepDistinctOwners(GameTestHelper h) {
        String prefix = "electrodynamics.common.tile.machines.";
        String[][] machines = {
            {"electricarcfurnace", prefix + "arcfurnace.TileElectricArcFurnace"},
            {"electricarcfurnacedouble", prefix + "arcfurnace.TileElectricArcFurnaceDouble"},
            {"electricarcfurnacetriple", prefix + "arcfurnace.TileElectricArcFurnaceTriple"},
            {"electricfurnace", prefix + "furnace.TileElectricFurnace"},
            {"electricfurnacedouble", prefix + "furnace.TileElectricFurnaceDouble"},
            {"electricfurnacetriple", prefix + "furnace.TileElectricFurnaceTriple"}
        };
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        for (String[] machine : machines) {
            var id = ResourceLocation.fromNamespaceAndPath("electrodynamics", machine[0]);
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            world.setBlock(at, block.defaultBlockState(), 2);
            var owner = world.getBlockEntity(at);
            h.assertTrue(owner != null && owner.getClass().getName().equals(machine[1]), "Wrong owner: " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            // An unsupported diagnostic must neither invent a reading nor alter native state.
            h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP, id, owner) == null,
                    "Unexpected thermal reading: " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(at, block.defaultBlockState(), 2);
            h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP, id, owner) == null,
                    "Accepted replaced owner: " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
