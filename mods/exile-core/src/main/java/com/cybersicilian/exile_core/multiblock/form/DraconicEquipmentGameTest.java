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

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DraconicEquipmentGameTest {
    private DraconicEquipmentGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void storageAndUnsupportedOwners(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String name : new String[]{"crafting_core", "energy_core", "energy_pylon", "reactor_core"}) {
            var id = ResourceLocation.parse("draconicevolution:" + name);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + name);
            world.setBlock(pos, state, 2);
            var owner = world.getBlockEntity(pos);
            h.assertTrue(owner != null, "Missing owner " + name);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            var reading = EquipmentInstruments.read(world, pos, Direction.UP, id, owner);
            if (name.equals("crafting_core")) {
                h.assertTrue("Fusion core • Idle".equals(reading), "Fusion dispatch changed");
            } else if (name.equals("energy_core")) {
                h.assertTrue(reading != null && reading.startsWith("Energy core • Structure "), "Missing validity reading");
            } else {
                h.assertTrue(reading == null, "Unsupported owner yielded a reading");
            }
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed " + name);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(pos, state, 2);
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null, "Accepted stale " + name);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
