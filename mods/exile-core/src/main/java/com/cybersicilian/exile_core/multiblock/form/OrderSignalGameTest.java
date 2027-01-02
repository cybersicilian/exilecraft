package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireSignals;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OrderSignalGameTest {
    @GameTest(template="empty",batch="exile_machine_frame",timeoutTicks=80)
    public static void conflictingColoursCannotStartAnInvertedOrder(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:lumber_factory"),FormGameTest.hammer());
        var c=f.controller();
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"failed to form");
        var master=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var at=c.offset(-2,0,1);
        var face=Direction.SOUTH;
        h.assertTrue(FrameSocket.mount(master,h.absolutePos(at),face,
                FacadeItem.stack(FrameSocket.Role.SIGNAL,PanelGrade.BRONZE)),"missing signal face");
        MachineSettings.set(master,MachineSettings.REDSTONE,2);
        h.assertTrue(MachineSettings.running(master),"a disconnected, loaded input must be low");
        h.setBlock(at.relative(face),Wiring.SIGNAL_BUNDLE.get());
        var cable=(WireBundleBlockEntity)h.getBlockEntity(at.relative(face));
        cable.add(WireColour.RED);
        cable.add(WireColour.BLUE);
        cable.setMode(WireColour.RED,face.getOpposite(),WireMode.INSERT);
        cable.setMode(WireColour.BLUE,face.getOpposite(),WireMode.INSERT);
        WireSignals.update(h.getLevel(),cable.getBlockPos());
        h.assertTrue(FrameTelemetry.strength(master).isEmpty() && !MachineSettings.admits(master,true)
                && !MachineSettings.admits(master,false) && !MachineSettings.running(master),"ambiguous input granted work");
        cable.setMode(WireColour.BLUE,face.getOpposite(),WireMode.OFF);
        WireSignals.update(h.getLevel(),cable.getBlockPos());
        h.runAfterDelay(6,()->{
            h.assertTrue(FrameTelemetry.strength(master).orElse(-1)==0 && MachineSettings.running(master),
                    "resolved, unpowered line did not recover");
            FormGameTest.clear(h,f);
            h.succeed();
        });
    }
}
