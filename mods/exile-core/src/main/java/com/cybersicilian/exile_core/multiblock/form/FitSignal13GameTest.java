package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile.rules.multiblock.form.FittingExamples;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** An incomplete Cryogenizer cannot claim a contact. Full formation runs in NativeRegistryTest. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitSignal13GameTest {
    private FitSignal13GameTest() {}

    @GameTest(template = "empty", batch = "fitsignal13_refusal")
    public static void cryogenizerRefusesUnsupportedSignal(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(7,4,7));
        var id="celestech:cryogenizer";
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
        var state=block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        else if (state.hasProperty(BlockStateProperties.FACING))
            state=state.setValue(BlockStateProperties.FACING,Direction.NORTH);
        level.setBlock(root,state,2);
        var owner=level.getBlockEntity(root);
        h.assertTrue(owner instanceof FrameTelemetry.SignalConsumer,"Missing adapter "+id);
        h.assertTrue(owner.getClass().getName().equals("com.crist.celestech.criogenia.CriogenizadorBE"),"Wrong controller");

        FitSignal13GameTest.incomplete(h,root,id);
        h.succeed();
    }

    static void incomplete(GameTestHelper h,BlockPos root,String id) {
        var level=h.getLevel();
        var owner=level.getBlockEntity(root);
        var layout=NativeFrames.layouts().values().stream()
                .filter(v->v.key().startsWith(id+"/") && v.key().endsWith("/horizontal/0"))
                .findFirst().orElseThrow();
        h.assertTrue(!layout.service() && RetrofitPlans.offered(layout),"Missing offered layout "+id);
        var fit=FittingExamples.forPlan(layout.drawing().plan()).stream().flatMap(java.util.List::stream)
                .filter(m->m.role().equals("signal")).findFirst().orElseThrow();
        var cell=fit.at(layout.turn());
        var normal=fit.normal(layout.turn());
        var face=Direction.fromDelta(normal.x(),0,normal.z());
        var delta=new BlockPos(cell.x(),cell.y(),cell.z());
        var pos=root.offset(delta);
        var role=FrameSocket.Role.SIGNAL;
        h.assertTrue(layout.allows(delta,face,role) && !layout.allows(delta,Direction.UP,role),
                "Signal must use a real side of the frame "+id);
        h.assertTrue(layout.frames().size()>1 && level.isEmptyBlock(pos),"Invalid incomplete frame "+id);
        var grade=layout.drawing().plan().grades().getFirst();
        var shell=BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.parse("exile_core:"+grade+"_machine_frame")).orElseThrow();
        level.setBlock(pos,shell.defaultBlockState(),2);
        h.assertTrue(!layout.fits(level,root) && NativeFrames.prepare(level,pos,face,role)==null,
                "Incomplete rail took ownership "+id);
        var adjacent=pos.relative(face);
        h.assertTrue(level.isEmptyBlock(adjacent),"Obstructed socket "+id);
        level.setBlockAndUpdate(adjacent,Blocks.REDSTONE_BLOCK.defaultBlockState());
        try {
            h.assertTrue(FrameTelemetry.nativeInput(level,root)==PanelHost.Input.LEGACY
                    && !FrameTelemetry.nativeInhibited(owner)
                    && !FrameTelemetry.contact(level,pos,face),"Adjacent power invented a module "+id);
        } finally {
            level.removeBlock(adjacent,false);
            level.removeBlock(pos,false);
        }
        h.assertTrue(level.getBlockEntity(root)==owner && !owner.isRemoved(),"Native owner changed "+id);
        System.out.println("M3848-UNFITTED "+layout.key()+" ADAPTER SIDE UP_DENIED PARTIAL_DENIED LEGACY");
    }
}
