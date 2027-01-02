package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FrameTool;
import com.cybersicilian.exile_core.multiblock.form.FaceRack;
import com.cybersicilian.exile_core.multiblock.form.PanelGrade;
import com.cybersicilian.exile_core.multiblock.form.UpgradeLine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/** Shafts and pushrods remain fitted when idle. A physical stroke or committed
 * delivery triggers motion. No client guesses from enabled state or world time. */
final class LineRenderer implements BlockEntityRenderer<UpgradeLine.LineEntity> {
    private static final String PREFIX="exile_core:formed/facades/mounted/";
    private final BlockRenderDispatcher blocks;
    LineRenderer(BlockEntityRendererProvider.Context context) { blocks=context.getBlockRenderDispatcher(); }

    @Override public void render(UpgradeLine.LineEntity be,float partial,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        var state=be.getBlockState();
        if (!(state.getBlock() instanceof UpgradeLine line)) return;
        float stroke=be.stroke(partial);
        var grade=line.grade;
        if (line.distributor) {
            String base=PREFIX+grade.name().toLowerCase(Locale.ROOT)+"_junction_";
            if (grade.ordinal()>=4 && be.indicator()>=0)
                FacadeRenderer.layer(base+(be.indicator()==0?"fault":"on"),pose,out,blocks,light);
            if (stroke>0) {
                pose.pushPose();
                pose.translate(0,Math.sin(Math.PI*stroke)*.05,0);
                FacadeRenderer.layer(base+"pulse",pose,out,blocks,light);
                pose.popPose();
            }
            return;
        }
        if (stroke==0 && grade.ordinal()>1) return;
        String model=PREFIX+grade.name().toLowerCase(Locale.ROOT)+"_span_moving";
        for (var side:Direction.values()) if (UpgradeLine.connected(state,side)) {
            pose.pushPose();
            pose.translate(.5,.5,.5);
            if (side.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(side.getStepY()*90));
            else pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
            if (grade==PanelGrade.PRIMITIVE) {
                // Both halves of a straight run share one world-space displacement.
                int sign=side.getAxisDirection().getStep();
                pose.translate(0,0,sign*Math.sin(stroke*Math.PI*2)*.035);
            } else if (grade==PanelGrade.BRASS) {
                pose.mulPose(Axis.ZP.rotationDegrees(360*stroke*side.getAxisDirection().getStep()));
            } else pose.translate(0,0,stroke*.13);
            pose.translate(-.5,-.5,-.5);
            FacadeRenderer.layer(model,pose,out,blocks,light);
            pose.popPose();
        }
    }

    static void fitting(FrameTool tool,FaceRack rack,Direction side,float partial,PoseStack pose,
                        MultiBufferSource out,BlockRenderDispatcher blocks,int light) {
        if (tool.grade().ordinal()>=4) {
            var state=rack.lamp(side);
            if (state>=0) FacadeRenderer.layer(PREFIX+tool.grade().name().toLowerCase(Locale.ROOT)
                    +(state>=1?"_on":"_fault"),pose,out,blocks,light);
        }
        if (!tool.movable()) return;
        if (tool.linear()) {
            pose.translate(0,tool.travel()*rack.progress(side,partial)/16,0);
        } else {
            pose.translate(.5,.5,0);
            pose.mulPose(Axis.ZP.rotationDegrees(-360*rack.turn(side,partial)));
            pose.translate(-.5,-.5,0);
        }
        FacadeRenderer.layer(tool.model()+"_moving",pose,out,blocks,light);
    }
}
