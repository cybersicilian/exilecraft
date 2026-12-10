package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.pest.PestEntity;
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
 * The pest: a low rodent body, a blunt head, a bare tail and four short legs. Texture 32 by 16: body at (0,0),
 * head at (20,0), tail at (0,9), legs at (12,9).
 */
public final class PestModel extends HierarchicalModel<PestEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "pest"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart[] legs = new ModelPart[4];

    public PestModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.tail = root.getChild("tail");
        for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        parts.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -2, -3, 4, 3, 6),
                PartPose.offset(0, 21, 0));
        parts.addOrReplaceChild("head", CubeListBuilder.create().texOffs(20, 0).addBox(-1.5F, -1.5F, -3, 3, 3, 3),
                PartPose.offset(0, 20, -3));
        parts.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 9).addBox(-0.5F, -0.5F, 0, 1, 1, 5),
                PartPose.offsetAndRotation(0, 20, 3, -0.3F, 0, 0));
        float[][] at = {{-1.5F, -2}, {1.5F, -2}, {-1.5F, 2}, {1.5F, 2}};
        for (int i = 0; i < 4; i++) {
            parts.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(12, 9).addBox(-0.5F, 0, -0.5F, 1, 2, 1),
                    PartPose.offset(at[i][0], 22, at[i][1]));
        }
        return LayerDefinition.create(mesh, 32, 16);
    }

    @Override
    public ModelPart root() { return root; }

    @Override
    public void setupAnim(PestEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(limbSwing * 1.6F) * 1.2F * limbSwingAmount;
        legs[0].xRot = swing;
        legs[3].xRot = swing;
        legs[1].xRot = -swing;
        legs[2].xRot = -swing;
        tail.yRot = Mth.sin(age * 0.3F) * 0.25F + swing * 0.3F;
    }
}
