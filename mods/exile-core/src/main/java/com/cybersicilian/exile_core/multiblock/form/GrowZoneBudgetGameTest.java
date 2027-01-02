package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Budget and competing requests through the paid Grow Room service. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrowZoneBudgetGameTest {
    private GrowZoneBudgetGameTest() {}

    @GameTest(template="empty", batch="grow_zone_budget", timeoutTicks=160)
    public static void paidContactsAndCompetingWater(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        for (int x=-3;x<=3;x++) for (int z=-6;z<=0;z++) for (int y=-1;y<=3;y++) {
            boolean shell=x==-3 || x==3 || z==-6 || z==0 || y==-1 || y==3;
            level.setBlockAndUpdate(root.offset(x,y,z), (shell?Blocks.STONE:Blocks.AIR).defaultBlockState());
        }
        level.setBlockAndUpdate(root,Blocks.SEA_LANTERN.defaultBlockState());
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var bed=root.offset(-1,-1,-1);
        var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
        var top=ServicePosts.isolator(root,layout);
        var out=ServicePosts.outward(layout);
        var lamp=top.relative(out.getCounterClockWise());
        var vent=top.relative(out.getClockWise());
        var opposite=root.offset(0,0,-6);
        level.setBlockAndUpdate(opposite,Blocks.SEA_LANTERN.defaultBlockState());
        var lever=Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE,AttachFace.FLOOR);
        level.setBlockAndUpdate(lamp,lever);
        level.setBlockAndUpdate(vent,lever);
        var first=MockPlayers.join(h,"GrowBudgetFirst");
        var second=MockPlayers.join(h,"GrowBudgetSecond");
        try {
            var panel=ServicePostsGameTest.mount(h,first,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,first,waterPos,Direction.WEST,Role.FLUID);
            ServicePostsGameTest.mount(h,first,powerPos,Direction.EAST,Role.RECEIVER);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            h.assertTrue(energy!=null && water!=null && energy.receiveEnergy(128,false)==128
                    && water.fill(new FluidStack(Fluids.WATER,500),IFluidHandler.FluidAction.EXECUTE)==500,"supply");
            first.setPos(panelPos.west(2).getBottomCenter());
            second.setPos(panelPos.west(2).getBottomCenter());
            level.setBlockAndUpdate(bed,dry);
            h.assertTrue(NativeAccess.panel(first,panel,Direction.WEST) && energy.getEnergyStored()==120,"survey costs 8 FE");
            int zoneTicket=StationPanel.currentTicket(first);
            h.assertTrue(StationPanel.apply(first,zoneTicket,"zone") && panel.supply.zone==1
                    && energy.getEnergyStored()==120 && pipe.supply.water()==500,"zone change costs nothing");
            for (int i=0;i<3;i++) {
                int ticket=StationPanel.currentTicket(first);
                h.assertTrue(StationPanel.apply(first,ticket,"zone"),"cycle zone");
            }
            h.assertTrue(panel.supply.zone==0 && energy.getEnergyStored()==120,"zone wrap");
            h.runAfterDelay(6,()->{
                try {
                    int ticket=StationPanel.currentTicket(first);
                    h.assertTrue(StationPanel.apply(first,ticket,"lamps")
                            && level.getBlockState(lamp).getValue(LeverBlock.POWERED)
                            && energy.getEnergyStored()==116 && pipe.supply.water()==500,"lighting contact costs 4 FE");
                    h.runAfterDelay(6,()->{
                        try {
                            int ventTicket=StationPanel.currentTicket(first);
                            h.assertTrue(StationPanel.apply(first,ventTicket,"vent")
                                    && level.getBlockState(vent).getValue(LeverBlock.POWERED)
                                    && energy.getEnergyStored()==112 && pipe.supply.water()==500,"vent contact costs 4 FE");
                            h.runAfterDelay(6,()->{
                                try {
                                    level.setBlockAndUpdate(bed,dry);
                                    // Both tickets refer to the same live panel and bed before either request.
                                    h.assertTrue(NativeAccess.panel(first,panel,Direction.WEST),"first survey");
                                    int a=StationPanel.currentTicket(first);
                                    h.assertTrue(NativeAccess.panel(second,panel,Direction.WEST),"second survey");
                                    int b=StationPanel.currentTicket(second);
                                    h.runAfterDelay(6,()->{
                                    try {
                                    level.setBlockAndUpdate(bed,dry);
                                    h.assertTrue(bed.equals(IrrigationStation.irrigationTarget(level,root,out,0))
                                            && bed.equals(IrrigationStation.irrigationTarget(level,opposite,Direction.NORTH,3)),
                                            "opposite surveys must overlap at the bed");
                                    int before=energy.getEnergyStored();
                                    h.assertTrue(StationPanel.apply(first,a,"water"),"first request");
                                    h.assertTrue(StationPanel.apply(second,b,"water"),"second request handled");
                                    h.assertTrue(level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                                            && IrrigationStation.irrigationTarget(level,opposite,Direction.NORTH,3)==null
                                            && energy.getEnergyStored()==before-16 && pipe.supply.water()==250,
                                            "competing requests charged the same bed twice");
                                    h.succeed();
                                    } finally { MockPlayers.leave(first); MockPlayers.leave(second); }
                                    });
                                } catch (RuntimeException | Error e) { MockPlayers.leave(first); MockPlayers.leave(second); throw e; }
                            });
                        } catch (RuntimeException | Error e) { MockPlayers.leave(first); MockPlayers.leave(second); throw e; }
                    });
                } catch (RuntimeException | Error e) { MockPlayers.leave(first); MockPlayers.leave(second); throw e; }
            });
        } catch (RuntimeException | Error e) { MockPlayers.leave(first); MockPlayers.leave(second); throw e; }
    }
}
