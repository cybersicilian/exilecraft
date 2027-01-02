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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regression through the actual formed-machine subscriber, not just the wire's output. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SignalAndTankGameTest {
    private SignalAndTankGameTest() {}

    @GameTest(template="empty", batch="exile_machine_frame", timeoutTicks=80)
    public static void signalSubscriberStopsAndRecovers(GameTestHelper h) {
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
        MachineSettings.set(master,MachineSettings.REDSTONE,1);
        h.setBlock(at.relative(face),Wiring.SIGNAL_BUNDLE.get());
        var wire=(WireBundleBlockEntity)h.getBlockEntity(at.relative(face));
        wire.add(WireColour.RED);
        wire.setMode(WireColour.RED,face.getOpposite(),WireMode.INSERT);
        h.setBlock(at.relative(face).relative(face),Blocks.REDSTONE_BLOCK);
        WireSignals.update(h.getLevel(),wire.getBlockPos());
        h.runAfterDelay(6,()->{
            h.assertTrue(FrameTelemetry.strength(master).orElse(-1)>0 && MachineSettings.running(master),
                    "powered wire did not reach the machine subscriber");
            h.setBlock(at.relative(face).relative(face),Blocks.AIR);
            WireSignals.update(h.getLevel(),wire.getBlockPos());
            h.runAfterDelay(6,()->{
                h.assertTrue(FrameTelemetry.strength(master).orElse(-1)==0 && !MachineSettings.running(master),
                        "machine continued after its source was removed");
                h.setBlock(at.relative(face).relative(face),Blocks.REDSTONE_BLOCK);
                WireSignals.update(h.getLevel(),wire.getBlockPos());
                h.runAfterDelay(6,()->{
                    h.assertTrue(FrameTelemetry.strength(master).orElse(-1)>0 && MachineSettings.running(master),
                            "machine did not recover after its source was restored");
                    FormGameTest.clear(h,f);
                    h.succeed();
                });
            });
        });
    }
}
