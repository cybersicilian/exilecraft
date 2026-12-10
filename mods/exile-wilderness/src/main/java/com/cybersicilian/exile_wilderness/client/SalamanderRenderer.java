package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.Salamander;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The fire salamander and the newt (#1779): one low body with four legs and a tail that sweeps. */
public final class SalamanderRenderer extends MobRenderer<Salamander, SalamanderRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("salamander"), "main");
    private final ResourceLocation texture;

    public SalamanderRenderer(EntityRendererProvider.Context ctx, Salamander.Kind kind) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.2F);
        texture = ExileWilderness.id("textures/entity/salamander/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Salamander s) {
        return texture;
    }

    @Override
    protected void scale(Salamander s, PoseStack pose, float partialTick) {
        float k = (s.kind == Salamander.Kind.NEWT ? 0.7F : 1.0F) * (s.isBaby() ? 0.55F : 1.0F);
        pose.scale(k, k, k);
    }

    public static final class Model extends HierarchicalModel<Salamander> {
        private static final String[] LEGS = {"leg_fl", "leg_fr", "leg_bl", "leg_br"};
        private final ModelPart root, head, tail, tip;
        private final ModelPart[] legs = new ModelPart[4];

        Model(ModelPart root) {
            this.root = root;
            head = root.getChild("head");
            tail = root.getChild("tail");
            tip = tail.getChild("tip");
            for (int i = 0; i < 4; i++) legs[i] = root.getChild(LEGS[i]);
        }

        public static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, 20.5F, -3, 3, 2, 7), PartPose.ZERO);
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 9).addBox(-2, -1, -4, 4, 2, 4), PartPose.offset(0, 21.4F, -2.8F));
            PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(13, 0).addBox(-1, -0.5F, 0, 2, 2, 4), PartPose.offset(0, 21, 3.8F));
            tail.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(16, 9).addBox(-0.5F, -0.3F, 0, 1, 1, 4), PartPose.offset(0, 0, 3.8F));
            float[][] at = {{1.4F, -2}, {-1.4F, -2}, {1.4F, 2.5F}, {-1.4F, 2.5F}};
            for (int i = 0; i < 4; i++) {
                root.addOrReplaceChild(LEGS[i], CubeListBuilder.create().texOffs(0, 15).addBox(i % 2 == 0 ? 0 : -2, 0, -0.5F, 2, 2, 1),
                        PartPose.offset(at[i][0], 22, at[i][1]));
            }
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Salamander s, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            float sway = Mth.sin(limbSwing * 0.9F) * (0.1F + limbSwingAmount * 0.6F);
            head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.5F;
            tail.yRot = sway;
            tip.yRot = sway * 1.3F;
            for (int i = 0; i < 4; i++) legs[i].yRot = Mth.sin(limbSwing * 0.9F + (i == 0 || i == 3 ? 0 : Mth.PI)) * limbSwingAmount;
        }
    }
}
