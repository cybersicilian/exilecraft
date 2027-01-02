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
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitFunction02GameTest {
    private FitFunction02GameTest() {}

    @GameTest(template="empty", batch="fitfunction02_grow", timeoutTicks=100)
    public static void wetOutputRefusesThenDryBedAcceptsWater(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        for (int x=-3;x<=3;x++) for (int z=-6;z<=0;z++) for (int y=-1;y<=3;y++) {
            boolean shell=x==-3 || x==3 || z==-6 || z==0 || y==-1 || y==3;
            level.setBlockAndUpdate(root.offset(x,y,z),(shell?Blocks.STONE:Blocks.AIR).defaultBlockState());
        }
        level.setBlockAndUpdate(root,Blocks.SEA_LANTERN.defaultBlockState());
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var vesselPos=root.offset(2,0,3);
        var bed=root.offset(-1,-1,-1);
        var other=root.offset(1,-1,-1);
        var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
        var player=MockPlayers.join(h,"FitFunction02Tender");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,waterPos,Direction.WEST,Role.FLUID);
            ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var vessel=FrameTool.stack("pressure_vessel",PanelGrade.STEEL);
            h.assertTrue(!vessel.isEmpty(),"missing vessel item");
            ServicePostsGameTest.use(player,vesselPos,Direction.EAST,vessel);
            h.assertTrue(vessel.isEmpty(),"vessel was not fitted");
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            h.assertTrue(energy!=null && water!=null && energy.receiveEnergy(64,false)==64
                    && water.fill(new FluidStack(Fluids.WATER,500),IFluidHandler.FluidAction.EXECUTE)==500,"stock");
            level.setBlockAndUpdate(bed,dry);
            level.setBlockAndUpdate(other,dry);
            player.setPos(panelPos.west(2).getBottomCenter());
            var link=NativeAccess.link(panel,Direction.WEST);
            h.assertTrue(link!=null && link.open() && StationTools.pick(link,DockInterlock.FUEL)!=null,"live fitted vessel");
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"survey");
            int ticket=StationPanel.currentTicket(player);
            h.runAfterDelay(6,()->{
                try {
                    var wet=dry.setValue(FarmBlock.MOISTURE,7);
                    level.setBlockAndUpdate(bed,wet);
                    level.setBlockAndUpdate(other,wet);
                    h.assertTrue(StationPanel.apply(player,ticket,"water"),"wet-bed fault not handled");
                    h.assertTrue(level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                            && level.getBlockState(other).getValue(FarmBlock.MOISTURE)==7
                            && energy.getEnergyStored()==56 && pipe.supply.water()==500,
                            "wet output spent resources or changed beds");
                    h.runAfterDelay(6,()->{
                        try {
                            level.setBlockAndUpdate(bed,dry);
                            level.setBlockAndUpdate(other,dry);
                            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"fresh survey");
                            int retry=StationPanel.currentTicket(player);
                            h.runAfterDelay(6,()->{
                                try {
                                    level.setBlockAndUpdate(bed,dry);
                                    level.setBlockAndUpdate(other,dry);
                                    int before=energy.getEnergyStored();
                                    h.assertTrue(StationPanel.apply(player,retry,"water")
                                            && !StationPanel.apply(player,retry,"water"),"water receipt or replay");
                                    h.assertTrue(level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                                            && level.getBlockState(other).getValue(FarmBlock.MOISTURE)==0
                                            && energy.getEnergyStored()==before-16 && pipe.supply.water()==250,
                                            "dry output or resource receipt incorrect");
                                    h.succeed();
                                } finally { MockPlayers.leave(player); }
                            });
                        } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
                    });
                } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
            });
        } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
    }
}
