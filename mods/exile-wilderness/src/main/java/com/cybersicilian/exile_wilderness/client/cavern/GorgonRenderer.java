package com.cybersicilian.exile_wilderness.client.cavern;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.cavern.Gorgon;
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

/** Renders the Gorgon: writhing crown of six stone-and-bronze serpents, glowing emerald eyes, and slithering tail. */
public final class GorgonRenderer extends MobRenderer<Gorgon, GorgonRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("gorgon"), "main");
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/entity/gorgon.png");
    static final RenderType GLOW = RenderType.eyes(ExileWilderness.id("textures/entity/gorgon_eyes.png"));

    public GorgonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.55F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(Gorgon entity) {
        return TEXTURE;
    }

    public static final class Model extends HierarchicalModel<Gorgon> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart[] serpents = new ModelPart[6];
        private final ModelPart leftArm;
        private final ModelPart rightArm;
        private final ModelPart tailUpper;
        private final ModelPart tailLower;

        Model(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            for (int i = 0; i < 6; i++) {
                this.serpents[i] = this.head.getChild("serpent_" + i);
            }
            this.leftArm = root.getChild("left_arm");
            this.rightArm = root.getChild("right_arm");
            this.tailUpper = root.getChild("tail_upper");
            this.tailLower = this.tailUpper.getChild("tail_lower");
        }

        public static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8),
                    PartPose.ZERO);
            float[][] crown = {{-3.2F, -7.5F, -2.5F}, {3.2F, -7.5F, -2.5F},
                    {-3.6F, -7.5F, 0.5F}, {3.6F, -7.5F, 0.5F},
                    {-2.2F, -8.0F, 2.8F}, {2.2F, -8.0F, 2.8F}};
            for (int i = 0; i < 6; i++) {
                head.addOrReplaceChild("serpent_" + i, CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-1.0F, -6.0F, -1.0F, 2, 6, 2),
                        PartPose.offset(crown[i][0], crown[i][1], crown[i][2]));
            }
            root.addOrReplaceChild("torso", CubeListBuilder.create()
                    .texOffs(0, 16).addBox(-4.0F, 0.0F, -2.0F, 8, 11, 4),
                    PartPose.ZERO);
            root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(24, 16).addBox(0.0F, -1.5F, -1.5F, 3, 11, 3),
                    PartPose.offset(4.0F, 1.5F, 0.0F));
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(36, 16).addBox(-3.0F, -1.5F, -1.5F, 3, 11, 3),
                    PartPose.offset(-4.0F, 1.5F, 0.0F));
            PartDefinition tailUpper = root.addOrReplaceChild("tail_upper", CubeListBuilder.create()
                    .texOffs(0, 31).addBox(-3.5F, 0.0F, -3.0F, 7, 10, 6),
                    PartPose.offset(0.0F, 11.0F, 0.0F));
            tailUpper.addOrReplaceChild("tail_lower", CubeListBuilder.create()
                    .texOffs(0, 47).addBox(-2.5F, 9.0F, -1.0F, 5, 4, 11),
                    PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Gorgon entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            head.yRot = netHeadYaw * ((float) Math.PI / 180F);
            head.xRot = headPitch * ((float) Math.PI / 180F);
            boolean gazing = entity.gazing();
            float speed = gazing ? 0.35F : 0.12F;
            float flare = gazing ? 0.52F : 0.18F;
            for (int i = 0; i < 6; i++) {
                float side = (i % 2 == 0) ? -1.0F : 1.0F;
                serpents[i].zRot = side * (flare + Mth.sin(ageInTicks * speed + i * 1.1F) * 0.14F);
                serpents[i].xRot = -0.2F + Mth.cos(ageInTicks * speed + i * 0.9F) * 0.16F;
            }
            if (gazing) {
                leftArm.xRot = -1.65F;
                leftArm.zRot = 0.45F;
                rightArm.xRot = -1.65F;
                rightArm.zRot = -0.45F;
            } else {
                leftArm.zRot = 0.08F;
                rightArm.zRot = -0.08F;
                leftArm.xRot = Mth.cos(limbSwing * 0.66F + (float) Math.PI) * 0.7F * limbSwingAmount;
                rightArm.xRot = Mth.cos(limbSwing * 0.66F) * 0.7F * limbSwingAmount;
            }
            float slither = Mth.sin(limbSwing * 0.75F + ageInTicks * 0.06F) * (0.14F + 0.45F * limbSwingAmount);
            tailUpper.yRot = slither;
            tailLower.yRot = -slither * 1.35F;
        }
    }
}
