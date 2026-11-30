package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.composer.ComposerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Composer: long stilted legs, a narrow porcelain torso with holes through the chest, a small head with two
 * horns, and arms that hang past its knees and end in hooked fingers. About 3.2 blocks tall. Texture 64 by 64.
 */
public final class ComposerModel extends HierarchicalModel<ComposerEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "composer"), "main");

    private final ModelPart root;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    public ComposerModel(ModelPart root) {
        this.root = root;
        this.torso = root.getChild("torso");
        this.head = torso.getChild("head");
        this.leftArm = torso.getChild("left_arm");
        this.rightArm = torso.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        parts.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, 0, -1.5F, 3, 22, 3),
                PartPose.offset(2.5F, 2, 0));
        parts.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(12, 0).addBox(-1.5F, 0, -1.5F, 3, 22, 3),
                PartPose.offset(-2.5F, 2, 0));
        PartDefinition torso = parts.addOrReplaceChild("torso", CubeListBuilder.create()
                        .texOffs(0, 29).addBox(-5, -16, -3, 10, 16, 6)
                        .texOffs(32, 29).addBox(-4, 0, -2, 8, 3, 4),
                PartPose.offset(0, -1, 0));
        PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 36).addBox(-2.5F, -5, -2.5F, 5, 5, 5),
                PartPose.offset(0, -16, -0.5F));
        head.addOrReplaceChild("left_horn", CubeListBuilder.create().texOffs(52, 36).addBox(-0.5F, -5, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(2.0F, -4, 0, 0, 0, 0.35F));
        head.addOrReplaceChild("right_horn", CubeListBuilder.create().texOffs(56, 36).addBox(-0.5F, -5, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(-2.0F, -4, 0, 0, 0, -0.35F));
        PartDefinition leftArm = torso.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(24, 0).addBox(-1.5F, 0, -1.5F, 3, 26, 3),
                PartPose.offset(6.5F, -15, 0));
        leftArm.addOrReplaceChild("left_hand", CubeListBuilder.create().texOffs(48, 0).addBox(-1.5F, 0, -2.5F, 3, 3, 2),
                PartPose.offsetAndRotation(0, 26, 0, -0.6F, 0, 0));
        PartDefinition rightArm = torso.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, 0, -1.5F, 3, 26, 3),
                PartPose.offset(-6.5F, -15, 0));
        rightArm.addOrReplaceChild("right_hand", CubeListBuilder.create().texOffs(48, 5).addBox(-1.5F, 0, -2.5F, 3, 3, 2),
                PartPose.offsetAndRotation(0, 26, 0, -0.6F, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() { return root; }

    @Override
    public void setupAnim(ComposerEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float walk = Mth.cos(limbSwing * 0.35F) * 0.9F * limbSwingAmount;
        leftLeg.xRot = walk;
        rightLeg.xRot = -walk;
        // A slight stoop, and the head cocked, listening for nothing.
        torso.xRot = 0.12F + Mth.sin(age * 0.03F) * 0.03F;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        head.zRot = Mth.sin(age * 0.021F) * 0.12F;
        float sway = Mth.sin(age * 0.05F) * 0.06F;
        if (entity.isReaching()) {
            leftArm.xRot = rightArm.xRot = -2.2F;
            leftArm.zRot = -0.25F;
            rightArm.zRot = 0.25F;
        } else {
            float swing = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) * -1.8F : 0;
            leftArm.xRot = -walk * 0.6F + sway;
            rightArm.xRot = walk * 0.6F - sway + swing;
            leftArm.zRot = -0.06F;
            rightArm.zRot = 0.06F + (attackTime > 0 ? Mth.sin(attackTime * Mth.PI) * 0.6F : 0);
        }
    }
}
