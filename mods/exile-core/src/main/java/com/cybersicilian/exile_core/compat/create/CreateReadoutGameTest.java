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
public final class CreateReadoutGameTest {
    private CreateReadoutGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void shaftUnits(GameTestHelper h) {
        h.assertTrue(CreateReadout.shaft(0,false,false).equals("0 RPM • Drive stopped"),"stopped shaft");
        h.assertTrue(CreateReadout.shaft(-17.25f,false,true).equals("-17.25 RPM"),"signed speed");
        h.assertTrue(CreateReadout.shaft(8,false,false).equals("Below minimum speed • 8 RPM"),"speed threshold");
        h.assertTrue(CreateReadout.shaft(0,true,false).equals("Overstressed • Drive stopped"),"overload lost");
        h.assertTrue(CreateReadout.budget(16,200).equals(" • Line demand 160 W • Capacity 2 kW"),"network units");
        h.assertTrue(CreateReadout.budget(Float.NaN,0).isEmpty(),"fabricated demand");
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void nativeBlocksKeepAuthority(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        // Exercise local snapshots before a first tick. No assembly API, fuel or fixtures.
        for (String name:new String[]{"mechanical_mixer","mechanical_press","mechanical_crafter","encased_fan",
                "windmill_bearing","millstone","gantry_carriage","crushing_wheel","mechanical_piston",
                "sticky_mechanical_piston","elevator_pulley","rope_pulley","spout","fluid_tank","item_vault",
                "hand_crank","water_wheel","packager","repackager","portable_storage_interface","portable_fluid_interface",
                "depot","item_drain","redstone_requester","factory_gauge","schematic_table","weighted_ejector"}) {
            var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:"+name)).defaultBlockState();
            h.assertTrue(!state.isAir(),"unregistered "+name);
            level.setBlock(at,state,2);
            var owner=level.getBlockEntity(at);
            h.assertTrue(owner!=null,"missing entity "+name);
            var before=owner.saveWithoutMetadata(level.registryAccess());
            String first=CreateReadout.instrument(level,at,owner);
            h.assertTrue(first!=null && first.equals(CreateReadout.instrument(level,at,owner)),"unstable reading "+name);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())),"modified storage "+name);
            h.assertTrue(CreateReadout.instrument(level,at.above(),owner)==null,"wrong cell "+name);
            level.setBlock(at,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(CreateReadout.instrument(level,at,owner)==null,"stale reading "+name);
        }
        h.succeed();
    }
}
