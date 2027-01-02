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

/** Observations are passive and tied to the current native owner, not proof of work. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ApiaryReadoutOwnershipGameTest {
    private ApiaryReadoutOwnershipGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void nativeOwnerAndReplacement(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String path : new String[]{"bee_sorter", "centrifuge", "furnace_generator",
                "honey_generator", "gyrofuge_controller", "mellarium_base", "mellarium_controller"}) {
            var id = ResourceLocation.fromNamespaceAndPath("complicated_bees", path);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing native block " + id);
            world.setBlock(pos, state, 2);
            var owner = world.getBlockEntity(pos);
            h.assertTrue(owner != null, "Missing native owner " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            String reading = EquipmentInstruments.read(world, pos, Direction.UP, id, owner);
            h.assertTrue(reading != null && !reading.isBlank(), "Missing observation " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Observation changed " + id);
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP,
                    ResourceLocation.parse("minecraft:air"), owner) == null, "Accepted wrong identity " + id);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(pos, state, 2);
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null,
                    "Accepted replaced owner " + id);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
