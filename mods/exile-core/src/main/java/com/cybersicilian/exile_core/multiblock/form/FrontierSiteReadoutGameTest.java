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
public final class FrontierSiteReadoutGameTest {
    private FrontierSiteReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void visibleStates(GameTestHelper h) {
        var world = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        for (String path : new String[]{"casting_ladle", "casting_stone", "weighing_altar"}) {
            var id = ResourceLocation.fromNamespaceAndPath("exile_frontier", path);
            var block = BuiltInRegistries.BLOCK.get(id);
            h.assertTrue(block != Blocks.AIR, "Missing " + id);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                world.setBlock(at, state, 2);
                var owner = world.getBlockEntity(at);
                String reading = EquipmentInstruments.read(world, at, Direction.UP, id, owner);
                h.assertTrue(reading != null && !reading.isBlank(), "Missing state " + state);
                h.assertTrue(world.getBlockState(at) == state && world.getBlockEntity(at) == owner,
                        "Read changed target " + state);
                h.assertTrue(EquipmentInstruments.read(world, at, null, id, owner) == null,
                        "Null side accepted");
                h.assertTrue(EquipmentInstruments.read(world, at, Direction.UP,
                        ResourceLocation.parse("minecraft:air"), owner) == null, "Wrong id accepted");
            }
            world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
