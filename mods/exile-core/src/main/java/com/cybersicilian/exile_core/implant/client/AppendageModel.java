package com.cybersicilian.exile_core.implant.client;

import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.implant.Appendages.Organ;
import com.cybersicilian.exile.rules.implant.Appendages.Site;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Plates in the atlas are arranged by site, then by the saved variant code. */
final class AppendageModel {
    private static final ResourceLocation SKIN=ResourceLocation.fromNamespaceAndPath("exile_core","textures/entity/appendages.png");
    private static final ModelPart[] MODELS=new ModelPart[Organ.values().length];
    static {
        for (var organ : Organ.values()) MODELS[organ.ordinal()]=build(organ);
    }

    private static ModelPart build(Organ organ) {
        var mesh=new MeshDefinition();
        var cubes=CubeListBuilder.create();
        int u=64*(organ.code-1);
        switch (organ.site) {
            case BROW -> {
                cubes.texOffs(u,0).addBox(-2.5F,-8,-5.3F,5,3,1)
                        .texOffs(u,5).addBox(-1.5F,-9,-5,3,1,1)
                        .texOffs(u,7).addBox(-.5F,-10,-5,1,1,1);
            }
            case BACK -> {
                boolean veil=organ==Organ.SPORE;
                cubes.texOffs(u,10).addBox(0,-1,-1,9,3,2)
                        .texOffs(u,16).addBox(6,-4,-1,8,4,2)
                        .texOffs(u,23).addBox(11,-6,-1,6,3,2);
                for (int i=0;i<7;i++) {
                    int length=veil ? 8+(int)(5*Math.sin(i*.53)) : 7+i;
                    cubes.texOffs(u+8*i,30).addBox(3+2*i,1-i,0,3,length,1);
                    cubes.texOffs(u+8*i,46).addBox(4+2*i,length-i+1,0,2,veil ? 1 : 2,1);
                }
                if (veil) for (int i=0;i<3;i++)
                    cubes.texOffs(u+23,12).addBox(6+4*i,-2*i, -1.2F,3,3,1);
            }
            case SPINE -> {
                for (int i=0;i<9;i++) {
                    var tuft=organ==Organ.RING;
                    int width=tuft ? (i<7 ? 4 : 3) : (i<4 ? 3 : 2);
                    cubes.texOffs(u+16*(i%4),51).addBox(-width/2F,i<5 ? i : 10-i,2*i,width,width,3);
                }
                if (organ==Organ.EMBER) cubes.texOffs(u,59).addBox(-1.5F,0,17,3,3,2);
                if (organ==Organ.COIL) cubes.texOffs(u,59).addBox(-1,-1,17,2,3,2);
            }
        }
        mesh.getRoot().addOrReplaceChild("part",cubes,PartPose.ZERO);
        return LayerDefinition.create(mesh,192,64).bakeRoot().getChild("part");
    }

    static void draw(PoseStack stack, MultiBufferSource buffer,int light,PlayerModel<?> model,Appendages body,float time,boolean grounded) {
        var out=buffer.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        for (var site : Site.values()) {
            var organ=body.at(site);
            if (organ==null) continue;
            var anchor=site==Site.BROW ? model.head : model.body;
            if (!anchor.visible) continue;
            stack.pushPose();
            anchor.translateAndRotate(stack);
            var piece=MODELS[organ.ordinal()];
            if (site==Site.BACK) {
                float beat=(float)Math.sin(time*(grounded ? .095 : .48));
                for (int side=-1;side<=1;side+=2) {
                    stack.pushPose();
                    stack.translate(side*.105F,.195F,.21F);
                    stack.scale(side,1,1);
                    stack.mulPose(Axis.YP.rotationDegrees(-25+beat*(grounded ? 5 : 22)));
                    stack.mulPose(Axis.ZP.rotationDegrees((grounded ? -8 : -18)+beat*5));
                    piece.render(stack,out,light,OverlayTexture.NO_OVERLAY);
                    stack.popPose();
                }
            } else {
                if (site==Site.SPINE) {
                    stack.translate(0,.61,.135);
                    stack.mulPose(Axis.YP.rotationDegrees(42+18*(float)Math.sin(time*.12)));
                    stack.mulPose(Axis.XP.rotationDegrees(6*(float)Math.sin(time*.17)));
                }
                piece.render(stack,out,light,OverlayTexture.NO_OVERLAY);
            }
            stack.popPose();
        }
    }
}
