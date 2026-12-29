package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** Marbled shoulders, a surgeon's head mirror, two lifting arms and a smaller pair for stitching. */
final class MeatboyModel extends EntityModel<Meatboy> {
    private final ModelPart root, head, liftLeft, liftRight, sewLeft, sewRight;

    MeatboyModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        liftLeft = root.getChild("lift_left");
        liftRight = root.getChild("lift_right");
        sewLeft = root.getChild("sew_left");
        sewRight = root.getChild("sew_right");
    }

    static LayerDefinition layer() {
        var mesh = new MeshDefinition();
        var p = mesh.getRoot();
        p.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0,0).addBox(-6,-9,-6,12,10,10)
                .texOffs(48,0).addBox(-4,0,-6.5F,9,3,8)
                .texOffs(80,0).addBox(-1,-11,-7,5,5,1),
                PartPose.offset(0,3,-3));
        p.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0,22).addBox(-8,1,-5,16,14,11)
                .texOffs(56,22).addBox(-6,4,-5.5F,12,13,1)
                .texOffs(88,22).addBox(-7,-1,1,13,6,6),PartPose.ZERO);
        for (int s : new int[]{-1,1}) {
            String side=s<0 ? "right" : "left";
            p.addOrReplaceChild("lift_"+side,CubeListBuilder.create()
                    .texOffs(s<0 ? 0 : 32,50).addBox(-3.5F,-3,-3.5F,7,12,7)
                    .texOffs(64,50).addBox(-3,9,-4,6,5,7),PartPose.offset(s*10,3,1));
            p.addOrReplaceChild("sew_"+side,CubeListBuilder.create()
                    .texOffs(94,50).addBox(-2,-1,-2,4,10,4)
                    .texOffs(94,66).addBox(-1.5F,8,-2,3,4,4),PartPose.offset(s*7,10,-4));
            p.addOrReplaceChild("leg_"+side,CubeListBuilder.create()
                    .texOffs(0,72).addBox(-3,0,-3,6,9,6),PartPose.offset(s*4,15,1));
        }
        return LayerDefinition.create(mesh,128,128);
    }

    @Override public void setupAnim(Meatboy tech, float swing, float amount, float age, float yaw, float pitch) {
        float breath=Mth.sin(age*.074F);
        head.xRot=pitch*Mth.DEG_TO_RAD+.035F*breath;
        head.yRot=Mth.clamp(yaw,-45,45)*Mth.DEG_TO_RAD;
        head.y=3+.29F*breath;
        liftLeft.xRot=-.42F+.12F*breath;
        liftRight.xRot=-.5F-.1F*breath;
        liftLeft.zRot=-.14F;
        liftRight.zRot=.14F;
        sewLeft.xRot=-1.28F+.18F*Mth.sin(age*.21F);
        sewRight.xRot=-1.17F+.20F*Mth.cos(age*.19F);
        sewLeft.yRot=.43F;
        sewRight.yRot=-.43F;
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer buf, int light, int overlay, int color) {
        root.render(pose,buf,light,overlay,color);
    }
}
