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

/** Exercises stale room-service actions without changing native room authority. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrowRoomOwnershipGameTest {
    private GrowRoomOwnershipGameTest() {}

    @GameTest(template="empty", batch="grow_room_ownership")
    public static void brokenWallInvalidatesSampleUntilResurvey(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        for (int x=-3;x<=3;x++) for (int z=-6;z<=0;z++) for (int y=-1;y<=3;y++) {
            boolean shell=x==-3 || x==3 || z==-6 || z==0 || y==-1 || y==3;
            level.setBlockAndUpdate(root.offset(x,y,z),
                    (shell?Blocks.STONE:Blocks.AIR).defaultBlockState());
        }
        level.setBlockAndUpdate(root,Blocks.SEA_LANTERN.defaultBlockState());
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        var steel=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),steel);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var bed=root.offset(-1,-1,-1);
        var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
        var player=MockPlayers.join(h,"RoomEdgeTender");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,waterPos,Direction.WEST,Role.FLUID);
            var receiver=ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            h.assertTrue(energy.receiveEnergy(24,false)==24 && water.fill(new FluidStack(Fluids.WATER,500),
                    IFluidHandler.FluidAction.EXECUTE)==500,"fixture supply");
            player.setPos(panelPos.west(2).getBottomCenter());
            level.setBlockAndUpdate(bed,dry);
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && panel.supply.currentSample(),"live sample");
            var breach=root.offset(0,1,-6);
            level.removeBlock(breach,false);
            h.assertTrue(!panel.supply.currentSample(),"broken enclosure retained a sample");
            level.setBlockAndUpdate(breach,Blocks.STONE.defaultBlockState());
            h.assertTrue(!panel.supply.currentSample(),"repair revived the old sample");
            h.runAfterDelay(6,()->{
                try {
                    h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST)
                            && panel.supply.currentSample(),"fresh survey did not restore ownership");
                    // Remove the unfitted crossbar, leaving the room and its paid fittings intact.
                    var crossbar=root.offset(0,2,3);
                    h.assertTrue(level.getBlockState(crossbar).equals(steel),"unexpected crossbar");
                    var contact=NativeAccess.link(panel,Direction.WEST);
                    h.assertTrue(contact!=null && contact.open(),"missing original service link");
                    int paid=receiver.supply.getEnergyStored();
                    level.removeBlock(crossbar,false);
                    h.assertTrue(!contact.open() && !panel.supply.currentSample(),"broken service frame retained reading");
                    level.setBlockAndUpdate(crossbar,steel);
                    h.assertTrue(NativeAccess.link(panel,Direction.WEST)!=null,"repair failed to restore the frame");
                    h.assertTrue(!panel.supply.currentSample(),"frame repair replayed a former sample");
                    h.assertTrue(receiver.supply.getEnergyStored()==paid && pipe.supply.water()==500,
                            "checking the interrupted link consumed supplies");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error ex) {
            MockPlayers.leave(player);
            throw ex;
        }
    }
}
