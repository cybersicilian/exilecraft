package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Exercises the registered native sided handler without starting the reactor. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DwarfPortBoundaryGameTest {
    private DwarfPortBoundaryGameTest() {}

    @GameTest(template="empty", batch="dwarf_port_boundary")
    public static void nativeSidesAndSimulatedCellAccess(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:dwarf_reactor")).orElseThrow();
        world.setBlockAndUpdate(pos,block.defaultBlockState());
        var owner=world.getBlockEntity(pos);
        h.assertTrue(owner!=null && owner.getClass().getName().equals("com.crist.celestech.generador.GeneradorBE"),"native owner");
        var before=owner.saveWithoutMetadata(world.registryAccess());
        int itemSides=0;
        for (var side:Direction.values()) {
            var nativeItems=world.getCapability(Capabilities.ItemHandler.BLOCK,pos,side);
            var energy=world.getCapability(Capabilities.EnergyStorage.BLOCK,pos,side);
            h.assertTrue(DwarfReactorAccess.permits(owner,side,Role.INPUT)==(nativeItems!=null && nativeItems.getSlots()>0),"input side "+side);
            h.assertTrue(DwarfReactorAccess.permits(owner,side,Role.GENERATOR)==(energy!=null && energy.canExtract()),"energy side "+side);
            h.assertTrue(!DwarfReactorAccess.permits(owner,side,Role.RECEIVER),"unexpected receiver "+side);
            if (nativeItems==null || nativeItems.getSlots()==0) continue;
            itemSides++;
            var input=DwarfReactorAccess.items(nativeItems,true);
            var output=DwarfReactorAccess.items(nativeItems,false);
            var probe=new ItemStack(Items.STONE);
            h.assertTrue(ItemStack.matches(input.insertItem(0,probe.copy(),true),nativeItems.insertItem(0,probe.copy(),true)),"input must preserve native slot-zero simulation "+side);
            h.assertTrue(input.extractItem(0,1,true).isEmpty(),"input extracted "+side);
            h.assertTrue(ItemStack.matches(output.insertItem(0,probe.copy(),true),probe),"output inserted "+side);
            for (int slot=1;slot<nativeItems.getSlots();slot++) {
                h.assertTrue(input.getStackInSlot(slot).isEmpty() && output.getStackInSlot(slot).isEmpty(),"other slot exposed "+side);
                h.assertTrue(ItemStack.matches(input.insertItem(slot,probe.copy(),true),probe),"other slot accepted "+side);
                h.assertTrue(output.extractItem(slot,1,true).isEmpty(),"other slot extracted "+side);
            }
        }
        h.assertTrue(itemSides>0,"no native item capability available on any side");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"simulation changed native state");
        world.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        h.succeed();
    }
}
