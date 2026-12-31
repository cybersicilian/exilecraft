package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Op;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.ChargeCircuit;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireSignals;
import com.cybersicilian.exile_core.wiring.Wiring;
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
import java.util.List;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** The ordinary wire tests use the real carrier and sided mode. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class SignalPanelRegressionTest {
    private static final Direction FACE=Direction.SOUTH;
    private static final WireColour COLOUR=WireColour.RED;
    private record Rig(FormGameTest.Frame fixture, FormedMasterBlockEntity master, BlockPos a, BlockPos b) {}

    private static Rig rig(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:lumber_factory"),FormGameTest.hammer());
        var c=f.controller();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(!h.getBlockState(c).isAir(),"missing mill controller");
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form framed host");
        return new Rig(f,(FormedMasterBlockEntity)h.getBlockEntity(c),
                h.absolutePos(c.offset(-2,0,1)),h.absolutePos(c.offset(-1,0,1)));
    }
    private static void mount(GameTestHelper h,Rig r,BlockPos p,Role role) {
        h.assertTrue(FrameSocket.mount(r.master(),p,FACE,FacadeItem.stack(role,PanelGrade.BRASS)),"mount "+role);
    }
    private static FormedPartBlockEntity part(GameTestHelper h,BlockPos p) {
        return (FormedPartBlockEntity)h.getLevel().getBlockEntity(p);
    }
    private static void program(GameTestHelper h,BlockPos p,String input,String output,Target target) {
        h.assertTrue(part(h,p).rack().program(FACE,new SignalProgram(Op.READ,input,"","",output,target)),"program panel");
    }
    private static void wires(GameTestHelper h,List<BlockPos> positions) {
        var level=h.getLevel();
        for (var p:positions) {
            level.setBlockAndUpdate(p,Wiring.SIGNAL_BUNDLE.get().defaultBlockState());
            ((WireBundleBlockEntity)level.getBlockEntity(p)).add(COLOUR);
        }
        for (var p:positions) ((WireBundleBlockEntity)level.getBlockEntity(p)).relink();
    }
    private static void clear(GameTestHelper h,Rig r,List<BlockPos> wires) {
        for (var p:wires) h.getLevel().removeBlock(p,false);
        FormGameTest.clear(h,r.fixture());
    }

    @GameTest(template="empty",batch="x_signal_panel",timeoutTicks=100)
    public static void wireOnOffHoldAndDisconnect(GameTestHelper h) {
        var r=rig(h);
        mount(h,r,r.a(),Role.SIGNAL);
        mount(h,r,r.b(),Role.SIGNAL);
        program(h,r.a(),"1","switch",Target.CHANNEL);
        program(h,r.b(),"switch","run",Target.RUN);
        var cable=List.of(r.a().south(),r.b().south());
        wires(h,cable);
        var tap=(WireBundleBlockEntity)h.getLevel().getBlockEntity(r.b().south());
        h.assertTrue(!MachineSettings.running(r.master()),"unsampled panel must fail closed");
        h.runAfterDelay(20,()-> {
            h.assertTrue(MachineSettings.running(r.master()),"connected high must permit run");
            MachineSettings.set(r.master(),MachineSettings.RUN,1);
            h.assertTrue(!MachineSettings.running(r.master()),"manual Hold must override high");
            MachineSettings.set(r.master(),MachineSettings.RUN,0);
            program(h,r.a(),"0","switch",Target.CHANNEL);
        });
        h.runAfterDelay(40,()-> {
            h.assertTrue(!MachineSettings.running(r.master()),"connected low must stop");
            program(h,r.a(),"1","switch",Target.CHANNEL);
        });
        h.runAfterDelay(60,()-> {
            h.assertTrue(MachineSettings.running(r.master()),"high must recover");
            tap.setMode(COLOUR,Direction.NORTH,WireMode.OFF);
            h.assertTrue(!MachineSettings.running(r.master()),"disconnect must revoke immediately");
        });
        h.runAfterDelay(75,()-> {
            h.assertTrue(!MachineSettings.running(r.master()),"disconnected panel must remain stopped");
            clear(h,r,cable);
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="x_signal_panel",timeoutTicks=100)
    public static void wrongFaceDoesNotPowerPanel(GameTestHelper h) {
        var r=rig(h);
        mount(h,r,r.a(),Role.SIGNAL);
        MachineSettings.set(r.master(),MachineSettings.REDSTONE,1);
        var level=h.getLevel();
        var lead=r.a().above();
        wires(h,List.of(lead));
        level.setBlockAndUpdate(lead.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        WireSignals.update(level,lead);
        h.assertTrue(((WireBundleBlockEntity)level.getBlockEntity(lead)).lit(COLOUR),"wrong-face fixture was unpowered");
        h.assertTrue(!MachineSettings.powered(r.master()) && !MachineSettings.running(r.master()),"wrong-face power activated panel");
        level.removeBlock(lead.above(),false);
        level.removeBlock(lead,false);
        level.setBlockAndUpdate(r.a().south(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.assertTrue(!MachineSettings.powered(r.master()) && !MachineSettings.running(r.master()),"raw block bypassed Signal Wire");
        level.removeBlock(r.a().south(),false);
        clear(h,r,List.of());
        h.succeed();
    }

    @GameTest(template="empty",batch="x_signal_panel",timeoutTicks=100)
    public static void unfittedCellDoesNotPowerPanel(GameTestHelper h) {
        var r=rig(h);
        mount(h,r,r.a(),Role.SIGNAL);
        MachineSettings.set(r.master(),MachineSettings.REDSTONE,1);
        var level=h.getLevel();
        var lead=r.b().south();
        wires(h,List.of(lead));
        level.setBlockAndUpdate(lead.south(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        WireSignals.update(level,lead);
        h.assertTrue(((WireBundleBlockEntity)level.getBlockEntity(lead)).lit(COLOUR),"unfitted fixture was unpowered");
        h.assertTrue(!((WireBundleBlockEntity)level.getBlockEntity(lead)).look().toBlock(COLOUR,FACE.getOpposite()),
                "a bare frame draws an input socket");
        h.assertTrue(!MachineSettings.powered(r.master()) && !MachineSettings.running(r.master()),"unfitted cell activated panel");
        level.removeBlock(lead.south(),false);
        clear(h,r,List.of(lead));
        h.succeed();
    }

    @GameTest(template="empty",batch="x_signal_panel",timeoutTicks=100)
    public static void ordinaryWireTracksFittedFaceOnly(GameTestHelper h) {
        var r=rig(h);
        var m=r.master();
        var level=h.getLevel();
        h.assertTrue(MachineSettings.running(m),"default operation needs no module");
        mount(h,r,r.a(),Role.SIGNAL);
        var lead=r.a().south();
        var trigger=lead.south();
        wires(h,List.of(lead));
        var tap=(WireBundleBlockEntity)level.getBlockEntity(lead);
        MachineSettings.set(m,MachineSettings.REDSTONE,1);
        h.assertTrue(!MachineSettings.running(m),"low wire started host");
        h.assertTrue(tap.look().toBlock(COLOUR,FACE.getOpposite()),"mounted face shows no wire connection");
        level.setBlockAndUpdate(trigger,Blocks.REDSTONE_BLOCK.defaultBlockState());
        WireSignals.update(level,lead);
        h.assertTrue(tap.lit(COLOUR) && MachineSettings.powered(m) && MachineSettings.running(m),"high wire ignored");
        MachineSettings.set(m,MachineSettings.RUN,1);
        h.assertTrue(!MachineSettings.running(m),"high wire bypassed Hold");
        MachineSettings.set(m,MachineSettings.RUN,0);
        MachineSettings.set(m,MachineSettings.REDSTONE,2);
        h.assertTrue(!MachineSettings.running(m),"inverse setting ignored high wire");
        level.removeBlock(trigger,false);
        WireSignals.update(level,lead);
        h.assertTrue(!tap.lit(COLOUR) && MachineSettings.running(m),"inverse setting ignored low wire");
        MachineSettings.set(m,MachineSettings.REDSTONE,1);
        level.setBlockAndUpdate(trigger,Blocks.REDSTONE_BLOCK.defaultBlockState());
        WireSignals.update(level,lead);
        tap.setMode(COLOUR,Direction.NORTH,WireMode.EXTRACT);
        h.assertTrue(!MachineSettings.running(m),"wrong direction accepted");
        tap.setMode(COLOUR,Direction.NORTH,WireMode.INSERT);
        h.assertTrue(MachineSettings.running(m),"inbound side ignored");
        tap.add(WireColour.BLUE);
        h.assertTrue(!MachineSettings.running(m),"conflicting input colours accepted");
        tap.setMode(WireColour.BLUE,Direction.NORTH,WireMode.OFF);
        h.assertTrue(MachineSettings.running(m),"single selected colour ignored");
        h.assertTrue(FrameSocket.mount(m,r.a(),FACE,FacadeItem.stack(Role.FRAME,PanelGrade.BRASS)),"remove interface");
        h.assertTrue(!MachineSettings.powered(m) && !MachineSettings.running(m),"bare frame accepted live wire");
        h.assertTrue(!tap.look().toBlock(COLOUR,FACE.getOpposite()),"removing panel left a wire socket");
        MachineSettings.set(m,MachineSettings.REDSTONE,0);
        h.assertTrue(MachineSettings.running(m),"ordinary operation broken after removal");
        level.removeBlock(trigger,false);
        clear(h,r,List.of(lead));
        h.succeed();
    }

    @GameTest(template="empty",batch="x_signal_panel",timeoutTicks=100)
    public static void relayDemandAndDisconnect(GameTestHelper h) {
        var r=rig(h);
        mount(h,r,r.a(),Role.METER);
        mount(h,r,r.b(),Role.RELAY);
        var cable=List.of(r.a().south(),r.b().south());
        wires(h,cable);
        // Follow FrameSocketGameTest's real receiver and shared store path.
        var receiver=r.master().controllerPos().offset(1,0,1);
        mount(h,r,receiver,Role.RECEIVER);
        var power=h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,receiver,FACE);
        h.assertTrue(power!=null && power.receiveEnergy(1200,false)>0,"charge source");
        h.assertTrue(ChargeCircuit.read(h.getLevel(),r.b(),FACE).sources()==1,"meter not connected to relay");
        var state=h.getLevel().getBlockState(r.b());
        var socket=(FrameSocket)state.getBlock();
        socket.tick(state,h.getLevel(),r.b(),h.getLevel().random);
        MachineSettings.set(r.master(),MachineSettings.REDSTONE,1);
        h.assertTrue(FrameTelemetry.demand(h.getLevel(),r.b()) && MachineSettings.running(r.master()),"relay demand ignored");
        MachineSettings.set(r.master(),MachineSettings.RUN,1);
        h.assertTrue(!MachineSettings.running(r.master()),"relay bypassed manual Hold");
        MachineSettings.set(r.master(),MachineSettings.RUN,0);
        for (var p:cable) h.getLevel().removeBlock(p,false);
        socket.tick(state,h.getLevel(),r.b(),h.getLevel().random);
        h.assertTrue(!FrameTelemetry.demand(h.getLevel(),r.b()) && !MachineSettings.running(r.master()),"disconnected relay retained demand");
        clear(h,r,List.of());
        h.succeed();
    }
}
