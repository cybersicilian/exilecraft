package com.cybersicilian.exile_wilderness.client.cavern;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.cavern.Hoplite;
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

/** Renders the Hoplite: Corinthian plumed bronze helm, cuirass, round marble hoplon shield, and raised javelin. */
public final class HopliteRenderer extends MobRenderer<Hoplite, HopliteRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("hoplite"), "main");
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/entity/hoplite.png");

    public HopliteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Hoplite entity) {
        return TEXTURE;
    }

    public static final class Model extends HierarchicalModel<Hoplite> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart leftArm;
        private final ModelPart rightArm;
        private final ModelPart leftLeg;
        private final ModelPart rightLeg;

        Model(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.leftArm = root.getChild("left_arm");
            this.rightArm = root.getChild("right_arm");
            this.leftLeg = root.getChild("left_leg");
            this.rightLeg = root.getChild("right_leg");
        }

        public static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8),
                    PartPose.ZERO);
            head.addOrReplaceChild("crest", CubeListBuilder.create()
                    .texOffs(32, 0).addBox(-1.0F, -13.0F, -5.0F, 2, 5, 11),
                    PartPose.ZERO);
            root.addOrReplaceChild("torso", CubeListBuilder.create()
                    .texOffs(0, 16).addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4)
                    .texOffs(24, 16).addBox(-4.5F, 10.0F, -2.5F, 9, 5, 5),
                    PartPose.ZERO);

            PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(0, 32).addBox(0.0F, -2.0F, -1.5F, 3, 12, 3),
                    PartPose.offset(4.0F, 2.0F, 0.0F));
            leftArm.addOrReplaceChild("shield", CubeListBuilder.create()
                    .texOffs(28, 26).addBox(2.5F, -1.0F, -6.0F, 2, 12, 12),
                    PartPose.ZERO);

            PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(12, 32).addBox(-3.0F, -2.0F, -1.5F, 3, 12, 3),
                    PartPose.offset(-4.0F, 2.0F, 0.0F));
            rightArm.addOrReplaceChild("javelin", CubeListBuilder.create()
                    .texOffs(58, 26).addBox(-0.5F, -10.0F, -0.5F, 1, 18, 1),
                    PartPose.offsetAndRotation(-1.5F, 8.0F, 0.0F, (float) (Math.PI / 2), 0.0F, 0.0F));

            root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                    .texOffs(0, 47).addBox(-1.5F, 0.0F, -1.5F, 3, 12, 3),
                    PartPose.offset(2.0F, 12.0F, 0.0F));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                    .texOffs(12, 47).addBox(-1.5F, 0.0F, -1.5F, 3, 12, 3),
                    PartPose.offset(-2.0F, 12.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Hoplite entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            head.yRot = netHeadYaw * ((float) Math.PI / 180F);
            head.xRot = headPitch * ((float) Math.PI / 180F);
            leftLeg.xRot = Mth.cos(limbSwing * 0.6662F) * 1.2F * limbSwingAmount;
            rightLeg.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.2F * limbSwingAmount;

            if (entity.shieldUp()) {
                // Lock the round hoplon across the chest
                leftArm.xRot = -0.95F;
                leftArm.yRot = -0.65F;
            } else {
                leftArm.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 0.8F * limbSwingAmount;
                leftArm.yRot = 0.0F;
            }

            if (entity.windingThrow()) {
                // Cock the javelin arm high overhead ready to hurl
                rightArm.xRot = -2.45F;
                rightArm.yRot = 0.1F;
            } else {
                rightArm.xRot = -0.55F + Mth.cos(limbSwing * 0.6662F) * 0.6F * limbSwingAmount;
                rightArm.yRot = 0.0F;
            }
        }
    }
}
