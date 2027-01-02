package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Paid external diagnostics only; never injects or operates a native particle. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BeamStationCycleGameTest {
    private BeamStationCycleGameTest() {}

    private static FormedPartBlockEntity mount(GameTestHelper h, ServerPlayer player, BlockPos pos, Direction face, Role role) {
        var fitting=FacadeItem.stack(role,PanelGrade.DURATIUM);
        ServicePostsGameTest.use(player,pos,face,fitting);
        h.assertTrue(fitting.isEmpty(), "fitting was not paid: "+role);
        var part=(FormedPartBlockEntity)h.getLevel().getBlockEntity(pos);
        h.assertTrue(part!=null && part.fitted() && part.rack().role(face)==role, "wrong fitting: "+role);
        return part;
    }

    @GameTest(template="empty", batch="beam_station_cycle")
    public static void regulatedScanRecovery(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech required");
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(7,2,4));
        var layout=NativeFrames.get(StationPanel.ORBIT+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null && layout.service(), "missing station layout");
        var out=ServicePosts.outward(layout);
        var controller=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(StationPanel.ORBIT)).orElseThrow()
                .defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,out);
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:duratium_machine_frame"))
                .orElseThrow().defaultBlockState();
        level.setBlockAndUpdate(root,controller);
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame);
        var panelPos=root.south(3).west(2);
        var inputPos=root.south(3).east(2);
        var regulatorPos=root.south(4).east(2);
        var brokenPos=root.south(4).west(2);
        var player=MockPlayers.join(h,"BeamCycle");
        try {
            var panel=mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var input=mount(h,player,inputPos,Direction.EAST,Role.RECEIVER);
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,inputPos,Direction.EAST);
            h.assertTrue(power!=null, "no independent power input");
            player.setPos(panelPos.west(2).getBottomCenter());
            var link=NativeAccess.link(panel,Direction.WEST);
            h.assertTrue(link!=null && StationTools.pick(link,StationTools.REGULATOR)==null, "unexpected regulator");
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && panel.supply.sample==-1
                    && input.supply.getEnergyStored()==0, "unpowered scan charged or sampled");
            var regulator=FrameTool.stack("efficiency_regulator",PanelGrade.DURATIUM);
            h.assertTrue(!regulator.isEmpty(), "missing regulator fixture");
            ServicePostsGameTest.use(player,regulatorPos,Direction.EAST,regulator);
            h.assertTrue(regulator.isEmpty(), "regulator not paid and mounted");
            player.setPos(panelPos.west(2).getBottomCenter());
            var row=StationTools.pick(link,StationTools.REGULATOR);
            h.assertTrue(row!=null, "mounted regulator not selected");
            var part=(FormedPartBlockEntity)level.getBlockEntity(regulatorPos);
            long before=part.rack().worked(Direction.EAST);
            int first=StationTools.scanCost(level,row,24);
            h.assertTrue(first>0 && first<24 && power.receiveEnergy(first-1,false)==first-1, "initial budget");
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && panel.supply.sample==-1
                    && input.supply.getEnergyStored()==first-1 && part.rack().worked(Direction.EAST)==before,
                    "insufficient supply changed scan or regulator");
            int faultTicket=StationPanel.currentTicket(player);
            h.assertTrue(faultTicket!=0 && !StationPanel.apply(player,faultTicket,"water")
                    && input.supply.getEnergyStored()==first-1 && part.rack().worked(Direction.EAST)==before,
                    "unsupported action spent supply or work");
            h.assertTrue(power.receiveEnergy(1,false)==1 && NativeAccess.panel(player,panel,Direction.WEST), "restored scan unavailable");
            h.assertTrue(input.supply.getEnergyStored()==0 && panel.supply.sample==0
                    && part.rack().worked(Direction.EAST)==before+24, "paid regulated scan incorrect");
            var isolator=ServicePosts.isolator(root,layout);
            level.setBlockAndUpdate(isolator,Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE,AttachFace.FLOOR)
                    .setValue(LeverBlock.POWERED,true));
            h.assertTrue(!NativeAccess.panel(player,panel,Direction.WEST) && power.receiveEnergy(24,false)==0
                    && input.supply.getEnergyStored()==0 && part.rack().worked(Direction.EAST)==before+24,
                    "isolated station accepted work or supply");
            level.removeBlock(isolator,false);
            level.removeBlock(brokenPos,false);
            h.assertTrue(!NativeAccess.panel(player,panel,Direction.WEST) && power.receiveEnergy(24,false)==0
                    && part.rack().worked(Direction.EAST)==before+24, "broken geometry accepted work");
            level.setBlockAndUpdate(brokenPos,frame);
            h.runAfterDelay(6,()->{
                try {
                    var restored=NativeAccess.link(panel,Direction.WEST);
                    h.assertTrue(restored!=null, "repaired link missing");
                    var live=StationTools.pick(restored,StationTools.REGULATOR);
                    h.assertTrue(live!=null, "repaired station did not reconnect");
                    int second=StationTools.scanCost(level,live,24);
                    h.assertTrue(power.receiveEnergy(second,false)==second && NativeAccess.panel(player,panel,Direction.WEST),
                            "repaired station did not accept supply and scan");
                    h.assertTrue(input.supply.getEnergyStored()==0 && panel.supply.sample==0
                            && part.rack().worked(Direction.EAST)==before+48, "recovery charged or recorded incorrectly");
                    h.assertTrue(part.rack().adjust(Direction.EAST,part.rack().revision(Direction.EAST),false,
                            part.rack().priority(Direction.EAST),part.rack().channel(Direction.EAST)), "disable regulator failed");
                    h.runAfterDelay(6,()->{
                        try {
                            var unregulated=NativeAccess.link(panel,Direction.WEST);
                            h.assertTrue(unregulated!=null && StationTools.pick(unregulated,StationTools.REGULATOR)==null,
                                    "disabled regulator still selected");
                            h.assertTrue(power.receiveEnergy(24,false)==24 && NativeAccess.panel(player,panel,Direction.WEST),
                                    "unregulated scan unavailable");
                            h.assertTrue(input.supply.getEnergyStored()==0 && panel.supply.sample==0
                                    && part.rack().worked(Direction.EAST)==before+48,
                                    "disabled regulator discounted or recorded work");
                            h.succeed();
                        } finally { MockPlayers.leave(player); }
                    });
                } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
            });
        } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
    }
}
