package com.cybersicilian.exile_core.automata.client;

import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_core.automata.client.CellOnBackLayer.Placement;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * {@link CellOnBackLayer} for GeckoLib golems (#676): the cell rides the bone named last in the {@link Placement}'s
 * part path, so it follows that bone's animation. GeckoLib hands the layer the pose in model space with the bone's
 * transform applied, y up and +z the back, so the offset is in the model's own pixels. Lit as {@link CellOnBackLayer}:
 * full-bright while charged. Loaded only with GeckoLib ({@link AutomataClient}).
 */
final class GeoCellOnBackLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    private final Placement at;
    private final String bone;

    private GeoCellOnBackLayer(GeoRenderer<T> renderer, Placement at) {
        super(renderer);
        this.at = at;
        this.bone = at.part().getLast();
    }

    /** Hangs the cell on {@code renderer} when it is a GeckoLib entity renderer; false when it isn't. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean addTo(EntityRenderer<?> renderer, Placement at) {
        if (!(renderer instanceof GeoEntityRenderer geo)) return false;
        geo.addRenderLayer(new GeoCellOnBackLayer<>(geo, at));
        return true;
    }

    @Override
    public void renderForBone(PoseStack pose, T animatable, GeoBone geoBone, RenderType renderType, MultiBufferSource buffers,
                              VertexConsumer buffer, float partialTick, int light, int overlay) {
        if (!bone.equals(geoBone.getName()) || !(animatable instanceof LivingEntity golem) || golem.isInvisible()) return;
        ItemStack cell = Automata.cell(golem);
        if (cell.isEmpty()) return;
        pose.pushPose();
        pose.translate(at.x() / 16f, at.y() / 16f, at.z() / 16f);
        pose.scale(at.scale(), at.scale(), at.scale());
        int lit = Automata.charge(cell) > 0 ? LightTexture.FULL_BRIGHT : light;
        Minecraft.getInstance().getItemRenderer().renderStatic(cell, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY,
                pose, buffers, golem.level(), golem.getId());
        pose.popPose();
    }
}
