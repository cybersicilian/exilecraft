package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildInsect;
import java.util.EnumMap;
import java.util.Map;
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

/** The cricket and grasshopper (one model, long hind legs), the cicada and the mantis (#1778). */
public final class WildInsectRenderer extends MobRenderer<WildInsect, WildInsectRenderer.Model> {
    static final Map<WildInsect.Kind, ModelLayerLocation> LAYERS = new EnumMap<>(WildInsect.Kind.class);

    static {
        for (WildInsect.Kind k : WildInsect.Kind.values()) LAYERS.put(k, new ModelLayerLocation(ExileWilderness.id("insect/" + k.id()), "main"));
    }

    private final ResourceLocation texture;

    public WildInsectRenderer(EntityRendererProvider.Context ctx, WildInsect.Kind kind) {
        super(ctx, new Model(ctx.bakeLayer(LAYERS.get(kind))), 0.1F);
        texture = ExileWilderness.id("textures/entity/insect/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(WildInsect insect) {
        return texture;
    }

    /** One skeleton: a body with fixed legs and feelers, two hind legs that kick, two arms that (a mantis's) sway. */
    public static final class Model extends HierarchicalModel<WildInsect> {
        private final ModelPart root, leftHind, rightHind, leftArm, rightArm;

        Model(ModelPart root) {
            this.root = root;
            leftHind = root.getChild("left_hind");
            rightHind = root.getChild("right_hind");
            leftArm = root.getChild("left_arm");
            rightArm = root.getChild("right_arm");
        }

        public static LayerDefinition layer(WildInsect.Kind kind) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            CubeListBuilder none = CubeListBuilder.create();
            CubeListBuilder hind = none, arm = none;
            switch (kind) {
                case CRICKET, GRASSHOPPER -> {
                    root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, 21, -2, 2, 2, 5)
                            .texOffs(0, 7).addBox(-1, 21, -4, 2, 2, 2).texOffs(8, 7).addBox(-1, 23, -1, 2, 1, 2)
                            .texOffs(16, 7).addBox(-1, 19, -6, 2, 2, 2), PartPose.ZERO);
                    hind = CubeListBuilder.create().texOffs(14, 0).addBox(-0.5F, -2, -0.5F, 1, 4, 1).texOffs(18, 0).addBox(-0.5F, -2, 0.5F, 1, 1, 3);
                }
                case CICADA -> root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, 21, -3, 3, 2, 4)
                        .texOffs(0, 6).addBox(-2, 20.5F, -2, 4, 1, 6).texOffs(14, 0).addBox(-2, 21, -4, 4, 2, 1)
                        .texOffs(20, 6).addBox(-1.5F, 23, -2, 3, 1, 3), PartPose.ZERO);
                case MANTIS -> {
                    root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, 21, 0, 2, 2, 6)
                            .texOffs(10, 0).addBox(-1.5F, 15, -3, 3, 2, 2).texOffs(0, 8).addBox(-1, 23, 0, 2, 1, 4), PartPose.ZERO);
                    root.addOrReplaceChild("thorax", CubeListBuilder.create().texOffs(12, 8).addBox(-0.5F, -6, -0.5F, 1, 6, 1),
                            PartPose.offsetAndRotation(0, 22, 0.5F, 0.35F, 0, 0));
                    arm = CubeListBuilder.create().texOffs(16, 8).addBox(-0.5F, 0, -2.5F, 1, 1, 3).texOffs(16, 12).addBox(-0.5F, 1, -2.5F, 1, 3, 1);
                }
            }
            root.addOrReplaceChild("left_hind", hind, PartPose.offset(1.5F, 22, 1));
            root.addOrReplaceChild("right_hind", hind, PartPose.offset(-1.5F, 22, 1));
            root.addOrReplaceChild("left_arm", arm, PartPose.offset(1, 18, -1.5F));
            root.addOrReplaceChild("right_arm", arm, PartPose.offset(-1, 18, -1.5F));
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(WildInsect insect, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            leftHind.xRot = rightHind.xRot = 0.4F + insect.leap() * 1.3F;
            leftArm.xRot = Mth.sin(age * 0.08F) * 0.12F - limbSwingAmount * 0.5F;
            rightArm.xRot = Mth.sin(age * 0.08F + 1) * 0.12F - limbSwingAmount * 0.5F;
        }
    }
}
