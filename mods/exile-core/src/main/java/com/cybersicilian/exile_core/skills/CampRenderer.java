package com.cybersicilian.exile_core.skills;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import static com.cybersicilian.exile_core.skills.CampWildlife.Kind.*;

/** Small, articulated low-poly models. Bake once per type, then rotate the wing and leg joints. */
final class CampRenderer extends EntityRenderer<CampWildlife> {
    private static final ResourceLocation WHITE =
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private record Piece(ModelPart mesh, int rgb, int wing, int step) {}
    private final List<Piece> parts = new ArrayList<>();
    private final CampWildlife.Kind kind;
    private void box(int rgb, float x, float y, float z, float w, float h, float d) {
        joint(rgb, x, y, z, w, h, d, 0, 0);
    }
    private void joint(int rgb, float x, float y, float z, float w, float h, float d, int wing, int step) {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild(
                "part", CubeListBuilder.create().texOffs(0, 0).addBox(-w / 2, -h / 2, -d / 2, w, h, d), PartPose.ZERO);
        var cube = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        cube.setPos(x, y, z);
        parts.add(new Piece(cube, 0xff000000 | rgb, wing, step));
    }
    static void register(EntityRenderersEvent.RegisterRenderers e) {
        for (var k : CampWildlife.Kind.values())
            e.registerEntityRenderer(k.type.get(), ctx -> new CampRenderer(ctx, k));
    }
    private CampRenderer(EntityRendererProvider.Context ctx, CampWildlife.Kind k) {
        super(ctx);
        kind = k;
        shadowRadius = k == FIREFLY || k == ANT ? 0 : .15f;
        if (k == SPIRIT) {
            shadowRadius = 0;
            box(0x90bad2, 0, 11, 0, 7, 11, 4);
            box(0xcce8ed, 0, 19, 0, 7, 7, 7);
            for (int s : new int[] {-1, 1}) {
                box(0x234859, s * 1.6f, 19, -3.5f, 1.3f, 1.8f, .4f);
                box(0x73abbe, s * 4.5f, 11, 0, 2, 9, 2);
                box(0x74a9b8, s * 1.6f, 4, 0, 2, 5, 2);
            }
        } else if (k == ANT || k == FIREFLY) {
            box(k == ANT ? 0x702718 : 0xcaff58, 0, 1, .9f, 1.3f, 1.2f, 1.8f);
            box(0x42211e, 0, 1, -.7f, 1, 1, 1.5f);
            for (int s : new int[] {-1, 1}) {
                if (k == FIREFLY)
                    joint(0xb2cace, s, 1.5f, .3f, 1.6f, .2f, 2, s, 0);
                else
                    for (int i = -1; i <= 1; i++) joint(0x301513, s, .5f, i, .95f, .45f, .4f, 0, i == 0 ? s : -s);
            }
        } else if (k == RAT || k == TOAD) {
            boolean rat = k == RAT;
            int hide = rat ? 0x796056 : 0x727937;
            box(hide, 0, 2, 0, 5, 3, rat ? 7 : 5);
            box(rat ? 0xa88875 : 0x9c9945, 0, 2, -3, rat ? 3 : 5, 2, 3);
            for (int s : new int[] {-1, 1}) {
                if (rat)
                    box(0xca887e, s * 1.8f, 3.6f, -2, 1.3f, 1.5f, 1);
                box(0x16141c, s * 1.35f, rat ? 2.7f : 3.3f, -4, .9f, 1, 1.3f);
                joint(rat ? 0xbe907c : 0x506136, s * 2, .8f, 1.4f, 1.6f, 1.5f, 3, 0, s);
                joint(hide, s * 1.8f, .6f, -2, 1, 1, 1.6f, 0, -s);
            }
            if (rat)
                box(0xc89286, 0, 1, 6, .6f, .6f, 7);
        } else {
            int coat = k == OWL ? 0x764e35 : k == OMEN ? 0x983f29 : 0x252742;
            box(coat, 0, 3.5f, 0, 6, 5, 7);
            box(k == OWL ? 0xe4cc94 : coat, 0, 6, -2, 6, 5, 5);
            box(k == CROW ? 0x444656 : 0xf2b038, 0, 5, -5, 1.7f, 1.3f, 2);
            box(coat, 0, 3, 4.5f, 4, 1.3f, 4);
            for (int s : new int[] {-1, 1}) {
                box(k == OWL ? 0xffbe37 : 0xe7eff9, s * 1.6f, 6.6f, -4.5f, 1.5f, 1.5f, .5f);
                box(0x191628, s * 1.6f, 6.6f, -4.8f, .7f, .9f, .25f);
                joint(coat, s * 5, 4.4f, .5f, 5, 1.3f, 5, s, 0);
                box(0xad8650, s * 1.5f, .6f, -1, 1, 1, 2);
            }
        }
    }
    @Override
    public ResourceLocation getTextureLocation(CampWildlife m) {
        return WHITE;
    }
    @Override
    public void render(CampWildlife m, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        var out = buffers.getBuffer(
                kind == SPIRIT ? RenderType.entityTranslucent(WHITE) : RenderType.entityCutoutNoCull(WHITE));
        float t = m.tickCount + partial;
        for (var part : parts) {
            var mesh = part.mesh();
            mesh.zRot = part.wing() * .62f * (float) Math.sin(t * (kind == FIREFLY ? 1.4 : .53));
            mesh.xRot = part.step() * (float) Math.sin(t * .6) * m.walkAnimation.speed(partial);
            mesh.render(pose, out, kind == FIREFLY ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY,
                    kind == SPIRIT ? 0x80ffffff & part.rgb() : part.rgb());
        }
        pose.popPose();
        super.render(m, yaw, partial, pose, buffers, light);
    }
}
