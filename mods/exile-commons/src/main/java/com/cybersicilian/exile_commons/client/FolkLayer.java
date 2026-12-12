package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_core.character.client.Legless;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/**
 * What stands off a person's body: the boxes of their look (hair, beards, ears, horns, tails), the clothes they wear
 * over their outfit, and, near by, the overlays their skin paints (an apron, a coat, a fringe) at their thickness.
 */
final class FolkLayer<T extends Mob> extends RenderLayer<T, PlayerModel<T>> {
    private static final String HAIR = "hair";
    private final FolkRenderer<T> renderer;

    private record Overlay(String texture, boolean slim) {}

    /** The overlays each layer's texture paints: shared by everyone who wears it, whatever its colour. */
    private static final Map<Overlay, WornMesh> OVERLAYS = new HashMap<>();
    /** Each garment place's fit, read once rather than upper-cased and looked up per garment per frame (#1880). */
    private static final Map<String, WornMesh.Fit> FITS = new HashMap<>();

    FolkLayer(FolkRenderer<T> renderer) {
        super(renderer);
        this.renderer = renderer;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limbSwing, float limbSwingAmount,
                       float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (e.isInvisible()) return;
        PlayerModel<T> model = getParentModel();
        if (!model.young) {
            draw(pose, buffers, light, e, limbSwingAmount, ageInTicks);
            return;
        }
        // as AgeableListModel draws a child: the head at three quarters, the rest at half
        model.head.visible = false;
        pose.pushPose();
        pose.scale(0.5F, 0.5F, 0.5F);
        pose.translate(0, 1.5F, 0);
        draw(pose, buffers, light, e, limbSwingAmount, ageInTicks);
        pose.popPose();
        model.setAllVisible(false);
        model.head.visible = true;
        pose.pushPose();
        pose.scale(0.75F, 0.75F, 0.75F);
        pose.translate(0, 1, 0);
        draw(pose, buffers, light, e, limbSwingAmount, ageInTicks);
        pose.popPose();
        model.setAllVisible(true);
    }

    private void draw(PoseStack pose, MultiBufferSource buffers, int light, T e, float limbSwingAmount, float age) {
        if (renderer.far(e)) return;
        PlayerModel<T> model = getParentModel();
        FolkRenderer.Dressed d = renderer.dressed(e);
        boolean near = renderer.near(e);
        boolean slim = renderer.wearer(e).slender(), hatted = d.look().crowned();
        float walk = Math.min(limbSwingAmount, 1);
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        if (near) {
            VertexConsumer out = buffers.getBuffer(renderer.wornType(e, renderer.getTextureLocation(e)));
            for (Layers.Layer l : d.layers().over()) overlays(l.texture(), slim).draw(pose, out, model, age, walk, false, light, overlay, true);
        }
        for (LookKit.Worn w : d.shapes()) {
            VertexConsumer out = out(buffers, e, w.layers());
            if (out == null) continue;
            Shapes.mesh(w.shape(), slim, LookKit.around(w, d.worn())).ifPresent(mesh -> mesh.draw(pose, out, model, age, walk,
                    hatted && w.slot().equals(HAIR), light, overlay, near));
        }
        boolean legless = Legless.of(d.shapes());
        for (Looks.Garb g : d.look().wears()) {
            WornMesh.Fit fit = FITS.computeIfAbsent(g.place(), place -> WornMesh.Fit.valueOf(place.toUpperCase(Locale.ROOT)));
            if (legless && Legless.bare(fit)) continue;   // no trousers or shoes on a tail
            Layers look = g.layers(slim);
            VertexConsumer out = out(buffers, e, look);
            if (out == null) continue;
            Shapes.garment(g.shape(), fit, look, slim, LookKit.around(LookKit.garment(g.shape()), d.shapes()))
                    .ifPresent(mesh -> mesh.draw(pose, out, model, age, walk, false, light, overlay, near));
        }
    }

    private VertexConsumer out(MultiBufferSource buffers, T e, Layers look) {
        ResourceLocation texture = LookBaker.textureBudgeted(look, null);
        return texture == null ? null : buffers.getBuffer(renderer.wornType(e, texture));
    }

    private static WornMesh overlays(String texture, boolean slim) {
        return OVERLAYS.computeIfAbsent(new Overlay(texture, slim), k -> LookBaker.image(
                new Layers("", List.of(new Layers.Layer(texture, Layers.NO_TINT))), null)
                .map(image -> WornMesh.overlays(image, slim)).orElseGet(() -> WornMesh.cubes(List.of())));
    }

    /** Drops the meshes; the textures they were cut to may have changed. */
    static void clear() {
        OVERLAYS.clear();
    }
}
