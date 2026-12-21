package com.cybersicilian.exile_wilderness.client.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.sea.SeaCreature;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Draws every sea creature of our own (#3624) with one model class: the boxes and how each part moves come from
 * {@link SeaShapes} (written by tools/textures/sea_creatures.py), the skin from
 * {@code textures/entity/sea/<kind>.png}. First drafts; the creature remodel pipeline can draw over any of them
 * (docs/creatures.md).
 */
public final class SeaCreatureRenderer extends MobRenderer<SeaCreature, SeaCreatureRenderer.Model> {
    public static final Map<SeaCreature.Kind, ModelLayerLocation> LAYERS = new EnumMap<>(SeaCreature.Kind.class);

    static {
        for (SeaCreature.Kind k : SeaCreature.Kind.values()) LAYERS.put(k, new ModelLayerLocation(ExileWilderness.id("sea/" + k.id()), "main"));
    }

    private final SeaCreature.Kind kind;
    private final ResourceLocation texture;
    private final float scale;

    public SeaCreatureRenderer(EntityRendererProvider.Context ctx, SeaCreature.Kind kind) {
        super(ctx, new Model(kind, ctx.bakeLayer(LAYERS.get(kind))), 0.0F);
        this.kind = kind;
        texture = ExileWilderness.id("textures/entity/sea/" + kind.id() + ".png");
        scale = SeaShapes.scale(kind.id());
    }

    @Override
    public ResourceLocation getTextureLocation(SeaCreature creature) {
        return texture;
    }

    @Override
    protected void scale(SeaCreature creature, PoseStack pose, float partialTick) {
        pose.scale(scale, scale, scale);
    }

    @Override
    protected int getBlockLightLevel(SeaCreature creature, BlockPos pos) {
        return kind.glows() ? 15 : super.getBlockLightLevel(creature, pos);
    }

    @Override
    protected RenderType getRenderType(SeaCreature creature, boolean bodyVisible, boolean translucent, boolean glowing) {
        return kind.translucent() && bodyVisible ? RenderType.entityTranslucent(texture) : super.getRenderType(creature, bodyVisible, translucent, glowing);
    }

    public static final class Model extends HierarchicalModel<SeaCreature> {
        private final ModelPart root;
        private final List<SeaShapes.Moving> moving;
        private int tint = 0xFFFFFF;

        Model(SeaCreature.Kind kind, ModelPart root) {
            this.root = root;
            moving = SeaShapes.moving(kind.id(), root);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(SeaCreature c, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            tint = c.tint();
            if (c.kind == SeaCreature.Kind.HERMIT_CRAB) {
                ModelPart shell = root.getChild("body").getChild("shell");
                shell.xScale = shell.yScale = shell.zScale = c.flag(SeaCreature.LOADED) ? 1.2F : 1.0F;
            }
            if (c.kind == SeaCreature.Kind.VAMPIRE_SQUID && c.flag(SeaCreature.HIDDEN)) {
                ModelPart body = root.getChild("body");
                body.getChild("web_top").xRot += 2.2F;
                body.getChild("web_bottom").xRot -= 2.2F;
                body.getChild("web_l").yRot -= 2.2F;
                body.getChild("web_r").yRot += 2.2F;
            }
            float walk = Math.min(1, limbSwingAmount * 3);
            float open = c.flag(SeaCreature.OPEN) ? 1 : 0.1F;
            for (SeaShapes.Moving m : moving) {
                ModelPart p = m.part();
                float ph = m.anim().phase(), amp = m.anim().amp();
                switch (m.anim().role()) {
                    case TAIL -> p.yRot += Mth.sin(age * 0.3F - ph) * amp;
                    case FLUKE -> p.xRot += Mth.sin(age * 0.15F - ph) * amp;
                    case FIN -> p.zRot += Mth.sin(age * 0.2F + ph) * amp;
                    case LEG -> p.zRot += Mth.sin(limbSwing * 1.4F + ph) * amp * walk;
                    case SWAY -> {
                        p.xRot += Mth.sin(age * 0.07F + ph) * amp;
                        p.zRot += Mth.cos(age * 0.05F + ph * 1.3F) * amp;
                    }
                    case WAVE -> p.xRot += Mth.sin(age * 0.1F + ph) * amp;
                    case JAW -> p.xRot += open * amp;
                    case BELL -> {
                        float pulse = Mth.sin(age * 0.12F);
                        p.xScale = p.zScale = 1 + pulse * amp;
                    }
                    case ROPE -> {
                        p.xRot += Mth.sin(age * 0.04F - ph) * amp;
                        p.zRot += Mth.cos(age * 0.03F - ph) * amp;
                    }
                    case PACK -> p.visible = c.flag(SeaCreature.LOADED);
                }
            }
        }

        /** The cuttlefish's colour over its pale skin. */
        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            super.renderToBuffer(pose, buffer, light, overlay, tint == 0xFFFFFF ? color : FastColor.ARGB32.multiply(color, 0xFF000000 | tint));
        }
    }
}
