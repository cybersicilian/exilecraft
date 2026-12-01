package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.Glowworm;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The glowworm: a larva's silk hammock against the ceiling and three beaded threads hanging from it, swaying a little.
 * Drawn full bright and translucent, so the threads glow in a dark cave whatever the light around them.
 */
public final class GlowwormRenderer extends MobRenderer<Glowworm, GlowwormRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileWilderness.id("glowworm"), "main");
    static final ResourceLocation TEXTURE = ExileWilderness.id("textures/entity/glowworm.png");

    public GlowwormRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(Glowworm entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Glowworm entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected RenderType getRenderType(Glowworm entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucentEmissive(TEXTURE);
    }

    /** Model space: y 24 is the entity's feet, y 12 the top of its 12-pixel box, where the ceiling is. */
    public static final class Model extends HierarchicalModel<Glowworm> {
        private static final String[] THREADS = {"thread_a", "thread_b", "thread_c"};
        private final ModelPart root;
        private final ModelPart[] threads = new ModelPart[THREADS.length];

        Model(ModelPart root) {
            this.root = root;
            for (int i = 0; i < THREADS.length; i++) {
                threads[i] = root.getChild(THREADS[i]);
            }
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, 12.0F, -2.0F, 1, 1, 4), PartPose.ZERO);
            float[][] at = {{0.0F, -1.5F}, {0.0F, 0.0F}, {0.0F, 1.5F}};
            int[] lengths = {9, 7, 8};
            for (int i = 0; i < THREADS.length; i++) {
                root.addOrReplaceChild(THREADS[i], CubeListBuilder.create().texOffs(i * 2, 6)
                        .addBox(-0.5F, 0.0F, 0.0F, 1, lengths[i], 0), PartPose.offset(at[i][0], 13.0F, at[i][1]));
            }
            return LayerDefinition.create(mesh, 16, 16);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Glowworm entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            for (int i = 0; i < threads.length; i++) {
                threads[i].xRot = Mth.sin(ageInTicks * 0.05F + i * 2.1F) * 0.06F;
                threads[i].zRot = Mth.cos(ageInTicks * 0.04F + i * 1.3F) * 0.06F;
            }
        }
    }
}
