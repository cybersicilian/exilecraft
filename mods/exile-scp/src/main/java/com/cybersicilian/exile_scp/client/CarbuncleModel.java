package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * The carbuncle: a gripping disc against the ceiling, a hanging sack of a body, and a ring of lips at the bottom.
 * The tentacle is drawn by the renderer from {@link #segment()} and {@link #tip()}, repeated along its length, so
 * those two parts sit outside the hanging body. Texture 64 by 32.
 */
public final class CarbuncleModel extends HierarchicalModel<CarbuncleEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "carbuncle"), "main");

    private final ModelPart root;
    private final ModelPart hang;
    private final ModelPart body;
    private final ModelPart mouth;
    private final ModelPart segment;
    private final ModelPart tip;

    public CarbuncleModel(ModelPart root) {
        this.root = root;
        this.hang = root.getChild("hang");
        this.body = hang.getChild("body");
        this.mouth = hang.getChild("mouth");
        this.segment = root.getChild("segment");
        this.tip = root.getChild("tip");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        PartDefinition hang = parts.addOrReplaceChild("hang", CubeListBuilder.create(), PartPose.ZERO);
        hang.addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 0).addBox(-5, 0, -5, 10, 1, 10),
                PartPose.offset(0, 14, 0));
        hang.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 11).addBox(-4, 0, -4, 8, 7, 8),
                PartPose.offset(0, 15, 0));
        hang.addOrReplaceChild("mouth", CubeListBuilder.create().texOffs(32, 11).addBox(-3, 0, -3, 6, 2, 6),
                PartPose.offset(0, 22, 0));
        parts.addOrReplaceChild("segment", CubeListBuilder.create().texOffs(40, 0).addBox(-1, -1, -1, 2, 2, 2), PartPose.ZERO);
        parts.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(48, 0).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() { return root; }

    public ModelPart segment() { return segment; }

    public ModelPart tip() { return tip; }

    @Override
    public void setupAnim(CarbuncleEntity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        boolean feeding = entity.held() != null;
        float breath = Mth.sin(age * (feeding ? 0.45F : 0.08F));
        body.xScale = body.zScale = 1.0F + breath * (feeding ? 0.08F : 0.03F);
        body.yScale = 1.0F - breath * 0.02F;
        mouth.xScale = mouth.zScale = 1.0F + Mth.sin(age * (feeding ? 0.9F : 0.12F)) * (feeding ? 0.18F : 0.05F);
    }

    /** Only the hanging body: the tentacle parts are drawn by the renderer. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        hang.render(pose, buffer, light, overlay, color);
    }
}
