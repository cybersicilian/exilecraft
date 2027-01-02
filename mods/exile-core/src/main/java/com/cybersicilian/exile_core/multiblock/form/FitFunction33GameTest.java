package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.greenhouse.GreenhouseStation;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitFunction33GameTest {
    @GameTest(template="annex20",batch="exile_machine_frame",timeoutTicks=160)
    public static void greenhouseMeasurementConsumer33(GameTestHelper h) {
        var level=h.getLevel();
        var center=new BlockPos(8,3,9);
        var stove=h.absolutePos(center);
        var pattern=MultiblockTable.INSTANCE.get(ResourceLocation.parse("exile_core:greenhouse_5x5"))
                .orElseThrow().pattern();
        TestMultiblocks.build(level,pattern,stove);
        var bed=stove.offset(0,-1,-1);
        level.setBlockAndUpdate(bed,Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0));
        level.setBlockAndUpdate(bed.above(),Blocks.WHEAT.defaultBlockState());
        h.assertTrue(FormGameTest.strikeAt(h,center.offset(-1,0,-2),FormGameTest.hammer())
                ==FormService.Outcome.FORMED,"native greenhouse must form");
        var root=stove.south();
        level.setBlockAndUpdate(root.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(root,Blocks.GREEN_CARPET.defaultBlockState());
        var report=GreenhouseStation.report(level,root,Direction.SOUTH,0);
        h.assertTrue(report!=null && report.signal()>0 && bed.equals(GreenhouseStation.target(level,root,Direction.SOUTH,0)),
                "native room must report a dry bed");
        var layout=NativeFrames.get(StationPanel.GREENHOUSE+ServicePosts.SUFFIX+"/0");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var delta:layout.frames()) level.setBlockAndUpdate(root.offset(delta),frame);
        var panelAt=root.offset(-2,0,2);
        var motorAt=root.offset(2,0,2);
        var player=MockPlayers.join(h,"Measurement33");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelAt,Direction.WEST,Role.PANEL);
            ServicePostsGameTest.mount(h,player,motorAt,Direction.EAST,Role.RECEIVER);
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,motorAt,Direction.EAST);
            var contact=ServicePosts.link(level,root,layout);
            h.assertTrue(power!=null && contact!=null && power.getEnergyStored()==0,"unfunded mounted station");
            player.setPos(panelAt.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && panel.supply.sample<0
                    && new ServiceReadings(level,contact,layout).read("@service").equals(SignalValue.MISSING),
                    "unfunded observation must not produce a service measurement");
            h.assertTrue(power.receiveEnergy(8,false)==8 && NativeAccess.panel(player,panel,Direction.WEST)
                    && power.getEnergyStored()==0 && panel.supply.currentSample(),"funded observation must debit once");
            h.assertTrue(new ServiceReadings(level,contact,layout).read("@service").equals(SignalValue.scalar(report.signal()))
                    && panel.rack().lamp(Direction.WEST)==report.signal(),
                    "service consumer and panel must receive the native dry-bed measurement");
            h.assertTrue(GreenhouseStation.valid(level,root,Direction.SOUTH),"observation must retain native authority");
            h.succeed();
        } finally { MockPlayers.leave(player); }
    }
}
