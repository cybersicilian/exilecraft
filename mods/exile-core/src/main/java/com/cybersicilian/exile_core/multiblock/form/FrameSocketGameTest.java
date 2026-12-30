package com.cybersicilian.exile_core.multiblock.form;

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
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:brass_machine_frame"));
        var c=f.controller();
        h.setBlock(c.offset(-2,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())!=FormService.Outcome.FORMED,"mixed patterns formed");
        for (int x:new int[]{-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"frame failed to form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var level=h.getLevel();
        var front=Direction.SOUTH;
        var a=h.absolutePos(c.offset(-2,0,1));
        var b=h.absolutePos(c.offset(-1,0,1));
        h.assertTrue(!FrameSocket.fit(m,a,Direction.NORTH,Role.INPUT),"inward port");
        h.assertTrue(!FrameSocket.fit(m,h.absolutePos(c.south()),front,Role.PANEL),"dedicated cell replaced");
        h.assertTrue(!FrameSocket.fit(m,a,front,Role.GENERATOR),"unsupported role");
        h.assertTrue(FrameSocket.fit(m,a,front,Role.RECEIVER) && FrameSocket.fit(m,b,front,Role.RECEIVER),"receivers");
        var cap=Capabilities.EnergyStorage.BLOCK;
        var first=level.getCapability(cap,a,front);
        var second=level.getCapability(cap,b,front);
        h.assertTrue(first!=null && second!=null && level.getCapability(cap,a,Direction.NORTH)==null,"wrong face");
        h.assertTrue(first.receiveEnergy(5000,true)==1200 && first.getEnergyStored()==0,"quote spent charge");
        h.assertTrue(first.receiveEnergy(5000,false)==1200 && first.receiveEnergy(5000,false)==1200,"native limit");
        h.assertTrue(level.getCapability(cap,a,front).receiveEnergy(5000,false)==100,"lookup reset allowance");
        h.assertTrue(second.getEnergyStored()==2500 && second.receiveEnergy(100,false)==100,"second lane");
        h.assertTrue(FrameSocket.fit(m,a,front,Role.PANEL) && first.receiveEnergy(1,false)==0,"stale receiver");
        h.assertTrue(FrameSocket.fit(m,a,front,Role.RECEIVER) && first.receiveEnergy(1,false)==0,"refit reset allowance");
        h.assertTrue(FrameSocket.fit(m,a,front,Role.FRAME) && level.getCapability(cap,a,front)==null,"strip");
        h.assertTrue(second.getEnergyStored()==2600,"stock changed during retrofit");
        h.assertTrue(FrameSocket.fit(m,a,front,Role.METER) && FrameSocket.fit(m,b,front,Role.RELAY),"instrument fit");
        var red=com.cybersicilian.exile.rules.wiring.WireColour.RED;
        for (var rel:java.util.List.of(c.offset(-2,0,2),c.offset(-1,0,2))) {
            h.setBlock(rel,com.cybersicilian.exile_core.wiring.Wiring.SIGNAL_BUNDLE.get());
            ((com.cybersicilian.exile_core.wiring.WireBundleBlockEntity)h.getBlockEntity(rel)).add(red);
        }
        for (var p:java.util.List.of(a.south(),b.south()))
            ((com.cybersicilian.exile_core.wiring.WireBundleBlockEntity)level.getBlockEntity(p)).relink();
        var reading=com.cybersicilian.exile_core.wiring.ChargeCircuit.read(level,b,front);
        h.assertTrue(reading.sources()==1 && reading.joules()==260000 && reading.demand(false,20,80),"meter to relay");
        h.setBlock(c.offset(-2,0,2),net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(c.offset(-1,0,2),net.minecraft.world.level.block.Blocks.AIR);
        FormGameTest.clear(h,f);
        h.assertTrue(second.receiveEnergy(1,false)==0,"unformed machine accepted charge");
        h.succeed();
    }
}
