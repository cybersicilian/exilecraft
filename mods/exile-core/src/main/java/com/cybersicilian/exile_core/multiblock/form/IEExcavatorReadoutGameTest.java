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

/** Checks native master state through the instrument route, without ticking production. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IEExcavatorReadoutGameTest {
    private IEExcavatorReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void nativeMastersOnly(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3,2,3));
        for (String path : new String[]{"excavator", "bucket_wheel"}) {
            var id = ResourceLocation.fromNamespaceAndPath("immersiveengineering", path);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(pos, state, 2);
            var owner = world.getBlockEntity(pos);
            h.assertTrue(owner != null, "Missing native master " + id);
            var before = owner.saveWithoutMetadata(world.registryAccess());
            String value = EquipmentInstruments.read(world, pos, Direction.UP, id, owner);
            h.assertTrue(value != null && (path.equals("excavator") ? value.contains("inactive")
                    : value.contains("native master present")), "Missing native state " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Observation mutated " + id);
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                    "Accepted wrong ID");
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(pos, state, 2);
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null, "Accepted stale owner");
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }
}
