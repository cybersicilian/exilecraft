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
public final class ManifoldReadoutGameTest {
    private ManifoldReadoutGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void localSnapshots(GameTestHelper h) throws ReflectiveOperationException {
        h.assertTrue(ManifoldReadout.machine(-2)==null && ManifoldReadout.machine(-1).contains("no local pending")
                && ManifoldReadout.machine(0).contains("stalled")
                && ManifoldReadout.machine(37).contains("37 ticks"), "Machine pending-work boundaries");
        h.assertTrue(ManifoldReadout.lab(-1,false)==null && ManifoldReadout.lab(3,true).contains("3 entries")
                && ManifoldReadout.lab(3,true).contains("processing yes")
                && ManifoldReadout.lab(0,false).contains("processing no"), "Lab snapshot boundaries");
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String name:new String[]{"machine","lab"}) {
            var id=ResourceLocation.fromNamespaceAndPath("manifold",name);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir() && EquipmentInstruments.supports("manifold"),"Missing " + id);
            world.setBlock(pos,state,2);
            var owner=world.getBlockEntity(pos);
            h.assertTrue(owner!=null,"Missing owner " + id);
            var before=owner.saveWithoutMetadata(world.registryAccess());
            String first=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
            String second=EquipmentInstruments.read(world,pos,Direction.DOWN,id,owner);
            h.assertTrue(first!=null && first.equals(second) && first.contains("local"),"Missing local snapshot " + id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Read changed " + id);
            if (name.equals("machine")) {
                // Restore a paid, power-paused batch; observing it must not resume or consume it.
                Object machine=owner.getClass().getMethod("getFactoryComponent").invoke(owner);
                h.assertTrue(machine!=null,"Missing machine component");
                Class<?> type=machine.getClass();
                type.getMethod("setPowered",boolean.class).invoke(machine,false);
                int[] inputs=(int[])type.getMethod("getInputCounts").invoke(machine);
                int[] outputs=(int[])type.getMethod("getOutputCounts").invoke(machine);
                type.getMethod("restoreWork",int[].class,int[].class,long.class).invoke(machine,inputs,outputs,37L);
                String paused=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
                h.assertTrue(paused!=null && paused.contains("37 ticks"),"Missing paused paid batch");
                h.assertTrue(Long.valueOf(37).equals(type.getMethod("remainingWork").invoke(machine))
                        && Boolean.FALSE.equals(type.getMethod("isPowered").invoke(machine)),"Read changed paused batch");
            }
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                    "Accepted wrong id");
            world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            world.setBlock(pos,state,2);
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null,"Accepted replaced owner");
            world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }
}
