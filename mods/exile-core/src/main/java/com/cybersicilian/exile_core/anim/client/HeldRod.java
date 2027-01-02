package com.cybersicilian.exile_core.anim.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Hand-only Tinkers rod. The resolved tool model owns the palette, including material variants. */
public final class HeldRod {
    private static final ResourceLocation ROD = ResourceLocation.parse("tconstruct:fishing_rod");
    private static final WeakHashMap<Player, Stroke> STROKES = new WeakHashMap<>();
    private static final Direction[] FACES = Direction.values();

    private static final class Stroke {
        boolean out, first;
        int changed = -100, sampled = -100;
        float previousLoad, load;
        Vec3 tip;
    }

    public static void tension(Player player, float previous, float load) {
        Stroke stroke = STROKES.get(player);
        if (stroke != null) {
            stroke.previousLoad = previous;
            stroke.load = load;
        }
    }

    public static Vec3 tip(Player player) {
        Stroke stroke = STROKES.get(player);
        if (stroke == null || !stroke.out || player.tickCount - stroke.sampled > 1) return null;
        Minecraft mc = Minecraft.getInstance();
        boolean first = player == mc.player && mc.options.getCameraType().isFirstPerson();
        if (first != stroke.first) return null;
        var camera = mc.gameRenderer.getMainCamera();
        if (!first) return stroke.tip;
        // The hand uses its own projection, rendered after the world. Reproject its last
        // screen point onto this frame's world near plane as the camera turns.
        return camera.getPosition().add(camera.getNearPlane()
                .getPointOnPlane((float) stroke.tip.x, (float) stroke.tip.y).scale(20));
    }

    private record Paint(float u, float v) {}

    private static Paint sample(TextureAtlasSprite sprite, int skip) {
        var image = sprite.contents();
        Paint first = null;
        for (int y = 0; y < image.height(); y++) for (int x = 0; x < image.width(); x++) {
            if (image.isTransparent(0, x, y)) continue;
            Paint color = new Paint(sprite.getU((x + .5f) / image.width()), sprite.getV((y + .5f) / image.height()));
            if (first == null) first = color;
            if (skip-- == 0) return color;
        }
        return first;
    }

    public static boolean draw(LivingEntity owner, ItemStack stack, ItemDisplayContext view, boolean left,
                               PoseStack pose, MultiBufferSource buffers, int light, int overlay, BakedModel model) {
        if (!(owner instanceof Player player) || !ROD.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
        if (!view.firstPerson() && view != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && view != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return false;
        List<Paint> bindings = new ArrayList<>();
        Paint wood = null, trim = null, line = null, hook = null;
        for (var pass : model.getRenderPasses(stack, true)) {
            for (var face : pass.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
                if (face.getDirection() != Direction.SOUTH) continue;
                var sprite = face.getSprite();
                String path = sprite.contents().name().getPath();
                if (path.contains("broken") || path.contains("blocking")) return false;
                if (path.contains("/fishing_rod/modifiers/")) {
                    Paint accent = sample(sprite, 0);
                    if (accent != null && !bindings.contains(accent)) bindings.add(accent);
                } else if (path.contains("/fishing_rod/rod")) {
                    wood = sample(sprite, 3);
                    trim = sample(sprite, 2);
                } else if (path.contains("/fishing_rod/string")) line = sample(sprite, 1);
                else if (path.contains("/fishing_rod/hook")) hook = sample(sprite, 1);
            }
        }
        if (wood == null || player.isBlocking()) return false;
        var mc = Minecraft.getInstance();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        Stroke stroke = STROKES.computeIfAbsent(player, p -> new Stroke());
        boolean out = player.fishing != null;
        if (stroke.out != out) {
            stroke.changed = player.tickCount;
            stroke.out = out;
            stroke.previousLoad = stroke.load = 0;
        }
        float t = Math.min(1, (player.tickCount - stroke.changed + partial) / 10);
        float pulse = (float) Math.sin(Math.PI * t);
        float bend = 25 * net.minecraft.util.Mth.lerp(partial, stroke.previousLoad, stroke.load) + (out ? 12 : 5) * pulse;
        float spin = (out ? -360 : 720) * (t * t * (3 - 2 * t));
        pose.pushPose();
        try {
            if (view.firstPerson()) {
                // Vanilla swings the entire hand past the near plane. Keep the butt in a
                // stable grip and cast around it, retaining the camera's world transform.
                pose.setIdentity();
                pose.mulPose(mc.gameRenderer.getMainCamera().rotation());
                float side = left ? -1 : 1;
                float swing = player.getAttackAnim(partial);
                float flick = (float) Math.sin(Math.PI * swing);
                pose.translate(side * (.43f - .07f * flick), -.21f + .06f * flick, -.91f);
                pose.mulPose(Axis.YP.rotationDegrees(side * (11 + 6 * flick)));
                pose.mulPose(Axis.XP.rotationDegrees(-62 + pulse * 6 - flick * 16));
                pose.mulPose(Axis.YP.rotationDegrees(side * 42));
            } else {
                pose.mulPose(Axis.XP.rotationDegrees(24 + pulse * 6));
                pose.mulPose(Axis.ZP.rotationDegrees(left ? 10 : -10));
            }
            pose.scale(.0625f, .0625f, .0625f);
            var vertices = ItemRenderer.getFoilBufferDirect(buffers, RenderType.cutout(), true, stack.hasFoil());
            var mesh = new HeldRod(pose, vertices, light, overlay);
            mesh.build(wood, trim, line == null ? trim : line, hook == null ? trim : hook,
                    left ? 1 : -1, bend, spin, out, bindings);
            if (out) {
                Vector3f end = pose.last().pose().transformPosition(new Vector3f(0, 0, -.8f));
                stroke.first = view.firstPerson();
                stroke.sampled = player.tickCount;
                stroke.tip = stroke.first ? new Vec3(RenderSystem.getProjectionMatrix().transformProject(
                        RenderSystem.getModelViewMatrix().transformPosition(end)))
                        : mc.gameRenderer.getMainCamera().getPosition().add(new Vec3(end));
            }
        } finally {
            pose.popPose();
        }
        return true;
    }

    private final PoseStack pose;
    private final VertexConsumer vertices;
    private final int light, overlay;

    private HeldRod(PoseStack pose, VertexConsumer vertices, int light, int overlay) {
        this.pose = pose;
        this.vertices = vertices;
        this.light = light;
        this.overlay = overlay;
    }

    // Local Y follows the blank. Each section starts at the previous section's endpoint.
    private void build(Paint shaft, Paint trim, Paint thread, Paint metal, int side, float bend, float spin, boolean out, List<Paint> bindings) {
        box(shaft, 0, 0, 0, 1.55f, 8, 1.55f);
        for (int y = -4; y <= 4; y += 2) box(trim, 0, y, 0, 1.8f, .32f, 1.8f);
        // Wrap resolved modifier layers around the handle as separate coloured bindings.
        for (int i = 0; i < bindings.size(); i++) {
            float step = 7.5f / bindings.size();
            box(bindings.get(i), 0, (i + .5f) * step - 3.75f, 0, 1.86f, Math.min(.6f, step * .75f), 1.86f);
        }
        box(metal, 0, 3, -1.5f, .6f, .8f, 2);
        pose.pushPose();
        pose.translate(0, 3, -2.5f);
        pose.mulPose(Axis.XP.rotationDegrees(spin));
        box(thread, 0, 0, 0, 1.6f, 1.6f, 1.6f);
        for (int s : new int[]{-1, 1}) {
            box(trim, s, 0, 0, .45f, 2.6f, 2);
            box(trim, s, 0, 0, .45f, 2, 2.6f);
        }
        box(metal, side * 1.4f, .75f, 0, .5f, 2, .45f);
        box(shaft, side * 2, 1.5f, 0, 1, .55f, .55f);
        pose.popPose();
        box(thread, 0, 4, -1.4f, .1f, .1f, 1.3f);
        pose.translate(0, 4, 0);
        for (int i = 0; i < 6; i++) {
            float width = 1.15f - .15f * i;
            pose.mulPose(Axis.XP.rotationDegrees(-bend * (i + 1) / 21));
            box(shaft, 0, 2, 0, width, 4.12f, width);
            box(thread, 0, 2, -.8f, .09f, 4.15f, .09f);
            pose.translate(0, 4, 0);
            if ((i & 1) != 0) {
                box(trim, 0, 0, 0, width + .2f, .45f, width + .2f);
                for (int s : new int[]{-1, 1}) box(metal, s * .26f, 0, -.6f, .16f, .2f, 1);
                box(metal, 0, 0, -1.1f, .7f, .2f, .16f);
            }
        }
        if (!out) {
            pose.translate(0, 0, -.8f);
            pose.mulPose(Axis.XP.rotationDegrees(bend + 58));
            pose.translate(0, 0, .8f);
            box(thread, 0, -2, -.8f, .1f, 4, .1f);
            box(metal, 0, -4.7f, -.8f, .24f, 1.5f, .24f);
            box(metal, .4f, -5.45f, -.8f, 1, .25f, .24f);
            box(metal, .8f, -5.1f, -.8f, .24f, .8f, .24f);
        }
    }

    private void box(Paint color, float x, float y, float z, float w, float h, float d) {
        var transform = pose.last();
        for (Direction face : FACES) for (int i = 0; i < 4; i++) {
            var corner = FaceInfo.fromFacing(face).getVertexInfo(i);
            float vx = x + (corner.xFace == FaceInfo.Constants.MAX_X ? w : -w) * .5f;
            float vy = y + (corner.yFace == FaceInfo.Constants.MAX_Y ? h : -h) * .5f;
            float vz = z + (corner.zFace == FaceInfo.Constants.MAX_Z ? d : -d) * .5f;
            vertices.addVertex(transform, vx, vy, vz).setColor(-1).setUv(color.u, color.v)
                    .setOverlay(overlay).setLight(light).setNormal(transform, face.getStepX(), face.getStepY(), face.getStepZ());
        }
    }
}
