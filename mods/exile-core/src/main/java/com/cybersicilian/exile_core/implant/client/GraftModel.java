package com.cybersicilian.exile_core.implant.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Local +x points outwards. Reuse the parent limb's pose, proportions and lighting. */
final class GraftModel {
    private static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath("exile_core","textures/entity/grafts.png");
    private static final ModelPart TENTACLE = build(Kind.KRAKENI,0);
    private static final ModelPart PINCER = build(Kind.CARCINI,32);
    private static final ModelPart HOPPER = build(Kind.RANARI,64);
    private static final ModelPart FLIPPER = build(Kind.MERROW,96);

    private GraftModel() {}

    private static ModelPart build(Kind kind, int u) {
        var mesh = new MeshDefinition();
        var shape = CubeListBuilder.create().texOffs(u,0)
                .addBox(-2,0,-2,4,12,4,new CubeDeformation(.30F));
        switch (kind) {
            case KRAKENI -> {
                shape.texOffs(u,16).addBox(-1,12,-2,4,3,4)
                        .texOffs(u,24).addBox(1,13,-3,4,2,3)
                        .texOffs(u,32).addBox(4,11,-3,2,3,2);
                for (int i=0;i<5;i++)
                    shape.texOffs(u,40).addBox(i%2==0 ? -1.5F : 0,2+i*2,-3,2,1,1);
            }
            case CARCINI -> {
                shape.texOffs(u,16).addBox(-2,6,-3,6,6,6)
                        .texOffs(u,30).addBox(1,11,-3,3,5,5)
                        .texOffs(u,42).addBox(0,15,-3,3,2,4)
                        .texOffs(u,32).addBox(-3,10,-3,2,5,4)
                        .texOffs(u,50).addBox(-2,14,-3,2,1,3);
                for (int i=0;i<3;i++) shape.texOffs(u,55).addBox(4,6+i*2,-1,1,1,2);
            }
            case RANARI -> {
                shape.texOffs(u,16).addBox(-2,2,-3,5,5,6)
                        .texOffs(u,30).addBox(-2,6,1,4,4,3);
                for (int i=-1;i<=1;i++) {
                    shape.texOffs(u,40).addBox(2*i,10,-5,1,2,4);
                    shape.texOffs(u,49).addBox(2*i-.5F,11,i==0 ? -7 : -6,2,1,2);
                }
            }
            case MERROW -> {
                shape.texOffs(u,16).addBox(2,4,-1,2,5,2)
                        .texOffs(u,24).addBox(4,6,0,1,4,2)
                        .texOffs(u,32).addBox(-2,10,-6,5,2,5)
                        .texOffs(u,42).addBox(-2,11,-8,2,1,3)
                        .texOffs(u,42).addBox(1,11,-8,3,1,3);
            }
            default -> throw new IllegalArgumentException("Unknown graft");
        }
        mesh.getRoot().addOrReplaceChild("graft",shape,PartPose.ZERO);
        return LayerDefinition.create(mesh,128,64).bakeRoot().getChild("graft");
    }

    static void draw(PoseStack pose, MultiBufferSource buffer, int light, BodyPart part, Kind kind) {
        var graft = switch (kind) {
            case KRAKENI -> TENTACLE;
            case CARCINI -> PINCER;
            case RANARI -> HOPPER;
            case MERROW -> FLIPPER;
            default -> throw new IllegalArgumentException("Unknown graft");
        };
        if (part.side==BodyPart.Side.RIGHT) pose.scale(-1,1,1);
        graft.render(pose,buffer.getBuffer(RenderType.entityCutoutNoCull(SKIN)),light,OverlayTexture.NO_OVERLAY);
    }
}
