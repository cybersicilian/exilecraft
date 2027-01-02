package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Mod-loaded binding and local observation fixture; not evidence until run. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CasingWorkingHeadGameTest {
    private CasingWorkingHeadGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void workingHeads(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        String[] materials={"brass","copper","creative","industrial_iron","railway",
                "refined_radiance","shadow_steel","weathered_iron","zinc"};
        String[] heads={"press","mixer","mechanical_saw","mechanical_drill","deployer"};
        for (String material:materials) for (String head:heads) {
            var id=ResourceLocation.parse("createcasing:"+material+"_"+head);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir() && CasingWorkingHeadReadout.supports(id),"missing "+id);
            world.setBlock(pos,state,2);
            var owner=world.getBlockEntity(pos);
            h.assertTrue(owner instanceof KineticBlockEntity && CasingWorkingHeadReadout.nativeType(id,owner),"wrong native entity "+id);
            var before=owner.saveWithoutMetadata(world.registryAccess());
            var reading=CasingWorkingHeadReadout.read(world,pos,id,owner);
            h.assertTrue(reading!=null && reading.equals(CasingWorkingHeadReadout.read(world,pos,id,owner)),"read "+id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"mutation "+id);
            world.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(CasingWorkingHeadReadout.read(world,pos,id,owner)==null,"stale "+id);
        }
        h.assertTrue(!CasingWorkingHeadReadout.supports(ResourceLocation.parse("createcasing:brass_mechanical_harvester")),"harvester");
        h.assertTrue(!CasingWorkingHeadReadout.supports(ResourceLocation.parse("create:brass_press")),"namespace");
        h.succeed();
    }
}
