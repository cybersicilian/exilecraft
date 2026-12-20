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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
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

    /** Resolved once per dressed look; weak keys follow the renderer's per-entity cache. */
    private static final Map<Mob, DrawList> DRAW_LISTS = new WeakHashMap<>();
    private static int drawGeneration = -1;

    private static final class Piece {
        final Layers layers;
        final String shape;
        final WornMesh.Fit fit;
        final List<String> around;
        final boolean hair;
        WornMesh mesh;

        Piece(Layers layers, String shape, WornMesh.Fit fit, List<String> around, boolean hair, WornMesh mesh) {
            this.layers = layers;
            this.shape = shape;
            this.fit = fit;
            this.around = around;
            this.hair = hair;
            this.mesh = mesh;
        }
    }

    private record DrawList(FolkRenderer.Dressed look, boolean slim, List<Piece> pieces) {}

    private static DrawList drawList(Mob wearer, FolkRenderer.Dressed key, boolean slim) {
        int generation = LookBaker.generation();
        if (drawGeneration != generation) {
            DRAW_LISTS.clear();
            OVERLAYS.clear();
            drawGeneration = generation;
        }
        DrawList prior = DRAW_LISTS.get(wearer);
        if (prior != null && prior.look() == key && prior.slim() == slim) return prior;
        DrawList next = resolve(key, slim);
        DRAW_LISTS.put(wearer, next);
        return next;
    }

    private static DrawList resolve(FolkRenderer.Dressed key, boolean slim) {
        List<Piece> pieces = new ArrayList<>();
        for (LookKit.Worn w : key.shapes()) {
            List<String> around = LookKit.around(w, key.worn());
            WornMesh mesh = Shapes.mesh(w.shape(), slim, around).orElse(null);
            if (mesh != null) pieces.add(new Piece(w.layers(), w.shape(), null, around, w.slot().equals(HAIR), mesh));
        }
        boolean legless = Legless.of(key.shapes());
        for (Looks.Garb g : key.look().wears()) {
            WornMesh.Fit fit = FITS.computeIfAbsent(g.place(), place -> WornMesh.Fit.valueOf(place.toUpperCase(Locale.ROOT)));
            if (legless && Legless.bare(fit)) continue;
            pieces.add(new Piece(g.layers(slim), g.shape(), fit,
                    LookKit.around(LookKit.garment(g.shape()), key.shapes()), false, null));
        }
        return new DrawList(key, slim, List.copyOf(pieces));
    }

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
        DrawList list = drawList(e, d, slim);
        for (Piece piece : list.pieces()) {
            // Touch the baked look every draw so its five-minute eviction cannot reclaim an active texture.
            VertexConsumer out = out(buffers, e, piece.layers);
            if (out == null) continue;
            if (piece.mesh == null && piece.fit != null) {
                piece.mesh = Shapes.garment(piece.shape, piece.fit, piece.layers, list.slim(), piece.around).orElse(null);
            }
            if (piece.mesh != null) piece.mesh.draw(pose, out, model, age, walk,
                    hatted && piece.hair, light, overlay, near);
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
        DRAW_LISTS.clear();
    }
}
