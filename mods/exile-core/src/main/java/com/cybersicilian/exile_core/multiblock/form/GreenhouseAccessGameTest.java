package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.greenhouse.GreenhouseStation;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The marker can outlive its stove. Neither a paid panel nor a cached supply may follow a replacement. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GreenhouseAccessGameTest {
    @GameTest(template="annex20",batch="exile_machine_frame",timeoutTicks=160)
    public static void greenhouseAccess(GameTestHelper h) {
        var level=h.getLevel();
        var center=new BlockPos(8,3,9);
        var stove=h.absolutePos(center);
        var pattern=MultiblockTable.INSTANCE.get(ResourceLocation.parse("exile_core:greenhouse_5x5"))
                .orElseThrow().pattern();
        TestMultiblocks.build(level,pattern,stove);
        var bed=stove.offset(0,-1,-1);
        var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
        level.setBlockAndUpdate(bed,dry);
        level.setBlockAndUpdate(bed.above(),Blocks.WHEAT.defaultBlockState());
        h.assertTrue(FormGameTest.strikeAt(h,center.offset(-1,0,-2),FormGameTest.hammer())==FormService.Outcome.FORMED,
                "original greenhouse must form on its own");
        var root=stove.south();
        level.setBlockAndUpdate(root.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(root,Blocks.GREEN_CARPET.defaultBlockState());
        h.assertTrue(GreenhouseStation.valid(level,root,Direction.SOUTH)
                && bed.equals(GreenhouseStation.target(level,root,Direction.SOUTH,0)),"stove or near-left bed");
        h.assertTrue(!GreenhouseStation.valid(level,root,Direction.NORTH), "wrong stove face must not attach");
        level.setBlockAndUpdate(root.above(),Blocks.STONE.defaultBlockState());
        h.assertTrue(!GreenhouseStation.valid(level,root,Direction.SOUTH), "blocked maintenance marker must not attach");
        level.removeBlock(root.above(),false);
        h.assertTrue(GreenhouseStation.valid(level,root,Direction.SOUTH), "cleared marker must recover");
        var layout=NativeFrames.get(StationPanel.GREENHOUSE+ServicePosts.SUFFIX+"/0");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var delta:layout.frames()) level.setBlockAndUpdate(root.offset(delta),frame);
        var panelAt=root.offset(-2,0,2);
        var pipeAt=root.offset(-2,0,3);
        var motorAt=root.offset(2,0,2);
        var player=MockPlayers.join(h,"HouseKeeper");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelAt,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,pipeAt,Direction.WEST,Role.FLUID);
            ServicePostsGameTest.mount(h,player,motorAt,Direction.EAST,Role.RECEIVER);
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,motorAt,Direction.EAST);
            var tank=level.getCapability(Capabilities.FluidHandler.BLOCK,pipeAt,Direction.WEST);
            var pay=IFluidHandler.FluidAction.EXECUTE;
            h.assertTrue(power!=null && tank!=null && power.receiveEnergy(64,false)==64
                    && tank.fill(new FluidStack(Fluids.WATER,500),pay)==500,"station supply");
            var lease=NativeAccess.link(panel,Direction.WEST);
            player.setPos(panelAt.west(2).getBottomCenter());
            h.assertTrue(lease!=null && NativeAccess.panel(player,panel,Direction.WEST)
                    && power.getEnergyStored()==56,"metered panel read");
            int first=StationPanel.currentTicket(player);
            player.getAbilities().mayBuild=false;
            h.assertTrue(first!=0 && !StationPanel.apply(player,first,"zone") && panel.supply.zone==0,
                    "permission revoked while open");
            player.getAbilities().mayBuild=true;
            h.assertTrue(!StationPanel.apply(player,first,"zone") && NativeAccess.panel(player,panel,Direction.WEST)
                    && power.getEnergyStored()==56,"replay or duplicate observation payment");
            int ticket=StationPanel.currentTicket(player);
            h.runAfterDelay(6,()->{
                try {
                    level.setBlockAndUpdate(bed,dry);
                    h.assertTrue(StationPanel.apply(player,ticket,"water") && !StationPanel.apply(player,ticket,"water")
                            && level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                            && power.getEnergyStored()==40 && pipe.supply.water()==250 && panel.supply.currentSample(),
                            "irrigation must debit once");
                    int stale=StationPanel.currentTicket(player);
                    var original=level.getBlockEntity(stove);
                    var saved=original.saveWithFullMetadata(level.registryAccess());
                    var replacement=BlockEntity.loadStatic(stove,level.getBlockState(stove),saved,level.registryAccess());
                    h.assertTrue(stale!=0 && replacement!=null && original==lease.controller(),"missing stove identity");
                    level.removeBlockEntity(stove);
                    level.setBlockEntity(replacement);
                    var next=NativeAccess.link(panel,Direction.WEST);
                    h.assertTrue(next!=null && next.controller()==replacement && !lease.open()
                            && !lease.target().matches(next) && !panel.supply.currentSample(),
                            "marker must expose a new controller only to new sessions");
                    h.assertTrue(!StationPanel.apply(player,stale,"zone") && panel.supply.zone==0
                            && power.receiveEnergy(8,false)==0 && tank.fill(new FluidStack(Fluids.WATER,250),pay)==0,
                            "stale session or capabilities followed a replacement");
                    var electric=level.getCapability(Capabilities.EnergyStorage.BLOCK,motorAt,Direction.EAST);
                    var renewed=level.getCapability(Capabilities.FluidHandler.BLOCK,pipeAt,Direction.WEST);
                    h.assertTrue(electric!=null && renewed!=null && electric.getEnergyStored()==40
                            && pipe.supply.water()==250 && electric.receiveEnergy(8,false)==8
                            && renewed.fill(new FluidStack(Fluids.WATER,250),pay)==250,"lost or duplicated station stock");
                    level.removeBlock(root,false);
                    h.assertTrue(!next.open() && electric.receiveEnergy(8,false)==0
                            && level.getBlockEntity(stove)==replacement,"removing the marker must isolate only the stand");
                    var fee=FacadeItem.stack(Role.PANEL,PanelGrade.STEEL).getItem();
                    int before=player.getInventory().countItem(fee);
                    ServicePostsGameTest.use(player,panelAt,Direction.WEST,FormGameTest.hammer());
                    h.assertTrue(player.getInventory().countItem(fee)==before+1
                            && !MachineFrame.staged(level.getBlockState(panelAt)),"disconnected panel recovery");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error e) {
            MockPlayers.leave(player);
            throw e;
        }
    }
}
