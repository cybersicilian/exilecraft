package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Binding checks for the pinned jars. No permissions granted to a simulated viewer. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MachineReadoutGameTest {
    private MachineReadoutGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void boundedAndAccessible(GameTestHelper h) {
        var text="Input empty • 2 kJ / 4 kJ • 250 / 1000 mB • 53 ticks • Output full";
        var shortList=MachineReadout.lines(text,Items.IRON_INGOT,3);
        h.assertTrue(shortList.size()==3 && shortList.get(0).icon().is(Items.HOPPER)
                && shortList.get(1).icon().is(Items.LIGHTNING_ROD)
                && shortList.get(2).icon().is(Items.BUCKET),"icons or room limit");
        var list=MachineReadout.lines(text,Items.IRON_INGOT,8);
        h.assertTrue(list.size()==5 && list.get(3).icon().is(Items.CLOCK)
                && list.get(4).icon().is(Items.REDSTONE_TORCH)
                && list.get(4).value().getString().equals("Output full"),"lost fault label");
        h.assertTrue(MachineReadout.lines(text.repeat(8),Items.AIR,18).size()==8,"packet limit");
        h.assertTrue(MachineReadout.lines(text,Items.AIR,0).isEmpty(),"native figures displaced");
        h.assertTrue(GaugeScale.energy(50,100).equals(EnergyUnits.joules(50)+" / "+EnergyUnits.joules(100)),
                "energy reported as a rate");
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void standaloneAndReplaced(GameTestHelper h) {
        var world=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        for (String id:new String[]{"oritech:pipe_booster_block","oritech:laser_arm_block","oritech:accelerator_ring",
                "celestech:foundry_core","celestech:gravitational_collapser","celestech:giant_crucible",
                "celestech:neutron_stabilizer","celestech:penrose_engine","celestech:implant_table",
                "celestech:implant_table_2","celestech:implant_table_3",
                "celestech:implant_table_4","celestech:implant_table_5"}) {
            var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
            h.assertTrue(!state.isAir(),"missing pinned ID "+id);
            world.setBlock(at,state,2);
            var be=world.getBlockEntity(at);
            var before=be==null?null:be.saveWithoutMetadata(world.registryAccess());
            var first=NativeRoutes.instrument(world,at,Direction.NORTH,id);
            var second=NativeRoutes.instrument(world,at,Direction.NORTH,id);
            h.assertTrue(first!=null && first.equals(second),"unavailable or unstable reading "+id);
            if (id.startsWith("celestech:implant_table")) {
                int tier=id.endsWith("implant_table") ? 1 : Integer.parseInt(id.substring(id.length()-1));
                h.assertTrue(first.startsWith("Implant table tier "+tier+" · "),"wrong tier "+id);
                h.assertTrue(NativeRoutes.instrument(world,at,null,id)==null,"null side accepted "+id);
                h.assertTrue(NativeRoutes.instrument(world,at,Direction.NORTH,"celestech:implant_table_6")==null,
                        "wrong family accepted "+id);
            }
            h.assertTrue(be==null || before.equals(be.saveWithoutMetadata(world.registryAccess())),"read changed state "+id);
            world.setBlock(at,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(NativeRoutes.instrument(world,at,Direction.NORTH,id)==null,"stale reading "+id);
        }
        h.succeed();
    }
}
