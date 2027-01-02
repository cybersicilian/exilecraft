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

/** Run save and resume in separate disposable GameTest worlds, using the restart fixture protocol. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore02GameTest {
    private static final BlockPos ROOT=new BlockPos(88,74,88);
    private static final BlockPos PANEL=ROOT.offset(-2,0,2), WATER=ROOT.offset(-2,0,3), POWER=ROOT.offset(2,0,2);
    private static final BlockPos BED=ROOT.offset(-1,-1,-1);
    private FitRestore02GameTest() {}

    @GameTest(template="empty",batch="fit_restore_02",timeoutTicks=100)
    public static void growRoomTwoBoots(GameTestHelper h) {
        String phase=System.getProperty("exile.test.phase","");
        boolean save=phase.equals("save");
        h.assertTrue(save || phase.equals("resume"),"dedicated restart phase required");
        var level=h.getLevel();
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(ROOT)>1024,"fixture intersects test structure");
        level.setChunkForced(5,5,true);
        level.getChunkAt(ROOT);
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null,"Grow Room drawing missing");
        var player=MockPlayers.join(h,"FitRestoreTender");
        try {
            if (save) {
                h.assertTrue(level.getBlockState(ROOT).isAir(),"not a fresh test world");
                for (int x=-3;x<=3;x++) for (int z=-6;z<=0;z++) for (int y=-1;y<=3;y++) {
                    boolean shell=x==-3 || x==3 || z==-6 || z==0 || y==-1 || y==3;
                    level.setBlockAndUpdate(ROOT.offset(x,y,z),(shell?Blocks.STONE:Blocks.AIR).defaultBlockState());
                }
                level.setBlockAndUpdate(ROOT,Blocks.SEA_LANTERN.defaultBlockState());
                var steel=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                        .orElseThrow().defaultBlockState();
                for (var offset:layout.frames()) level.setBlockAndUpdate(ROOT.offset(offset),steel);
                ServicePostsGameTest.mount(h,player,PANEL,Direction.WEST,Role.PANEL);
                ServicePostsGameTest.mount(h,player,WATER,Direction.WEST,Role.FLUID);
                ServicePostsGameTest.mount(h,player,POWER,Direction.EAST,Role.RECEIVER);
                var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,POWER,Direction.EAST);
                var water=level.getCapability(Capabilities.FluidHandler.BLOCK,WATER,Direction.WEST);
                h.assertTrue(energy!=null && water!=null && energy.receiveEnergy(64,false)==64
                        && water.fill(new FluidStack(Fluids.WATER,500),IFluidHandler.FluidAction.EXECUTE)==500,"stock setup");
            }
            h.assertTrue(level.getBlockEntity(PANEL) instanceof FormedPartBlockEntity
                    && level.getBlockEntity(WATER) instanceof FormedPartBlockEntity
                    && level.getBlockEntity(POWER) instanceof FormedPartBlockEntity,"fitted parts missing");
            var panel=(FormedPartBlockEntity)level.getBlockEntity(PANEL);
            var pipe=(FormedPartBlockEntity)level.getBlockEntity(WATER);
            var receiver=(FormedPartBlockEntity)level.getBlockEntity(POWER);
            for (var part:java.util.List.of(panel,pipe,receiver)) {
                h.assertTrue(part.fitted() && ROOT.equals(part.masterPos()) && layout.key().equals(part.nativeDesign())
                        && StationPanel.GROW.equals(part.stationFamily()),"wrong restored owner");
            }
            h.assertTrue(panel.rack().role(Direction.WEST)==Role.PANEL && pipe.rack().role(Direction.WEST)==Role.FLUID
                    && receiver.rack().role(Direction.EAST)==Role.RECEIVER,"fittings changed");
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,POWER,Direction.EAST);
            h.assertTrue(energy!=null && energy.getEnergyStored()==64 && pipe.supply.water()==500,"stock changed across restart");
            if (save) {
                level.setChunkForced(5,5,false);
                MockPlayers.leave(player);
                System.out.println("FIT02-BOOT save OK");
                h.succeed();
                return;
            }
            h.assertTrue(!panel.supply.currentSample(),"old observation survived restart");
            player.setPos(PANEL.west(2).getBottomCenter());
            var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
            level.setBlockAndUpdate(BED,dry);
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && energy.getEnergyStored()==56,"fresh survey failed");
            int ticket=StationPanel.currentTicket(player);
            h.assertTrue(ticket!=0,"missing ticket");
            h.runAfterDelay(6,()->{
                try {
                    level.setBlockAndUpdate(BED,dry);
                    h.assertTrue(StationPanel.apply(player,ticket,"water") && !StationPanel.apply(player,ticket,"water"),"receipt replay");
                    h.assertTrue(level.getBlockState(BED).getValue(FarmBlock.MOISTURE)==7
                            && energy.getEnergyStored()==40 && pipe.supply.water()==250,"restored operation or debit");
                    h.assertTrue(ROOT.equals(pipe.masterPos()) && layout.key().equals(pipe.nativeDesign()),"owner changed after operation");
                    level.setChunkForced(5,5,false);
                    System.out.println("FIT02-BOOT resume OK");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
    }
}
