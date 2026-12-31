package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FrameSocketGameTest {
    @GameTest(template="empty", batch="exile_machine_frame")
    public static void sharedHatches(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:machine_shop"),FormGameTest.hammer());
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        var c=f.controller();
        h.setBlock(c.offset(-2,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"mixed patterns formed");
        for (int x:new int[]{-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        // All four members are frames. Isolate the material check from mixed-pattern rejection.
        var brass=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
        var weak=c.offset(-2,0,1);
        h.setBlock(weak,brass);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"one undergrade frame formed");
        h.assertTrue(h.getBlockState(weak).is(brass) && h.getBlockState(c.offset(2,0,1)).is(frame),
                "rejected strike altered paid stock");
        for (int x:new int[]{-1,1,2}) h.setBlock(c.offset(x,0,1),brass);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"all brass formed");
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"frame failed to form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var level=h.getLevel();
        var front=Direction.SOUTH;
        var a=h.absolutePos(c.offset(-2,0,1));
        var b=h.absolutePos(c.offset(-1,0,1));
        h.assertTrue(!FrameSocket.mount(m,a,Direction.NORTH,FacadeItem.stack(Role.INPUT,PanelGrade.BRASS)),"inward port");
        h.assertTrue(!FrameSocket.mount(m,h.absolutePos(c.south()),front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)),"dedicated cell replaced");
        h.assertTrue(!FrameSocket.mount(m,a,front,FacadeItem.stack(Role.GENERATOR,PanelGrade.BRASS)),"unsupported role");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS)) && FrameSocket.mount(m,b,front,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS)),"receivers");
        var ports=new FormedHost(m).ports();
        var hatches=ports.stream().filter(MachinePanel.Port::sharedHatch).toList();
        h.assertTrue(hatches.size()==2 && hatches.stream().allMatch(p->p.face()==front && p.link()==MachinePanel.Link.POWER_IN)
                && hatches.stream().map(MachinePanel.Port::at).collect(java.util.stream.Collectors.toSet())
                        .equals(java.util.Set.of(a,b)),"power hatch locations");
        int source=hatches.getFirst().resourceIndex(ports);
        h.assertTrue(source>=0 && hatches.getLast().resourceIndex(ports)==source
                && ports.get(source).access()==MachinePanel.Access.DIRECT,"hatches duplicated the native store");
        var cap=Capabilities.EnergyStorage.BLOCK;
        var first=level.getCapability(cap,a,front);
        var second=level.getCapability(cap,b,front);
        h.assertTrue(first!=null && second!=null && level.getCapability(cap,a,Direction.NORTH)==null,"wrong face");
        h.assertTrue(first.receiveEnergy(5000,true)==1200 && first.getEnergyStored()==0,"quote spent charge");
        h.assertTrue(first.receiveEnergy(5000,false)==1200 && first.receiveEnergy(5000,false)==1200,"native limit");
        h.assertTrue(level.getCapability(cap,a,front).receiveEnergy(5000,false)==100,"lookup reset allowance");
        h.assertTrue(second.getEnergyStored()==2500 && second.receiveEnergy(100,false)==100,"second lane");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)) && first.receiveEnergy(1,false)==0,"stale receiver");
        h.assertTrue(FrameTelemetry.connections(m).stream().map(MachinePanel.Port::at).toList()
                .equals(java.util.List.of(b)),"removed receiver still locatable");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS)) && first.receiveEnergy(1,false)==0,"refit reset allowance");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.FRAME,PanelGrade.BRASS)) && level.getCapability(cap,a,front)==null,"strip");
        h.assertTrue(second.getEnergyStored()==2600,"stock changed during retrofit");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.METER,PanelGrade.BRASS)) && FrameSocket.mount(m,b,front,FacadeItem.stack(Role.RELAY,PanelGrade.BRASS)),"instrument fit");
        var red=com.cybersicilian.exile.rules.wiring.WireColour.RED;
        for (var rel:java.util.List.of(c.offset(-2,0,2),c.offset(-1,0,2))) {
            h.setBlock(rel,com.cybersicilian.exile_core.wiring.Wiring.SIGNAL_BUNDLE.get());
            ((com.cybersicilian.exile_core.wiring.WireBundleBlockEntity)h.getBlockEntity(rel)).add(red);
        }
        for (var p:java.util.List.of(a.south(),b.south()))
            ((com.cybersicilian.exile_core.wiring.WireBundleBlockEntity)level.getBlockEntity(p)).relink();
        var reading=com.cybersicilian.exile_core.wiring.ChargeCircuit.read(level,b,front);
        h.assertTrue(reading.sources()==1 && reading.joules()==260000 && reading.demand(false,20,80),"meter to relay");
        h.assertTrue(com.cybersicilian.exile_core.wiring.ChargeCircuit.read(level,b,front,red,m.controllerPos())
                .sources()==0,"panel received its own reading");
        var relay=level.getBlockState(b);
        var socket=(FrameSocket)relay.getBlock();
        socket.tick(relay,level,b,level.random);
        h.assertTrue(m.signalCells().stream().allMatch(p->level.getBestNeighborSignal(p)==0),"relay emitted local power");
        MachineSettings.set(m,MachineSettings.REDSTONE,1);
        h.assertTrue(FrameTelemetry.demand(level,b) && MachineSettings.powered(m) && MachineSettings.running(m),"remote demand ignored");
        MachineSettings.set(m,MachineSettings.RUN,1);
        h.assertTrue(!MachineSettings.running(m),"relay bypassed Hold");
        MachineSettings.set(m,MachineSettings.RUN,0);
        MachineSettings.set(m,MachineSettings.REDSTONE,2);
        h.assertTrue(!MachineSettings.running(m),"inverse signal admitted a remote request");
        h.setBlock(c.offset(-2,0,2),net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(c.offset(-1,0,2),net.minecraft.world.level.block.Blocks.AIR);
        socket.tick(relay,level,b,level.random);
        h.assertTrue(!MachineSettings.powered(m) && MachineSettings.running(m),"disconnected relay still requesting work");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)) && FrameSocket.mount(m,b,front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)),"wall fit");
        h.assertTrue(FrameTelemetry.sample(level,a,front).charge().joules()==260000,"integrated meter");
        MachineSettings.set(m,MachineSettings.REDSTONE,1);
        MachineSettings.set(m,PanelControl.REQUEST,1);
        h.assertTrue(MachineSettings.running(m),"integrated request");
        MachineSettings.set(m,MachineSettings.RUN,1);
        h.assertTrue(!MachineSettings.running(m),"panel bypassed hold");
        MachineSettings.set(m,MachineSettings.RUN,0);
        MachineSettings.set(m,PanelControl.REQUEST,0);
        h.assertTrue(!MachineSettings.running(m),"disabled panel retained demand");
        for (var grade:PanelGrade.values()) {
            h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.PANEL,grade)),"panel fit "+grade);
            for (int installed=1; installed<=10; installed++)
                h.assertTrue(PanelControl.jobs(m,installed)==Math.min(installed,grade.lanes),
                        "processing chamber or panel limit ignored "+grade+" "+installed);
            var defs=new FormedHost(m).settings();
            h.assertTrue(defs.contains(PanelControl.REQUEST) && defs.contains(PanelControl.BAND)
                    && defs.contains(PanelControl.SOURCE)==(grade.compareTo(PanelGrade.BRONZE)>=0)
                    && defs.contains(PanelControl.DELAY)==(grade.compareTo(PanelGrade.STEEL)>=0)
                    && defs.contains(PanelControl.LEAD)==(grade==PanelGrade.DURATIUM),"control unlocks "+grade);
        }
        var laneCap=new FormedHost(m).settings().stream().filter(d->d.id().startsWith("panel_lanes")).findFirst().orElseThrow();
        var host=new FormedHost(m);
        var chamber=c.offset(-2,0,2);
        var upgrade=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_processing_upgrade")).orElseThrow();
        h.assertTrue(PanelControl.jobs(m,MachinePanels.upgrades(m).stats().jobs())==1,"free panel capacity");
        h.setBlock(chamber,upgrade);
        h.assertTrue(PanelControl.jobs(m,MachinePanels.upgrades(m).stats().jobs())==2
                && host.gauges().stream().anyMatch(g->g.label().equals(laneCap.key()) && g.figure().equals("2/8")),
                "fitted chamber or displayed capacity");
        MachineSettings.set(m,laneCap,1);
        h.assertTrue(PanelControl.jobs(m,2)==1,"single-batch selection");
        MachineSettings.set(m,laneCap,2);
        h.assertTrue(PanelControl.jobs(m,8)==2 && PanelControl.jobs(m,1)==1,"manual cap created work");
        h.setBlock(chamber,net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(PanelControl.jobs(m,MachinePanels.upgrades(m).stats().jobs())==1,"removed chamber retained");
        h.assertTrue(FrameSocket.mount(m,a,front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS))
                && PanelControl.jobs(m,8)==1 && !new FormedHost(m).settings().contains(laneCap),"downgrade");
        MachineSettings.set(m,MachineSettings.REDSTONE,2);
        var wall=PanelWall.tiles(m);
        h.assertTrue(wall.size()==2 && wall.stream().filter(PanelWall.Tile::operator).count()==1,"wall must have one operator");
        var active=wall.stream().filter(PanelWall.Tile::operator).findFirst().orElseThrow();
        var at=m.controllerPos().offset(active.offset());
        var part=(FormedPartBlockEntity)level.getBlockEntity(at);
        long revision=part.fitRevision();
        h.assertTrue(FrameSocket.mount(m,at,front,FacadeItem.stack(Role.FRAME,PanelGrade.BRASS)),"operator removal");
        var next=PanelWall.tiles(m);
        h.assertTrue(next.size()==1 && next.getFirst().operator() && !next.getFirst().equals(active),"wall did not reflow");
        h.assertTrue(FrameSocket.mount(m,at,front,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)) && part.fitRevision()!=revision
                && PanelWall.tiles(m).equals(wall),"refit reused old grip or changed layout");
        FormGameTest.clear(h,f);
        h.assertTrue(second.receiveEnergy(1,false)==0,"unformed machine accepted charge");
        h.succeed();
    }
}
