package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.entity.WildBird;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The birds' bodies: a small one (perching birds with a short bill or a long one, and the plump quail with hardly a
 * tail) and a wader on stilts with a long neck. The sheets' layout is {@code tools/textures/wild_creatures.py}'s.
 */
public final class WildBirdModel extends HierarchicalModel<WildBird> {
    private final ModelPart root, body, head, leftWing, rightWing, leftLeg, rightLeg;
    private final WildBird.Build build;

    WildBirdModel(ModelPart root, WildBird.Build build) {
        this.root = root;
        this.build = build;
        body = root.getChild("body");
        head = root.getChild("head");
        leftWing = root.getChild("left_wing");
        rightWing = root.getChild("right_wing");
        leftLeg = root.getChild("left_leg");
        rightLeg = root.getChild("right_leg");
    }

    static LayerDefinition layer(WildBird.Build build) {
        return build == WildBird.Build.WADING ? wader() : small(build == WildBird.Build.LONG_BILLED ? 3 : 1,
                build == WildBird.Build.GROUND ? 1 : 4);
    }

    private static LayerDefinition small(int bill, int tail) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-1.5F, -1.5F, -2.5F, 3, 3, 5), PartPose.offsetAndRotation(0, 20.4F, 0, -0.35F, 0, 0));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(8, 8).addBox(-1, -0.5F, 0, 2, 1, tail),
                PartPose.offsetAndRotation(0, -0.8F, 2.2F, 0.25F, 0, 0));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(16, 0)
                .addBox(-1.5F, -2.5F, -2, 3, 3, 3), PartPose.offset(0, 19, -1.8F));
        head.addOrReplaceChild("bill", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -0.9F, -2 - bill, 1, 1, bill), PartPose.ZERO);
        wings(root, CubeListBuilder.create().texOffs(0, 13).addBox(-0.5F, 0, -2, 1, 3, 4),
                CubeListBuilder.create().texOffs(0, 13).mirror().addBox(-0.5F, 0, -2, 1, 3, 4), 1.8F, 19, 0.2F);
        legs(root, CubeListBuilder.create().texOffs(20, 8).addBox(-0.5F, 0, -0.5F, 1, 2, 1), 0.9F, 22);
        return LayerDefinition.create(mesh, 32, 32);
    }

    private static LayerDefinition wader() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2.5F, -2.5F, -4, 5, 5, 8), PartPose.offsetAndRotation(0, 13.5F, 0, -0.2F, 0, 0));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(30, 9).addBox(-1.5F, -1, 0, 3, 2, 3),
                PartPose.offsetAndRotation(0, -0.8F, 3.6F, -0.2F, 0, 0));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(40, 0)
                .addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(0, 12.5F, -4, 0, 0, 0));
        head.addOrReplaceChild("skull", CubeListBuilder.create().texOffs(26, 0).addBox(-1.5F, -3, -2.5F, 3, 3, 4), PartPose.offset(0, -6.5F, 0));
        head.addOrReplaceChild("bill", CubeListBuilder.create().texOffs(48, 0).addBox(-0.5F, -8.2F, -7.5F, 1, 1, 5), PartPose.ZERO);
        wings(root, CubeListBuilder.create().texOffs(0, 13).addBox(-0.5F, 0, -3, 1, 4, 8),
                CubeListBuilder.create().texOffs(0, 13).mirror().addBox(-0.5F, 0, -3, 1, 4, 8), 2.8F, 11, 0);
        legs(root, CubeListBuilder.create().texOffs(26, 8).addBox(-0.5F, 0, -0.5F, 1, 8, 1), 1.2F, 16);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static void wings(PartDefinition root, CubeListBuilder left, CubeListBuilder right, float x, float y, float z) {
        root.addOrReplaceChild("left_wing", left, PartPose.offset(x, y, z));
        root.addOrReplaceChild("right_wing", right, PartPose.offset(-x, y, z));
    }

    private static void legs(PartDefinition root, CubeListBuilder leg, float x, float y) {
        root.addOrReplaceChild("left_leg", leg, PartPose.offset(x, y, 0.4F));
        root.addOrReplaceChild("right_leg", leg, PartPose.offset(-x, y, 0.4F));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WildBird bird, float limbSwing, float limbSwingAmount, float wing, float netHeadYaw, float headPitch) {
        boolean wader = build == WildBird.Build.WADING;
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD * (wader ? 0.6F : 1.0F);
        boolean flying = !bird.onGround() && !bird.isInWater();
        float beat = flying ? 1.0F + wing * 0.9F : 0;
        leftWing.zRot = -beat;
        rightWing.zRot = beat;
        float stride = Mth.cos(limbSwing * (wader ? 0.7F : 1.4F)) * limbSwingAmount;
        leftLeg.xRot = flying ? 1.2F : stride;
        rightLeg.xRot = flying ? 1.2F : -stride;
        body.xRot = (wader ? -0.2F : -0.35F) + (flying ? 0.25F : 0);
    }
}
