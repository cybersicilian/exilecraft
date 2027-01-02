package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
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

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProofBoundary02GameTest {
    private ProofBoundary02GameTest() {}

    @GameTest(template="empty", batch="proof_boundary_02", timeoutTicks=100)
    public static void isolatedWaterTicketPreservesStock(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        for (int x=-3;x<=3;x++) for (int z=-6;z<=0;z++) for (int y=-1;y<=3;y++) {
            boolean shell=x==-3 || x==3 || z==-6 || z==0 || y==-1 || y==3;
            level.setBlockAndUpdate(root.offset(x,y,z), (shell?Blocks.STONE:Blocks.AIR).defaultBlockState());
        }
        level.setBlockAndUpdate(root,Blocks.SEA_LANTERN.defaultBlockState());
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null && StationPanel.valid(level,root,layout),"invalid grow room");
        var grade=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),grade);
        var bed=root.offset(-1,-1,-1);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var player=MockPlayers.join(h,"BoundaryTender");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,waterPos,Direction.WEST,Role.FLUID);
            var receiver=ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            h.assertTrue(power!=null && water!=null,"missing native supply");
            h.assertTrue(water.fill(new FluidStack(Fluids.WATER,500),IFluidHandler.FluidAction.EXECUTE)==500
                    && power.receiveEnergy(64,false)==64,"supply fixture failed");
            var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
            level.setBlockAndUpdate(bed,dry);
            player.setPos(panelPos.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && power.getEnergyStored()==56,
                    "paid survey failed");
            int ticket=StationPanel.currentTicket(player);
            h.assertTrue(ticket!=0,"missing ticket");
            h.runAfterDelay(6,()->{
                try {
                    level.setBlockAndUpdate(bed,dry);
                    h.assertTrue(bed.equals(IrrigationStation.irrigationTarget(level,root,Direction.SOUTH,0)),
                            "dry bed unavailable before stop");
                    var isolator=ServicePosts.isolator(root,layout);
                    h.assertTrue(level.isEmptyBlock(isolator),"isolator obstructed");
                    var beforePower=new CompoundTag();
                    var beforeWater=new CompoundTag();
                    receiver.supply.save(beforePower);
                    pipe.supply.save(beforeWater);
                    level.setBlockAndUpdate(isolator,Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE,AttachFace.FLOOR).setValue(LeverBlock.POWERED,true));
                    h.assertTrue(!StationSignal.permits(level,root,layout),"isolator did not stop service");
                    h.assertTrue(!StationPanel.apply(player,ticket,"water"),"stopped ticket accepted");
                    var afterPower=new CompoundTag();
                    var afterWater=new CompoundTag();
                    receiver.supply.save(afterPower);
                    pipe.supply.save(afterWater);
                    h.assertTrue(beforePower.equals(afterPower) && beforeWater.equals(afterWater)
                            && receiver.supply.getEnergyStored()==56 && pipe.supply.water()==500
                            && level.getBlockState(bed).equals(dry),"stopped action changed protected state");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error ex) {
            MockPlayers.leave(player);
            throw ex;
        }
    }
}
