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

/** Registry-block boundary only; real formation and production need an in-world test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IEBlastReadoutGameTest {
    private IEBlastReadoutGameTest() {}
    @GameTest(template="empty", batch="equipment_readout")
    public static void passiveRegistryBlocks(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String path:new String[]{"blast_furnace","advanced_blast_furnace"}) {
            var id=ResourceLocation.fromNamespaceAndPath("immersiveengineering",path);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing "+id);
            world.setBlock(pos,state,2);
            var owner=world.getBlockEntity(pos);
            var before=owner==null ? null : owner.saveWithoutMetadata(world.registryAccess());
            var first=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
            var second=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
            h.assertTrue(java.util.Objects.equals(first,second),"Unstable observation "+id);
            h.assertTrue(owner==null || before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Read changed "+id);
            h.assertTrue(IEBlastReadout.read(world,pos,null)==null,"Accepted null side");
            world.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(IEBlastReadout.read(world,pos,Direction.UP)==null,"Accepted replacement");
        }
        h.succeed();
    }
}
