package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireSignals;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Keep ordinary service available. Permit direct wire control and refuse other Run programs. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitSignal01GameTest {
    private FitSignal01GameTest() {}

    @GameTest(template="empty", batch="fitsignal01_clean_room", timeoutTicks=100)
    public static void cleanRoomRunProgrammingRefused(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(4,2,5));
        for (int x=-2;x<=2;x++) for (int y=-1;y<=2;y++) for (int z=-4;z<=0;z++) {
            boolean shell=x==-2 || x==2 || y==-1 || y==2 || z==-4 || z==0;
            level.setBlockAndUpdate(root.offset(x,y,z),(shell?Blocks.WHITE_CONCRETE:Blocks.AIR).defaultBlockState());
        }
        var layout=NativeFrames.get(StationPanel.CLEAN+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null && layout.service(),"clean-room service drawing missing");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame.defaultBlockState());
        h.assertTrue(layout.fits(level,root),"service frame does not fit");
        var actor=MockPlayers.join(h,"FitSignalTender");
        try {
            BlockPos at=null;
            Direction face=null;
            for (var offset:layout.sockets()) {
                for (var side:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST}) {
                    if (layout.allows(offset,side,Role.SIGNAL) && FrameSocket.clear(level,root.offset(offset),side)
                            && level.isEmptyBlock(root.offset(offset).relative(side))
                            && level.isEmptyBlock(root.offset(offset).relative(side,2))
                            && level.isEmptyBlock(root.offset(offset).relative(side,2).below())) {
                        at=root.offset(offset);
                        face=side;
                        break;
                    }
                }
                if (at!=null) break;
            }
            h.assertTrue(at!=null && face!=null,"no exposed signal fitting face");
            var part=ServicePostsGameTest.mount(h,actor,at,face,Role.SIGNAL);
            var before=part.rack().signal(face).program;

            h.assertTrue(StationSignal.permits(level,root,layout),"ordinary service blocked");
            var invalid=new SignalProgram(SignalProgram.Op.READ,"@charge","","","run",SignalProgram.Target.RUN);
            h.assertFalse(part.rack().program(face,invalid),"non-wire program accepted for Run");
            h.assertTrue(part.rack().signal(face).program.equals(before),"rejected edit changed the fitted program");
            var run=new SignalProgram(SignalProgram.Op.READ,"@wire","","","run",SignalProgram.Target.RUN);
            h.assertTrue(part.rack().program(face,run) && part.rack().signal(face).program.equals(run),
                    "Run on Wire was refused");
            h.assertFalse(StationSignal.permits(level,root,layout),"unwired service ran");
            var wire=at.relative(face);
            var lever=wire.relative(face);
            var position=lever.subtract(h.absolutePos(BlockPos.ZERO));
            h.assertTrue(h.absolutePos(position).equals(lever),"wrong switch orientation");
            level.setBlockAndUpdate(lever.below(),Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(lever,Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE,AttachFace.FLOOR));
            try {
                level.setBlockAndUpdate(wire,Wiring.SIGNAL_BUNDLE.get().defaultBlockState());
                var cable=(WireBundleBlockEntity)level.getBlockEntity(wire);
                cable.add(WireColour.RED);
                cable.setMode(WireColour.RED,face,WireMode.EXTRACT);
                cable.setMode(WireColour.RED,face.getOpposite(),WireMode.INSERT);
                cable.relink();
                WireSignals.update(level,wire);
                h.assertFalse(StationSignal.permits(level,root,layout),"low service ran");
                h.pullLever(position);
                WireSignals.update(level,wire);
                h.assertTrue(StationSignal.permits(level,root,layout),"high service still blocked");
                h.assertFalse(part.rack().program(face,invalid),"Run program replaced by incompatible edit");
                h.assertTrue(part.rack().signal(face).program.equals(run),"wire program lost");
                level.removeBlock(wire,false);
                h.assertFalse(StationSignal.permits(level,root,layout),"stale high after a cut");
                h.assertTrue(part.rack().program(face,before) && StationSignal.permits(level,root,layout),
                        "return to default service failed");
                System.out.println("M3848-SERVICE-EDGE "+layout.key()+" DEFAULT DENIED RUN LOW HIGH CUT DEFAULT");
            } finally {
                level.removeBlock(wire,false);
                level.removeBlock(lever,false);
                level.removeBlock(lever.below(),false);
            }
            h.succeed();
        } finally { MockPlayers.leave(actor); }
    }
}
