package com.cybersicilian.exile_core.multiblock.form;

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
public final class Fitted33GameTest {
    @GameTest(template="annex20",batch="exile_machine_frame",timeoutTicks=160)
    public static void greenhouseMountedRecovery33(GameTestHelper h) {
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
        h.assertTrue(GreenhouseStation.valid(level,root,Direction.SOUTH)
                && bed.equals(GreenhouseStation.target(level,root,Direction.SOUTH,0)),
                "native indexed room and bed must exist before fittings");
        var layout=NativeFrames.get(StationPanel.GREENHOUSE+ServicePosts.SUFFIX+"/0");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var delta:layout.frames()) level.setBlockAndUpdate(root.offset(delta),frame);
        var panelAt=root.offset(-2,0,2);
        var motorAt=root.offset(2,0,2);
        var player=MockPlayers.join(h,"Recovery33");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelAt,Direction.WEST,Role.PANEL);
            ServicePostsGameTest.mount(h,player,motorAt,Direction.EAST,Role.RECEIVER);
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,motorAt,Direction.EAST);
            h.assertTrue(power!=null && power.receiveEnergy(64,false)==64,"fund mounted station");
            player.setPos(panelAt.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && power.getEnergyStored()==56,
                    "first authorized paid observation");
            int ticket=StationPanel.currentTicket(player);
            player.getAbilities().mayBuild=false;
            h.assertTrue(ticket!=0 && !StationPanel.apply(player,ticket,"zone") && panel.supply.zone==0 && power.getEnergyStored()==56,
                    "revoked permission denies action");
            player.getAbilities().mayBuild=true;
            h.assertTrue(!StationPanel.apply(player,ticket,"zone"),"revoked ticket cannot be replayed");
            var lease=NativeAccess.link(panel,Direction.WEST);
            h.assertTrue(lease!=null && lease.open(),"mounted panel attached");
            level.removeBlock(root,false);
            h.assertTrue(!lease.open() && NativeAccess.link(panel,Direction.WEST)==null
                    && !NativeAccess.panel(player,panel,Direction.WEST) && power.receiveEnergy(8,false)==0 && power.getEnergyStored()==56,
                    "missing marker isolates the mounted station");
            level.setBlockAndUpdate(root,Blocks.GREEN_CARPET.defaultBlockState());
            h.assertTrue(level.getBlockEntity(panelAt)==panel && GreenhouseStation.valid(level,root,Direction.SOUTH),
                    "same mounted panel and native room survive marker restoration");
            h.runAfterDelay(6,()->{
                try {
                    var renewed=NativeAccess.link(panel,Direction.WEST);
                    h.assertTrue(renewed!=null && renewed.open() && NativeAccess.panel(player,panel,Direction.WEST)
                            && power.getEnergyStored()==48 && panel.supply.currentSample(),
                            "restored mounted station performs a second paid observation");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error e) {
            MockPlayers.leave(player);
            throw e;
        }
    }
}
