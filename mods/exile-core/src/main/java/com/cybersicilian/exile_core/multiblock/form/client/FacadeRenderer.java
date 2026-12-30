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
final class FacadeRenderer {
    private FacadeRenderer() {}

    static void draw(FormedMasterBlockEntity be,float partial,PoseStack pose,MultiBufferSource out,
                     BlockRenderDispatcher blocks,int fallback) {
        var level=be.getLevel();
        if (level==null) return;
        for (var offset:be.frameOffsets()) {
            var at=be.getBlockPos().offset(offset);
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(be.getBlockPos())) continue;
            var rack=part.rack();
            for (var side:rack.faces()) {
                var module=rack.module(side);
                if (module==null || module.role==Role.PANEL) continue; // MachinePlate draws the interactive surface.
                var near=at.relative(side);
                int light=level.hasChunkAt(near)?LevelRenderer.getLightColor(level,near):fallback;
                pose.pushPose();
                pose.translate(offset.getX()+.5,offset.getY()+.5,offset.getZ()+.5);
                pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
                pose.translate(-.5,-.5,-.5);
                layer(module.model(),pose,out,blocks,light);
                if (module.role.rated()) {
                    float phase=rack.progress(side,partial);
                    if (module.role==Role.RECEIVER || module.role==Role.GENERATOR) pose.translate(0,0,-phase*.04);
                    else pose.translate(0,phase*.31,0);
                    layer(module.model()+"_moving",pose,out,blocks,light);
                }
                pose.popPose();
            }
        }
    }

    private static void layer(String id,PoseStack pose,MultiBufferSource out,BlockRenderDispatcher blocks,int light) {
        var model=FormedMasterRenderer.model(id);
        if (model!=null) blocks.getModelRenderer().renderModel(pose.last(),out.getBuffer(Sheets.cutoutBlockSheet()),
                null,model,1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
