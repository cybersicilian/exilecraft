package com.cybersicilian.exile_scp.client;

import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the carbuncle's body with its mutated texture, then the tentacle: a chain of segments from the mouth to the
 * head of whatever it holds, or, idle, a short length swaying below it with a tip on the end.
 */
public final class CarbuncleRenderer extends MobRenderer<CarbuncleEntity, CarbuncleModel> {
    private static final double SPACING = 0.11;

    public CarbuncleRenderer(EntityRendererProvider.Context context) {
        super(context, new CarbuncleModel(context.bakeLayer(CarbuncleModel.LAYER)), 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(CarbuncleEntity entity) {
        return SpecimenTextures.forSpecimen(entity, "carbuncle");
    }

    @Override
    public void render(CarbuncleEntity entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTicks, pose, buffers, light);
        float age = entity.tickCount + partialTicks;
        Vec3 base = entity.getPosition(partialTicks);
        LivingEntity held = entity.held();
        Vec3 end;
        if (held != null) {
            Vec3 p = held.getPosition(partialTicks);
            end = new Vec3(p.x, p.y + held.getBbHeight() * 0.9, p.z).subtract(base);
        } else {
            end = new Vec3(Mth.sin(age * 0.05F) * 0.12, -0.55 - Mth.sin(age * 0.07F) * 0.08, Mth.cos(age * 0.04F) * 0.12);
        }
        Vec3 start = new Vec3(0, 0.04, 0);
        Vec3 span = end.subtract(start);
        int n = Math.max(3, (int) (span.length() / SPACING));
        VertexConsumer vc = buffers.getBuffer(model.renderType(getTextureLocation(entity)));
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n;
            double wave = Mth.sin((float) (t * Math.PI)) * (held != null ? 0.12 * Mth.sin(age * 0.35F) : 0.04);
            Vec3 at = start.add(span.scale(t)).add(wave, 0, -wave);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            (i == n && held == null ? model.tip() : model.segment()).render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
