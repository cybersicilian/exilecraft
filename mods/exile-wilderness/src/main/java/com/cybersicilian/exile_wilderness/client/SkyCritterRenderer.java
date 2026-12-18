package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.SkyCritter;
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
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * PLACEHOLDER look for the sky critters (#2703): a few boxes and flat-colour skins
 * ({@code textures/entity/sky/<kind>.png}) so they can be seen and caught before their art. The real models come
 * through the creature remodel pipeline (docs/creatures.md; briefs in tools/textures/creature_drafts/briefs.py):
 * once drafted, a row in Exile Core's {@code remodel/Remodel.ALL} draws them over this renderer.
 * The skyjelly is a pulsing bell with four trailing threads, drawn translucent and a little lit from within; the sky
 * moth a body and two broad wings that beat. The petal skimmer and the mere skater wear the moth's boxes with their own
 * skins: the skimmer's wings are two petals, the skater's are its legs, held flat.
 */
public final class SkyCritterRenderer extends MobRenderer<SkyCritter, SkyCritterRenderer.Model> {
    static final Map<SkyCritter.Kind, ModelLayerLocation> LAYERS = new EnumMap<>(SkyCritter.Kind.class);

    static {
        for (SkyCritter.Kind k : SkyCritter.Kind.values()) LAYERS.put(k, new ModelLayerLocation(ExileWilderness.id("sky/" + k.id()), "main"));
    }

    /** Block light a skyjelly is drawn at, at least: its bell glows faintly in the dark. */
    private static final int JELLY_GLOW = 9;

    private final SkyCritter.Kind kind;
    private final ResourceLocation texture;

    public SkyCritterRenderer(EntityRendererProvider.Context ctx, SkyCritter.Kind kind) {
        super(ctx, new Model(ctx.bakeLayer(LAYERS.get(kind))), 0.0F);
        this.kind = kind;
        texture = ExileWilderness.id("textures/entity/sky/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(SkyCritter critter) {
        return texture;
    }

    @Override
    protected int getBlockLightLevel(SkyCritter critter, BlockPos pos) {
        int light = super.getBlockLightLevel(critter, pos);
        return kind == SkyCritter.Kind.SKYJELLY ? Math.max(light, JELLY_GLOW) : light;
    }

    @Override
    protected RenderType getRenderType(SkyCritter critter, boolean bodyVisible, boolean translucent, boolean glowing) {
        return kind == SkyCritter.Kind.SKYJELLY ? RenderType.entityTranslucent(texture) : super.getRenderType(critter, bodyVisible, translucent, glowing);
    }

    /** One skeleton for both: a body, two wings (the moth's) and four threads (the jelly's); the other kind's are empty. */
    public static final class Model extends HierarchicalModel<SkyCritter> {
        private static final int THREADS = 4;
        private final ModelPart root, body, leftWing, rightWing;
        private final ModelPart[] threads = new ModelPart[THREADS];

        Model(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            leftWing = root.getChild("left_wing");
            rightWing = root.getChild("right_wing");
            for (int i = 0; i < THREADS; i++) threads[i] = root.getChild("thread_" + i);
        }

        public static LayerDefinition layer(SkyCritter.Kind kind) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            CubeListBuilder none = CubeListBuilder.create();
            boolean jelly = kind == SkyCritter.Kind.SKYJELLY;
            if (jelly) {
                // The bell, 6 wide and 4 tall, its pale heart inside; y 24 is the feet, so it floats over its threads.
                root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -4, -3, 6, 4, 6)
                        .texOffs(0, 10).addBox(-2, 0, -2, 4, 1, 4), PartPose.offset(0, 18, 0));
                float[][] at = {{-1.5F, -1.5F}, {1.5F, -1.5F}, {-1.5F, 1.5F}, {1.5F, 1.5F}};
                for (int i = 0; i < THREADS; i++) {
                    root.addOrReplaceChild("thread_" + i, CubeListBuilder.create().texOffs(i * 2, 16).addBox(-0.5F, 0, 0, 1, 5, 0),
                            PartPose.offset(at[i][0], 19, at[i][1]));
                }
                root.addOrReplaceChild("left_wing", none, PartPose.ZERO);
                root.addOrReplaceChild("right_wing", none, PartPose.ZERO);
            } else {
                root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -1, -2, 2, 2, 4)
                        .texOffs(14, 0).addBox(-1.5F, -1, -4, 1, 0, 2).texOffs(14, 0).addBox(0.5F, -1, -4, 1, 0, 2), PartPose.offset(0, 21, 0));
                root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 8).addBox(0, 0, -2, 5, 0, 4),
                        PartPose.offset(1, 20, 0));
                root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 12).addBox(-5, 0, -2, 5, 0, 4),
                        PartPose.offset(-1, 20, 0));
                for (int i = 0; i < THREADS; i++) root.addOrReplaceChild("thread_" + i, none, PartPose.ZERO);
            }
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(SkyCritter critter, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            if (critter.kind == SkyCritter.Kind.SKYJELLY) {
                float pulse = Mth.sin(age * 0.15F);
                body.xScale = body.zScale = 1 + pulse * 0.08F;
                body.yScale = 1 - pulse * 0.06F;
                for (int i = 0; i < THREADS; i++) {
                    threads[i].xRot = Mth.sin(age * 0.07F + i * 1.7F) * 0.15F;
                    threads[i].zRot = Mth.cos(age * 0.05F + i * 1.1F) * 0.12F;
                }
            } else if (critter.kind == SkyCritter.Kind.MERE_SKATER) {
                // Its "wings" are its legs, held out flat on the water; they twitch as it rows.
                float row = Mth.sin(age * 0.6F) * 0.08F;
                leftWing.zRot = 0.12F + row;
                rightWing.zRot = -0.12F - row;
                leftWing.yRot = row * 2;
                rightWing.yRot = row * 2;
            } else {
                boolean petal = critter.kind == SkyCritter.Kind.PETAL_SKIMMER;
                float beat = Mth.sin(age * (petal ? 0.9F : 1.7F)) * (petal ? 0.7F : 0.9F);
                leftWing.zRot = beat;
                rightWing.zRot = -beat;
            }
        }
    }
}
