package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.Crystalback;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * PLACEHOLDER look for the crystalback (#1514) until its remodel draft (tools/textures/creature_drafts/briefs.py): a
 * pale shrew of boxes, and on its back a cluster of crystal spikes drawn from a grey skin
 * ({@code textures/entity/crystalback_crystal.png}) tinted the gem's colour, a little lit from within so a crystal
 * shows in the dark. One model for every gem; only the tint changes.
 */
public final class CrystalbackRenderer extends MobRenderer<Crystalback, CrystalbackRenderer.Model> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("crystalback"), "main");
    private static final ResourceLocation BODY = ExileWilderness.id("textures/entity/crystalback.png");
    private static final ResourceLocation CRYSTAL = ExileWilderness.id("textures/entity/crystalback_crystal.png");
    /** Block light the crystal is drawn at, at least: a faint glint in a dark cave. */
    private static final int GLINT = 10;

    public CrystalbackRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.2F);
        addLayer(new CrystalLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Crystalback critter) {
        return BODY;
    }

    /** The crystal, drawn alone over the body in its gem's colour. */
    static final class CrystalLayer extends RenderLayer<Crystalback, Model> {
        CrystalLayer(RenderLayerParent<Crystalback, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Crystalback critter, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float netHeadYaw, float headPitch) {
            if (critter.isInvisible()) return;
            int lit = LightTexture.pack(Math.max(LightTexture.block(light), GLINT), LightTexture.sky(light));
            int argb = 0xFF000000 | critter.colour();
            getParentModel().renderCrystal(pose, buffers.getBuffer(RenderType.entityTranslucent(CRYSTAL)), lit,
                    LivingEntityRenderer.getOverlayCoords(critter, 0.0F), argb);
        }
    }

    /** A body with head, tail and four legs; the crystal a child of the body, hidden in the body's own pass. */
    public static final class Model extends HierarchicalModel<Crystalback> {
        private final ModelPart root, body, head, tail, crystal;
        private final ModelPart[] legs = new ModelPart[4];

        Model(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            tail = body.getChild("tail");
            crystal = body.getChild("crystal");
            for (int i = 0; i < legs.length; i++) legs[i] = root.getChild("leg_" + i);
        }

        public static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            // Body 4 wide, 3 tall, 6 long, its belly a block's 2/16 off the ground (y 24 is the feet).
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -3, -3, 4, 3, 6),
                    PartPose.offset(0, 22, 0));
            body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 9).addBox(-1.5F, -1.5F, -3, 3, 3, 3)
                    .texOffs(12, 9).addBox(-0.5F, -0.5F, -5, 1, 1, 2), PartPose.offset(0, -1.5F, -3));
            body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 15).addBox(-0.5F, -0.5F, 0, 1, 1, 4),
                    PartPose.offset(0, -1.5F, 3));
            // Three spikes leaning out of the back, the middle one tallest: the gem's crystal.
            body.addOrReplaceChild("crystal", CubeListBuilder.create().texOffs(0, 20).addBox(-1, -5, -1, 2, 5, 2)
                    .texOffs(8, 20).addBox(-2.5F, -3, 0, 1.5F, 3, 1.5F).texOffs(14, 20).addBox(1, -3.5F, -1.5F, 1.5F, 3.5F, 1.5F),
                    PartPose.offsetAndRotation(0, -3, 0, 0.15F, 0, 0));
            float[][] at = {{-1.5F, -2}, {1.5F, -2}, {-1.5F, 2}, {1.5F, 2}};
            for (int i = 0; i < 4; i++) {
                root.addOrReplaceChild("leg_" + i, CubeListBuilder.create().texOffs(20, 0).addBox(-0.5F, 0, -0.5F, 1, 2, 1),
                        PartPose.offset(at[i][0], 22, at[i][1]));
            }
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Crystalback critter, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            root().getAllParts().forEach(ModelPart::resetPose);
            crystal.visible = false;
            head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.5F;
            head.xRot = headPitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 0.6F) * 0.03F;   // the snout's sniff
            tail.yRot = Mth.sin(age * 0.2F) * 0.25F;
            for (int i = 0; i < legs.length; i++) {
                legs[i].xRot = Mth.cos(limbSwing * 1.6F + (i == 0 || i == 3 ? 0 : Mth.PI)) * 1.2F * limbSwingAmount;
            }
        }

        /** Draws the crystal alone, placed as the body places it. */
        void renderCrystal(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int argb) {
            pose.pushPose();
            root.translateAndRotate(pose);
            body.translateAndRotate(pose);
            crystal.visible = true;
            crystal.render(pose, buffer, light, overlay, argb);
            crystal.visible = false;
            pose.popPose();
        }
    }
}
