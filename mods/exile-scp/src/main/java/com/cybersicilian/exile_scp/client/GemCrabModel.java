package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.gemcrab.GemCrabEntity;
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
 * The gem crab: a broad flat shell crusted with three crystals, two claws in front and three legs a side. The right
 * claw rises and closes while it holds something. Texture 64 by 32: shell at (0,0), crystals at (0,10), (8,10) and
 * (16,10), claws at (36,0) and (36,6), legs at (50,0).
 */
public final class GemCrabModel extends HierarchicalModel<GemCrabEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "gem_crab"), "main");

    private final ModelPart root;
    private final ModelPart rightClaw;
    private final ModelPart leftClaw;
    private final ModelPart[] legs = new ModelPart[6];

    public GemCrabModel(ModelPart root) {
        this.root = root;
        this.rightClaw = root.getChild("right_claw");
        this.leftClaw = root.getChild("left_claw");
        for (int i = 0; i < 6; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        parts.addOrReplaceChild("shell", CubeListBuilder.create().texOffs(0, 0).addBox(-5, -3, -4, 10, 3, 7),
                PartPose.offset(0, 22, 0));
        parts.addOrReplaceChild("crystal0", CubeListBuilder.create().texOffs(0, 10).addBox(-1, -4, -1, 2, 4, 2),
                PartPose.offsetAndRotation(-2, 19, 0, 0.2F, 0, -0.3F));
        parts.addOrReplaceChild("crystal1", CubeListBuilder.create().texOffs(8, 10).addBox(-1, -3, -1, 2, 3, 2),
                PartPose.offsetAndRotation(2, 19, -1, -0.2F, 0, 0.35F));
        parts.addOrReplaceChild("crystal2", CubeListBuilder.create().texOffs(16, 10).addBox(-1, -5, -1, 2, 5, 2),
                PartPose.offsetAndRotation(0.5F, 19, 1.5F, 0.1F, 0, 0.05F));
        parts.addOrReplaceChild("right_claw", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -1, -4, 3, 2, 4),
                PartPose.offsetAndRotation(-3, 21, -4, 0, 0.3F, 0));
        parts.addOrReplaceChild("left_claw", CubeListBuilder.create().texOffs(36, 6).addBox(-1.5F, -1, -4, 3, 2, 4),
                PartPose.offsetAndRotation(3, 21, -4, 0, -0.3F, 0));
        for (int i = 0; i < 6; i++) {
            boolean right = i < 3;
            float z = -2 + (i % 3) * 2;
            parts.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(50, 0).addBox(right ? -4 : 0, -0.5F, -0.5F, 4, 1, 1),
                    PartPose.offsetAndRotation(right ? -5 : 5, 22, z, 0, 0, right ? -0.6F : 0.6F));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() { return root; }

    @Override
    public void setupAnim(GemCrabEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        for (int i = 0; i < 6; i++) {
            float phase = i % 2 == 0 ? 0 : Mth.PI;
            legs[i].yRot = Mth.cos(limbSwing * 2.0F + phase) * 0.5F * limbSwingAmount;
        }
        boolean holding = entity.held() != null;
        rightClaw.xRot = holding ? -0.9F : Mth.sin(age * 0.05F) * 0.05F;
        rightClaw.yRot = holding ? 0.05F : 0.3F;
        leftClaw.xRot = Mth.sin(age * 0.05F + 1.0F) * 0.05F;
    }
}
