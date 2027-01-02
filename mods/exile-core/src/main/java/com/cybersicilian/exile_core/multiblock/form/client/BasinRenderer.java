package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.power.mill.MillstoneBasin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;

/** Each stone rolls on an axle radial to the spindle. The same transforms are used in the panel. */
final class BasinRenderer {
    private BasinRenderer() {}

    static boolean draw(FormedMasterBlockEntity m,FormLook.Signature pin,BakedModel carrier,
                        BlockRenderDispatcher blocks,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        boolean wide=MillstoneBasin.WIDE.equals(m.definition());
        if (!wide && !MillstoneBasin.ID.equals(m.definition())) return false;
        var runner=FormedMasterRenderer.model(m.model()+"_runner");
        if (runner==null) return false;
        float degrees=MillstoneBasin.degrees(m,partial);
        int count=wide ? 4 : 2;
        float orbit=wide ? 36f : 21f;
        float radius=wide ? 12f : 10.5f;
        pose.pushPose();
        pose.translate(pin.px()/16f,pin.py()/16f,pin.pz()/16f);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        pose.pushPose();
        pose.scale(pin.scale(),pin.scale(),pin.scale());
        render(blocks,carrier,pose,buffers,light);
        pose.popPose();
        int material=m.data().getByte("grist_kind");
        var path=ProcessRoutes.get(m.model());
        if (material!=0 && (path==null || path.action()!=ProcessRoutes.Action.GRIND
                || MillstoneBasin.travel(m,partial)>.10f)) {
            var grist=FormedMasterRenderer.model(m.model()+(material==1 ? "_grain":"_grit"));
            if (grist!=null) {
                pose.pushPose();
                pose.scale(pin.scale(),pin.scale(),pin.scale());
                render(blocks,grist,pose,buffers,light);
                pose.popPose();
            }
        }
        for (int i=0;i<count;i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i*360f/count));
            pose.translate(orbit/16f,0,0);
            pose.mulPose(Axis.XP.rotationDegrees(-degrees*orbit/radius));
            render(blocks,runner,pose,buffers,light);
            pose.popPose();
        }
        pose.popPose();
        return true;
    }

    private static void render(BlockRenderDispatcher blocks,BakedModel model,PoseStack pose,MultiBufferSource buffers,int light) {
        pose.translate(-.5,-.5,-.5);
        blocks.getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),null,
                model,1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
