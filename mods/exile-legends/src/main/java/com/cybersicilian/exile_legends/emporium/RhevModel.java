package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Rhev Boul's own model: a gremlin a block tall, a big head with huge ears and a long nose, a waistcoat of pockets.
 * 64x64 skin ({@code textures/entity/rhev_boul.png}, drawn by {@code tools/emporium/rhev_skin.py}). Idle: the ears
 * twitch, the nose sniffs, he shifts his weight and his arms fidget.
 */
final class RhevModel extends EntityModel<RhevBoulEntity> {
    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart nose;
    private final ModelPart leftEar;
    private final ModelPart rightEar;
    private final ModelPart leftArm;
    private final ModelPart rightArm;

    RhevModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        nose = head.getChild("nose");
        leftEar = head.getChild("left_ear");
        rightEar = head.getChild("right_ear");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        PartDefinition head = p.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, 12, 0));
        head.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(32, 0).addBox(-1, 0, -3, 2, 5, 3), PartPose.offset(0, -4, -4));
        head.addOrReplaceChild("left_ear",
                CubeListBuilder.create().texOffs(0, 16).addBox(0, -3, -1, 6, 5, 1), PartPose.offsetAndRotation(4, -5, 0, 0, 0, -0.2F));
        head.addOrReplaceChild("right_ear",
                CubeListBuilder.create().texOffs(14, 16).addBox(-6, -3, -1, 6, 5, 1), PartPose.offsetAndRotation(-4, -5, 0, 0, 0, 0.2F));
        p.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 24).addBox(-3, 0, -2, 6, 7, 4)
                        .texOffs(20, 24).addBox(-3, 0, -2, 6, 7, 4, new CubeDeformation(0.25F)),
                PartPose.offset(0, 12, 0));
        p.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(40, 24).addBox(0, -1, -1, 2, 7, 2), PartPose.offset(3, 13, 0));
        p.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(48, 24).addBox(-2, -1, -1, 2, 7, 2), PartPose.offset(-3, 13, 0));
        p.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 40).addBox(-1, 0, -1.5F, 3, 5, 3), PartPose.offset(1, 19, 0));
        p.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(12, 40).addBox(-2, 0, -1.5F, 3, 5, 3), PartPose.offset(-1, 19, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RhevBoulEntity rhev, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        boolean seated = rhev instanceof BoulDelegate;
        if (rhev instanceof BoulDelegate delegate && delegate.frozen()) age = 0;
        root.getChild("left_leg").xRot = root.getChild("right_leg").xRot = seated ? -1.45F : 0F;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        float twitch = Math.max(0, Mth.sin(age * 0.37F)) * Math.max(0, Mth.sin(age * 0.11F));
        leftEar.zRot = -0.2F - twitch * 0.5F;
        rightEar.zRot = 0.2F + Math.max(0, Mth.sin(age * 0.29F + 2)) * 0.4F;
        nose.xRot = Mth.sin(age * 0.6F) * 0.08F * Math.max(0, Mth.sin(age * 0.09F));
        leftArm.xRot = Mth.sin(age * 0.23F) * 0.25F - 0.3F;
        rightArm.xRot = Mth.cos(age * 0.19F) * 0.25F - 0.3F;
        root.y = seated ? 4.8F : Mth.sin(age * 0.08F) * 0.2F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buf, int light, int overlay, int color) {
        root.render(pose, buf, light, overlay, color);
    }
}
