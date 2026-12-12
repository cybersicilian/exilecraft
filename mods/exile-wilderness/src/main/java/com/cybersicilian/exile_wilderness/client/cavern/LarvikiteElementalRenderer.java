package com.cybersicilian.exile_wilderness.client.cavern;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteElemental;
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

/** Renders the Larvikite Elemental: a glowing schiller core ringed by four orbiting plates that clamp shut when shelled. */
public final class LarvikiteElementalRenderer extends MobRenderer<LarvikiteElemental, LarvikiteElementalRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("larvikite_elemental"), "main");
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/entity/larvikite_elemental.png");
    static final RenderType GLOW = RenderType.eyes(ExileWilderness.id("textures/entity/larvikite_elemental_eyes.png"));

    public LarvikiteElementalRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.45F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(LarvikiteElemental entity) {
        return TEXTURE;
    }

    public static final class Model extends HierarchicalModel<LarvikiteElemental> {
        private final ModelPart root;
        private final ModelPart core;
        private final ModelPart orbit;
        private final ModelPart[] plates = new ModelPart[4];

        Model(ModelPart root) {
            this.root = root;
            this.core = root.getChild("core");
            this.orbit = root.getChild("orbit");
            for (int i = 0; i < 4; i++) {
                this.plates[i] = this.orbit.getChild("plate_" + i);
            }
        }

        public static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("core", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.0F, -4.0F, -4.0F, 8, 8, 8),
                    PartPose.offset(0.0F, 13.0F, 0.0F));
            PartDefinition orbit = root.addOrReplaceChild("orbit", CubeListBuilder.create(),
                    PartPose.offset(0.0F, 13.0F, 0.0F));
            float[][] dirs = {{7.0F, 0.0F, 0.0F}, {-7.0F, 0.0F, (float) Math.PI},
                    {0.0F, 7.0F, (float) (-Math.PI / 2)}, {0.0F, -7.0F, (float) (Math.PI / 2)}};
            for (int i = 0; i < 4; i++) {
                orbit.addOrReplaceChild("plate_" + i, CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-1.5F, -6.0F, -4.0F, 3, 12, 8),
                        PartPose.offsetAndRotation(dirs[i][0], 0.0F, dirs[i][1], 0.0F, dirs[i][2], 0.0F));
            }
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(LarvikiteElemental entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            boolean shelled = entity.shelled();
            float bob = shelled ? 0.0F : Mth.sin(ageInTicks * 0.1F) * 1.4F;
            core.y = 13.0F + bob;
            core.yRot = ageInTicks * (shelled ? 0.01F : 0.06F);
            core.xRot = shelled ? 0.0F : Mth.sin(ageInTicks * 0.07F) * 0.18F;
            orbit.y = 13.0F + bob;
            orbit.yRot = shelled ? 0.0F : -ageInTicks * 0.09F;
            float r = shelled ? 4.4F : 7.6F;
            float[][] axes = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int i = 0; i < 4; i++) {
                plates[i].x = axes[i][0] * r;
                plates[i].z = axes[i][1] * r;
                plates[i].zRot = shelled ? 0.0F : Mth.sin(ageInTicks * 0.08F + i * 1.57F) * 0.14F;
            }
        }
    }
}
