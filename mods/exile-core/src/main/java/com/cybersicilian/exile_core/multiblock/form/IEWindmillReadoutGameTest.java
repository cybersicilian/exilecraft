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
public final class IEWindmillReadoutGameTest {
    private IEWindmillReadoutGameTest() {}
    @GameTest(template="empty",batch="equipment_readout")
    public static void windmillObservation(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3,2,3));
        var id = ResourceLocation.parse("immersiveengineering:windmill");
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(), "Missing windmill");
        world.setBlock(pos,state,2);
        var owner = world.getBlockEntity(pos);
        h.assertTrue(owner!=null, "Missing windmill owner");
        var before = owner.saveWithoutMetadata(world.registryAccess());
        String reading = EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
        h.assertTrue(reading!=null && reading.startsWith("Windmill • Native turn speed "), "Missing speed");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Observation changed windmill");
        world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        world.setBlock(pos,state,2);
        h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null, "Accepted replaced owner");
        world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        h.succeed();
    }
}
