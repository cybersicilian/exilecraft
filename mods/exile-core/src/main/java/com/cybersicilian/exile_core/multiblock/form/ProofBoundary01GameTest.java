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
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A previously issued service ticket must not authorize a remote or isolated action. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ProofBoundary01GameTest {
    private ProofBoundary01GameTest() {}

    @GameTest(template="empty", batch="proof_boundary01", timeoutTicks=100)
    public static void remoteAndIsolatedTicketsDoNotSpend(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(4,2,5));
        for (int x=-2;x<=2;x++) for (int y=-1;y<=2;y++) for (int z=-4;z<=0;z++) {
            boolean shell=x==-2 || x==2 || y==-1 || y==2 || z==-4 || z==0;
            level.setBlockAndUpdate(root.offset(x,y,z),(shell?Blocks.WHITE_CONCRETE:Blocks.AIR).defaultBlockState());
        }
        var layout=NativeFrames.get(StationPanel.CLEAN+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null,"clean-room drawing missing");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame.defaultBlockState());
        h.assertTrue(layout.fits(level,root),"service frame does not fit");
        var fan=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:encased_fan")).orElseThrow();
        level.setBlockAndUpdate(root.north(4),fan.defaultBlockState());
        var room=FilterStation.sample(level,root,Direction.SOUTH);
        h.assertTrue(room!=null && room.ready() && room.filters()>0,"filtered room not ready");
        var player=MockPlayers.join(h,"Boundary01Tender");
        try {
            var panelPos=root.south(2).west();
            var powerPos=root.south(2).east();
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var receiver=ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            h.assertTrue(energy!=null && energy.receiveEnergy(100,false)==100,"receiver unavailable");
            player.setPos(panelPos.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"panel unavailable");
            int remote=StationPanel.currentTicket(player);
            h.assertTrue(remote!=0 && receiver.supply.getEnergyStored()==92,"paid inspection or ticket missing");
            var beforeRemote=new CompoundTag();
            receiver.supply.save(beforeRemote);
            var panelBeforeRemote=new CompoundTag();
            panel.supply.save(panelBeforeRemote);
            int pressure=panel.supply.pressure;
            player.setPos(panelPos.west(40).getBottomCenter());
            h.assertTrue(!StationPanel.apply(player,remote,"flush"),"remote ticket activated service");
            var afterRemote=new CompoundTag();
            receiver.supply.save(afterRemote);
            var panelAfterRemote=new CompoundTag();
            panel.supply.save(panelAfterRemote);
            h.assertTrue(beforeRemote.equals(afterRemote) && panelBeforeRemote.equals(panelAfterRemote) && panel.supply.pressure==pressure,
                    "remote attempt altered charge or pressure");
            player.setPos(panelPos.west(2).getBottomCenter());
            h.runAfterDelay(6,()-> {
                try {
                    h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"local panel unavailable");
                    int isolated=StationPanel.currentTicket(player);
                    h.assertTrue(isolated!=0 && receiver.supply.getEnergyStored()==84,"fresh ticket or inspection missing");
                    var beforeIsolation=new CompoundTag();
                    receiver.supply.save(beforeIsolation);
                    var panelBeforeIsolation=new CompoundTag();
                    panel.supply.save(panelBeforeIsolation);
                    int head=panel.supply.pressure;
                    var isolator=ServicePosts.isolator(root,layout);
                    level.setBlockAndUpdate(isolator,Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE,AttachFace.FLOOR).setValue(LeverBlock.POWERED,true));
                    h.assertTrue(NativeAccess.link(panel,Direction.WEST)==null,"isolation did not close link");
                    h.assertTrue(!StationPanel.apply(player,isolated,"flush"),"isolated ticket activated service");
                    var afterIsolation=new CompoundTag();
                    receiver.supply.save(afterIsolation);
                    var panelAfterIsolation=new CompoundTag();
                    panel.supply.save(panelAfterIsolation);
                    h.assertTrue(beforeIsolation.equals(afterIsolation) && panelBeforeIsolation.equals(panelAfterIsolation) && panel.supply.pressure==head,
                            "isolated attempt altered charge or pressure");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
    }
}
