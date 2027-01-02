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

/** Exercises the observation boundary, not native formation or mineral production. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IEOreReadoutGameTest {
    private IEOreReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void drillMasterObservation(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var id=ResourceLocation.parse("immersiveengineering:sample_drill");
        var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(),"Missing sample drill");
        world.setBlock(pos,state,2);
        var owner=world.getBlockEntity(pos);
        h.assertTrue(owner!=null,"Missing sample drill entity");
        var before=owner.saveWithoutMetadata(world.registryAccess());
        String read=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
        h.assertTrue(read!=null && read.contains("progress") && read.contains("sample incomplete"),
                "Missing fresh master progress");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Read changed drill");
        h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                "Accepted wrong identity");
        world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        world.setBlock(pos,state,2);
        h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null,"Accepted replaced owner");
        h.succeed();
    }

    @GameTest(template="empty", batch="equipment_readout")
    public static void wheelAndExcavatorDoNotInventReadings(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String path:new String[]{"bucket_wheel","excavator"}) {
            var id=ResourceLocation.fromNamespaceAndPath("immersiveengineering",path);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing "+id);
            world.setBlock(pos,state,2);
            var owner=world.getBlockEntity(pos);
            var before=owner==null ? null : owner.saveWithoutMetadata(world.registryAccess());
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null,
                    "Invented native observation for "+id);
            h.assertTrue(owner==null || before.equals(owner.saveWithoutMetadata(world.registryAccess())),
                    "Read changed "+id);
            world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }
}
