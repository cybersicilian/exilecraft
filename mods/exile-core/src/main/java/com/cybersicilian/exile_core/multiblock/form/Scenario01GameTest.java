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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Source-only proposed coverage for a broken room and its modeled pressure recovery. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario01GameTest {
    private Scenario01GameTest() {}

    @GameTest(template="empty", batch="scenario01_clean_room", timeoutTicks=200)
    public static void openRepairDecayAndRefit(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(4,2,5));
        for (int x=-2;x<=2;x++) for (int y=-1;y<=2;y++) for (int z=-4;z<=0;z++) {
            boolean shell=x==-2 || x==2 || y==-1 || y==2 || z==-4 || z==0;
            level.setBlockAndUpdate(root.offset(x,y,z), (shell?Blocks.WHITE_CONCRETE:Blocks.AIR).defaultBlockState());
        }
        var layout=NativeFrames.get(StationPanel.CLEAN+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null, "clean-room drawing missing");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame.defaultBlockState());
        h.assertTrue(layout.fits(level,root), "service frame does not fit");
        var player=MockPlayers.join(h,"Scenario01Tender");
        try {
            var panelPos=root.south(2).west();
            var powerPos=root.south(2).east();
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            h.assertTrue(energy!=null && energy.receiveEnergy(100,false)==100, "receiver unavailable");
            player.setPos(panelPos.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST), "panel unavailable");
            var filter=root.north(4);
            var opening=root.offset(2,0,-2);
            var fan=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:encased_fan")).orElseThrow();
            level.setBlockAndUpdate(filter,fan.defaultBlockState());
            var initialRoom=FilterStation.sample(level,root,Direction.SOUTH);
            h.assertTrue(initialRoom!=null && initialRoom.filters()>0 && initialRoom.ready(), "initial filtered room not ready");
            level.setBlockAndUpdate(filter,Blocks.WHITE_CONCRETE.defaultBlockState());
            level.removeBlock(opening,false);
            var broken=FilterStation.sample(level,root,Direction.SOUTH);
            h.assertTrue(broken==null || !broken.ready(), "broken room still ready");
            int denied=StationPanel.currentTicket(player);
            h.assertTrue(denied!=0 && energy.getEnergyStored()==92, "initial paid inspection missing");
            h.runAfterDelay(6,()-> {
                try {
                    h.assertTrue(StationPanel.apply(player,denied,"flush") && energy.getEnergyStored()==92
                            && panel.supply.pressure==0, "open unfiltered room spent power or gained head");
                    level.setBlockAndUpdate(opening,Blocks.WHITE_CONCRETE.defaultBlockState());
                    level.setBlockAndUpdate(filter,fan.defaultBlockState());
                    var sample=FilterStation.sample(level,root,Direction.SOUTH);
                    h.assertTrue(sample!=null && sample.filters()>0 && sample.ready(), "repaired filtered room not ready");
                    int purge=StationPanel.currentTicket(player);
                    h.assertTrue(purge!=0 && purge!=denied, "fault did not issue a fresh ticket");
                    h.assertTrue(StationPanel.apply(player,purge,"flush") && energy.getEnergyStored()==12
                            && panel.supply.pressure>0, "repaired room did not pressurize");
                    int initial=panel.supply.pressure;
                    h.runAfterDelay(25,()-> {
                        try {
                            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST), "pressure inspection unavailable");
                            h.assertTrue(panel.supply.pressure<initial && energy.getEnergyStored()==4,
                                    "inspection did not observe pressure decay");
                            level.removeBlock(root.south(3).above(),false);
                            h.assertTrue(NativeAccess.link(panel,Direction.WEST)==null, "broken frame remained linked");
                            level.setBlockAndUpdate(root.south(3).above(),frame.defaultBlockState());
                            h.assertTrue(NativeAccess.link(panel,Direction.WEST)!=null, "refitted frame did not reconnect");
                            h.succeed();
                        } finally { MockPlayers.leave(player); }
                    });
                } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
            });
        } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
    }
}
