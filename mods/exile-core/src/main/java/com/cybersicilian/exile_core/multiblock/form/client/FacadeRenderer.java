package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Fittings stay in world space even while the machinery between the frames moves.
 * A server commit opens the gate or closes the contacts. Queries cannot trigger them. */
final class FacadeRenderer implements net.minecraft.client.renderer.blockentity.BlockEntityRenderer<FormedPartBlockEntity> {
    private final BlockRenderDispatcher blocks;

    FacadeRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        blocks=context.getBlockRenderDispatcher();
    }

    @Override public boolean shouldRender(FormedPartBlockEntity part,net.minecraft.world.phys.Vec3 camera) {
        return part.fitted() && com.cybersicilian.exile_core.multiblock.form.MachineFrame.staged(part.getBlockState())
                && camera.closerThan(net.minecraft.world.phys.Vec3.atCenterOf(part.getBlockPos()),48);
    }

    @Override public void render(FormedPartBlockEntity part,float partial,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        if (part.fitted() && com.cybersicilian.exile_core.multiblock.form.MachineFrame.staged(part.getBlockState())) {
            drawFace(part,net.minecraft.core.BlockPos.ZERO,partial,pose,out,blocks,light,
                    part.masterPos().equals(part.getBlockPos()));
            if (part.nativeWindow()!=null) NativeDisplay.draw(part,partial,pose,out,light);
        }
    }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(FormedPartBlockEntity part) {
        return NativeDisplay.bounds(part);
    }

    static void draw(FormedMasterBlockEntity be,float partial,PoseStack pose,MultiBufferSource out,
                     BlockRenderDispatcher blocks,int fallback) {
        var level=be.getLevel();
        if (level==null) return;
        for (var offset:be.frameOffsets()) {
            var at=be.getBlockPos().offset(offset);
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(be.getBlockPos())) continue;
            drawFace(part,offset,partial,pose,out,blocks,fallback,false);
        }
    }

    private static void drawFace(FormedPartBlockEntity part,net.minecraft.core.BlockPos offset,float partial,
            PoseStack pose,MultiBufferSource out,BlockRenderDispatcher blocks,int fallback,boolean loose) {
        var level=part.getLevel();
        if (level==null) return;
        var at=part.getBlockPos();
        var rack=part.rack();
        for (var side:rack.faces()) {
            var module=rack.module(side);
            if (module==null) continue;
            var near=at.relative(side);
            int light=level.hasChunkAt(near)?LevelRenderer.getLightColor(level,near):fallback;
            pose.pushPose();
            pose.translate(offset.getX()+.5,offset.getY()+.5,offset.getZ()+.5);
            pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
            pose.translate(-.5,-.5,-.5);
            boolean panel=module.role()==Role.PANEL;
            layer(module.model()+(panel&&!loose?"_base":""),pose,out,blocks,light);
            if (module instanceof com.cybersicilian.exile_core.multiblock.form.FrameTool tool)
                LineRenderer.fitting(tool,rack,side,partial,pose,out,blocks,light);
            else if (!loose) join(part,side,module,pose,out,blocks,light);
            if (panel && !part.stationFamily().isEmpty())
                instrument(part,side,module.grade(),partial,pose,out,blocks,light);
            if (module.role().rated()) {
                float phase=rack.progress(side,partial);
                if (module.role()==Role.OPTICAL) pose.translate(0,0,-phase*.018);
                else if (module.role()==Role.RECEIVER || module.role()==Role.GENERATOR) pose.translate(0,0,-phase*.04);
                else pose.translate(0,phase*.31,0);
                layer(module.model()+"_moving",pose,out,blocks,light);
            } else if (module.role()==Role.SHAFT || module.role()==Role.DYNAMO) {
                float mark=Math.max(0,rack.pointer(side,partial));
                pose.translate(.5,.5,0);
                float rate=(module.role()==Role.SHAFT?128:256)/15f;
                pose.mulPose(Axis.ZP.rotationDegrees(-.3f*rate*mark*((level.getGameTime()%1200)+partial)));
                pose.translate(-.5,-.5,0);
                layer(module.model()+"_moving",pose,out,blocks,light);
            } else if (module.role()==Role.CRANK) {
                pose.translate(.5,.5,0);
                pose.mulPose(Axis.ZP.rotationDegrees(-360*rack.turn(side,partial)));
                pose.translate(-.5,-.5,0);
                layer(module.model()+"_moving",pose,out,blocks,light);
            } else if (module.role()==Role.SIGNAL || module.role()==Role.RELAY || module.role()==Role.METER) {
                float mark=rack.pointer(side,partial);
                pose.translate(0,mark<0?mark/16f:mark/30f,0);
                layer(module.model()+"_moving",pose,out,blocks,light);
            }
            pose.popPose();
        }
    }

    /** The face is authored toward north. Local right, up, left, down rotate with the housing.
     * Only the same owner and outward face may contribute to a common rail. */
    private static void join(FormedPartBlockEntity part,net.minecraft.core.Direction side,
                             com.cybersicilian.exile_core.multiblock.form.FacadeItem module,
                             PoseStack pose,MultiBufferSource out,BlockRenderDispatcher blocks,int light) {
        var world=part.getLevel();
        if (world==null || !side.getAxis().isHorizontal()) return;
        boolean panel=module.role()==Role.PANEL;
        int joined=0;
        for (int edge=0;edge<4;edge++) {
            var step=switch (edge) {
                case 0->side.getClockWise();
                case 1->net.minecraft.core.Direction.UP;
                case 2->side.getCounterClockWise();
                default->net.minecraft.core.Direction.DOWN;
            };
            var near=part.getBlockPos().relative(step);
            if (world.hasChunkAt(near) && world.getBlockEntity(near) instanceof FormedPartBlockEntity other
                    && other.fitted() && part.masterPos().equals(other.masterPos())) {
                var neighbor=other.rack().module(side);
                // Panels share a glass surface. Other fittings share a two-piece strap only
                // when the actual housings match. Each clasp ends at the exact cell boundary.
                if (neighbor!=null && (panel ? neighbor.role()==Role.PANEL : neighbor==module))
                    joined|=1<<edge;
            }
        }
        if (!panel && joined==0) return;
        for (int edge=0;edge<4;edge++) {
            boolean seam=(joined&(1<<edge))!=0;
            if (!panel && !seam) continue;
            pose.pushPose();
            pose.translate(.5,.5,0);
            pose.mulPose(Axis.ZP.rotationDegrees(90*edge));
            pose.translate(-.5,-.5,0);
            if (!panel) layer("exile_core:formed/facades/clasp",pose,out,blocks,light);
            else {
                layer(module.model()+(seam?"_bridge":"_rim"),pose,out,blocks,light);
                if (!seam && (joined&(1<<((edge+1)%4)))==0)
                    layer(module.model()+"_bolt",pose,out,blocks,light);
            }
            pose.popPose();
        }
    }

    /** Only commissions and readings move a station gauge. A parked cross
     * means no result. Even the beam dial stops when the sampling stroke ends. */
    private static void instrument(FormedPartBlockEntity part,net.minecraft.core.Direction side,
            com.cybersicilian.exile_core.multiblock.form.PanelGrade grade,float partial,
            PoseStack pose,MultiBufferSource out,BlockRenderDispatcher blocks,int light) {
        String name=part.stationFamily();
        String age=grade.name().toLowerCase(java.util.Locale.ROOT);
        String path="exile_core:formed/facades/stations/"+age+"_"+name.substring(name.indexOf(':')+1);
        layer(path,pose,out,blocks,light);
        var rack=part.rack();
        float reading=rack.pointer(side,partial);
        if (reading<0) layer("exile_core:formed/facades/mounted/"+age+"_fault",pose,out,blocks,light);
        float u=Math.clamp(reading/15f,0f,1f);
        pose.pushPose();
        pose.translate(.5,.5,0);
        switch (name) {
            case "exile_core:clean_room" -> pose.mulPose(Axis.ZP.rotationDegrees(-115+230*u));
            case "exile_core:greenhouse" -> pose.translate((u-.5)*.49,0,0);
            case "exile_core:grow_room" -> pose.translate((u-.5)*.39,0,0);
            case "hbm:rbmk" -> pose.translate(0,(u-.5)*.36,0);
            case "oritech:reactor_controller" -> pose.translate(0,(u-.5)*.25,0);
            case "oritech:accelerator_controller" ->
                    pose.mulPose(Axis.ZP.rotationDegrees(75*u+(reading>0?360*rack.turn(side,partial):0)));
        }
        pose.translate(-.5,-.5,0);
        layer(path+"_moving",pose,out,blocks,light);
        pose.popPose();
    }

    static void layer(String id,PoseStack pose,MultiBufferSource out,BlockRenderDispatcher blocks,int light) {
        var model=FormedMasterRenderer.model(id);
        if (model!=null) blocks.getModelRenderer().renderModel(pose.last(),out.getBuffer(Sheets.cutoutBlockSheet()),
                null,model,1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
