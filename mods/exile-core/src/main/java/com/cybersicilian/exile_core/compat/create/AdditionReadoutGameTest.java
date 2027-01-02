package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AdditionReadoutGameTest {
    private AdditionReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void portableEnergyLocalObservation(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createaddition:portable_energy_interface"));
        h.assertTrue(block!=Blocks.AIR,"portable energy interface missing");
        level.setBlock(pos,block.defaultBlockState(),2);
        var owner=level.getBlockEntity(pos);
        h.assertTrue(owner!=null,"portable energy owner missing");
        var before=owner.saveWithoutMetadata(level.registryAccess());
        String expected=CreateReadout.instrument(level,pos,owner);
        h.assertTrue(expected!=null && expected.equals(AddonKineticReadout.instrument(level,pos,owner)),"local portable observation missing");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())),"observation changed owner");
        h.assertTrue(AddonKineticReadout.instrument(level,pos.above(),owner)==null,"wrong cell accepted");
        level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
        h.assertTrue(AddonKineticReadout.instrument(level,pos,owner)==null,"stale owner accepted");
        var other=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:portable_storage_interface"));
        h.assertTrue(other!=Blocks.AIR,"Create portable interface missing");
        level.setBlock(pos,other.defaultBlockState(),2);
        var otherOwner=level.getBlockEntity(pos);
        h.assertTrue(otherOwner!=null,"Create portable owner missing");
        h.assertTrue(AddonKineticReadout.instrument(level,pos,otherOwner)==null,"unrelated addon route changed");
        h.succeed();
    }
}
