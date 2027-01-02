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

/** Optional CelesTech must be present in the GameTest environment. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CelesTechReadoutGameTest {
    private CelesTechReadoutGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void nativeRootReadsArePassive(GameTestHelper h) {
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        for (String id : new String[] {"celestech:charger", "celestech:dark_matter_collector", "celestech:solar_panel"}) {
            var state = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(at, state, 2);
            var owner = world.getBlockEntity(at);
            h.assertTrue(owner != null, "Missing native owner " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            String first = id.endsWith("solar_panel") ? EquipmentCE12.read(world, at, Direction.UP)
                    : EquipmentCE04.read(world, at, Direction.UP);
            h.assertTrue(first != null && !first.isBlank(), "Missing native reading " + id);
            for (int i = 0; i < 8; i++) {
                String next = id.endsWith("solar_panel") ? EquipmentCE12.read(world, at, Direction.UP)
                        : EquipmentCE04.read(world, at, Direction.UP);
                h.assertTrue(first.equals(next), "Reading changed without a tick " + id);
            }
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed native data " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        h.assertTrue(EquipmentCE04.read(world, at, Direction.UP) == null, "Air accepted by CE04");
        h.assertTrue(EquipmentCE05.read(world, at, Direction.UP) == null, "Air accepted by CE05");
        h.assertTrue(EquipmentCE12.read(world, at, Direction.UP) == null, "Air accepted by CE12");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void unformedEnergyIsUnknown(GameTestHelper h) {
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        for (String id : new String[] {"celestech:drone_hangar", "celestech:energy_bank"}) {
            var state = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(at, state, 2);
            var owner = world.getBlockEntity(at);
            h.assertTrue(owner != null, "Missing native owner " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            for (Direction side : Direction.values())
                h.assertTrue(EquipmentCE05.read(world, at, side) == null, "Unformed port accepted " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed native data " + id);
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
