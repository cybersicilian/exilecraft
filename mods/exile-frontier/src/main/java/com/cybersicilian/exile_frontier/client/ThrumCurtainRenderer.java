package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumCurtainEntity;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumCurtainEntity.Slice;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The Thrummother's curtain of bees (#2652): a floor-to-dome wall {@link ThrumCurtainEntity#THICK} blocks thick from the
 * dance floor's edge to the wall, drawn as stacked translucent slabs of moving bees, one a block along its arm, each as
 * high as the dome is there. Its gap glows gold, and so does the gap's next place before it moves; a peeled band is
 * open; a lit pot's smoke parts it, slab by slab. The loose bees round it are the entity's own particles.
 *
 * <p>Its texture ({@code textures/entity/thrum_curtain.png}) is a placeholder speckle of bees until its art; it
 * scrolls up and sideways so the wall seethes.
 */
public class ThrumCurtainRenderer extends EntityRenderer<ThrumCurtainEntity> {
    private static final ResourceLocation TEXTURE = ExileFrontier.id("textures/entity/thrum_curtain.png");
    /** Its body's colours: the bees dark amber, the gap gold, the warned gap paler gold. */
    private static final int BEES = 0xC8_5A3A1E, GAP = 0x70_F2C24A, WARNED = 0x48_F6DC94;
    /** How many slabs high a texture repeat is, and how fast it seethes (repeats a tick). */
    private static final float TILE = 2.0F, SEETHE = 0.02F;

    public ThrumCurtainRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ThrumCurtainEntity curtain) {
        return TEXTURE;
    }

    @Override
    public boolean shouldRender(ThrumCurtainEntity curtain, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(curtain.getBoundingBoxForCulling());
    }

    @Override
    public void render(ThrumCurtainEntity curtain, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
            int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        Vec3 arm = curtain.arm(), side = new Vec3(-arm.z, 0.0, arm.x).scale(ThrumCurtainEntity.THICK / 2.0);
        Vec3 centre = curtain.position();
        float scroll = (curtain.tickCount + partial) * SEETHE;
        PoseStack.Pose at = pose.last();
        for (double r = ThrumCurtainEntity.FROM; r < ThrumCurtainEntity.TO; r += 1.0) {
            Slice slice = curtain.slice(r + 0.5);
            if (slice == Slice.OPEN) continue;
            double h = ThrumCurtainEntity.height(r + 0.5);
            Vec3 mid = arm.scale(r + 0.5);
            if (curtain.smoked(centre.add(mid).add(0.0, 1.0, 0.0))) continue; // smoke parts it
            int colour = slice == Slice.BEES ? BEES : slice == Slice.GAP ? GAP : WARNED;
            int lit = slice == Slice.BEES ? light : LightTexture.FULL_BRIGHT;
            Vec3 a = arm.scale(r), b = arm.scale(r + 1.0);
            float u0 = (float) r / TILE + scroll, u1 = (float) (r + 1.0) / TILE + scroll, v = (float) h / TILE;
            // the two broad faces, then the top
            quad(vc, at, a.add(side), b.add(side), h, u0, u1, scroll, v + scroll, colour, lit, side.normalize());
            quad(vc, at, b.subtract(side), a.subtract(side), h, u1, u0, scroll, v + scroll, colour, lit,
                    side.normalize().reverse());
            top(vc, at, a, b, side, h, u0, u1, colour, lit);
        }
        super.render(curtain, yaw, partial, pose, buffers, light);
    }

    /** One upright face from {@code p} to {@code q} on the floor, {@code h} high (entity-translucent draws both sides). */
    private static void quad(VertexConsumer vc, PoseStack.Pose at, Vec3 p, Vec3 q, double h, float u0, float u1,
            float v0, float v1, int colour, int light, Vec3 normal) {
        vertex(vc, at, p.x, 0.0, p.z, u0, v1, colour, light, normal);
        vertex(vc, at, q.x, 0.0, q.z, u1, v1, colour, light, normal);
        vertex(vc, at, q.x, h, q.z, u1, v0, colour, light, normal);
        vertex(vc, at, p.x, h, p.z, u0, v0, colour, light, normal);
    }

    private static void top(VertexConsumer vc, PoseStack.Pose at, Vec3 a, Vec3 b, Vec3 side, double h, float u0, float u1,
            int colour, int light) {
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        vertex(vc, at, a.x - side.x, h, a.z - side.z, u0, 0.0F, colour, light, up);
        vertex(vc, at, a.x + side.x, h, a.z + side.z, u0, 1.0F, colour, light, up);
        vertex(vc, at, b.x + side.x, h, b.z + side.z, u1, 1.0F, colour, light, up);
        vertex(vc, at, b.x - side.x, h, b.z - side.z, u1, 0.0F, colour, light, up);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose at, double x, double y, double z, float u, float v,
            int colour, int light, Vec3 n) {
        vc.addVertex(at, (float) x, (float) y, (float) z).setColor(colour).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, (float) n.x, (float) n.y, (float) n.z);
    }
}
