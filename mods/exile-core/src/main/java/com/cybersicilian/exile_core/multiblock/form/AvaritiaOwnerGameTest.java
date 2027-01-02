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

/** Exercises the shared current-owner guard around the existing orientation instrument. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AvaritiaOwnerGameTest {
    private AvaritiaOwnerGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void replacedCompressorOwner(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String name : new String[]{"neutron_compressor", "dense_neutron_compressor",
                "denser_neutron_compressor", "densest_neutron_compressor"}) {
            var id = ResourceLocation.fromNamespaceAndPath("avaritia", name);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            level.setBlock(pos, state, 3);
            var old = level.getBlockEntity(pos);
            h.assertTrue(old != null, "Missing tile " + id);
            var before = old.saveWithoutMetadata(level.registryAccess());
            h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP, id, old) != null,
                    "Missing current read " + id);
            h.assertTrue(before.equals(old.saveWithoutMetadata(level.registryAccess())), "Read mutated " + id);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            var current = level.getBlockEntity(pos);
            h.assertTrue(current != null && current != old, "Replacement failed " + id);
            h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP, id, old) == null,
                    "Accepted stale owner " + id);
            h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP, id, current) != null,
                    "Rejected replacement " + id);
            h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP,
                    ResourceLocation.parse("minecraft:air"), current) == null, "Accepted wrong ID " + id);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }
}
