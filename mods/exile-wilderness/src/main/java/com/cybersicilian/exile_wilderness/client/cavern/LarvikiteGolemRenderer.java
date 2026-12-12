package com.cybersicilian.exile_wilderness.client.cavern;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteGolem;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders the Larvikite Golem, crossing its heavy stone forearms across its chest during frontal guard. */
public final class LarvikiteGolemRenderer extends MobRenderer<LarvikiteGolem, LarvikiteGolemRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("larvikite_golem"), "main");
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/entity/larvikite_golem.png");
    static final RenderType GLOW = RenderType.eyes(ExileWilderness.id("textures/entity/larvikite_golem_eyes.png"));

    public LarvikiteGolemRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.7F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(LarvikiteGolem entity) {
        return TEXTURE;
    }

    public static final class Model extends HierarchicalModel<LarvikiteGolem> {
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
            root.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.5F, 8, 8, 8),
                    PartPose.offset(0.0F, -4.0F, -1.0F));
            root.addOrReplaceChild("torso", CubeListBuilder.create()
                    .texOffs(0, 16).addBox(-7.0F, -4.0F, -4.5F, 14, 13, 9),
                    PartPose.ZERO);
            root.addOrReplaceChild("waist", CubeListBuilder.create()
                    .texOffs(32, 0).addBox(-4.5F, 9.0F, -3.0F, 9, 4, 6),
                    PartPose.ZERO);
            root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(0, 38).addBox(0.0F, -2.0F, -3.0F, 5, 19, 6),
                    PartPose.offset(7.0F, -2.0F, 0.0F));
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(22, 38).addBox(-5.0F, -2.0F, -3.0F, 5, 19, 6),
                    PartPose.offset(-7.0F, -2.0F, 0.0F));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                    .texOffs(44, 38).addBox(-2.5F, 0.0F, -2.5F, 5, 11, 5),
                    PartPose.offset(3.5F, 13.0F, 0.0F));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                    .texOffs(44, 38).mirror().addBox(-2.5F, 0.0F, -2.5F, 5, 11, 5),
                    PartPose.offset(-3.5F, 13.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(LarvikiteGolem entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            head.yRot = netHeadYaw * ((float) Math.PI / 180F);
            head.xRot = headPitch * ((float) Math.PI / 180F);
            leftLeg.xRot = Mth.cos(limbSwing * 0.66F) * 1.1F * limbSwingAmount;
            rightLeg.xRot = Mth.cos(limbSwing * 0.66F + (float) Math.PI) * 1.1F * limbSwingAmount;

            if (entity.guarding()) {
                // Cross both stone forearms tightly across the chest
                leftArm.xRot = -1.25F;
                leftArm.yRot = -0.58F;
                leftArm.zRot = -0.25F;
                rightArm.xRot = -1.35F;
                rightArm.yRot = 0.58F;
                rightArm.zRot = 0.25F;
            } else {
                leftArm.yRot = 0.0F;
                leftArm.zRot = 0.0F;
                rightArm.yRot = 0.0F;
                rightArm.zRot = 0.0F;
                leftArm.xRot = Mth.cos(limbSwing * 0.66F + (float) Math.PI) * 1.0F * limbSwingAmount;
                rightArm.xRot = Mth.cos(limbSwing * 0.66F) * 1.0F * limbSwingAmount;
            }
        }
    }
}
