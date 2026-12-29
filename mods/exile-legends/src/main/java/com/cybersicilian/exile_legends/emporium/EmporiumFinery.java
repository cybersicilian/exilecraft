package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Inlaid surfaces and illuminated glass. Atlas cut by tools/emporium/finery.py. */
final class EmporiumFinery {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("exile_legends", "textures/entity/emporium.png");
    private static final RenderType SILK = RenderType.entityCutoutNoCull(ATLAS);
    private static final RenderType LIGHT = RenderType.entityTranslucentEmissive(ATLAS);
    private static final RenderType WOOD = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath("exile_legends", "textures/entity/parquet.png"));
    private final PoseStack pose;
    private final MultiBufferSource buffers;

    EmporiumFinery(PoseStack pose, MultiBufferSource buffers) {
        this.pose = pose;
        this.buffers = buffers;
    }

    void draw(double time) {
        pose.pushPose();
        pose.translate(0, .006, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        var floor = buffers.getBuffer(WOOD);
        for (int x = -12; x < 12; x += 4) {
            for (int z = -6; z < 6; z += 4) {
                vertex(floor, x, z, 0, 0, 1, 255);
                vertex(floor, x+4, z, 0, 1, 1, 255);
                vertex(floor, x+4, z+4, 0, 1, 0, 255);
                vertex(floor, x, z+4, 0, 0, 0, 255);
            }
        }
        pose.popPose();
        panel(LIGHT, 0, 5.72, -3.93, 9.64, 3.82, 0, 0, 240, 96, 255);
        for (int i = 0; i < EmporiumLayout.CASES; i++) {
            panel(SILK, EmporiumLayout.frame(i) - .5, 2.94, -3.565, 1.405, 1.457,
                    i == 2 ? 40 : 0, 96, 40, 40, 255);
        }
        for (int s : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(s * 4.28, 3.95, .76);
            pose.mulPose(Axis.YP.rotationDegrees(-90 * s));
            panel(SILK, 0, 0, 0, 6.7, 1.11, 84, 96, 144, 30, 255);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, .079, 1.50);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        panel(SILK, 0, 0, 0, 2.08, 5.1, 0, 140, 48, 104, 255);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 7.97, .50);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        panel(LIGHT, 0, 0, 0, 11, 9, 96, 128, 160, 128, 255);
        pose.popPose();
        for (int i = 0; i < 45; i++) {
            double t = time * .021 + i * 13.01;
            double x = (i % 2 == 0 ? 1 : -1) * (2.03 + 1.73 * Math.sin(t * .26));
            double y = 4.17 + Math.sin(t * .39) * 1.38 + .1 * Math.cos(t);
            double z = -2.4 + 3.7 * (.5 + .5 * Math.sin(t * .47));
            double size = .068 + .058 * Math.cos(t);
            spark(x, y, z, size);
        }
    }

    private static final RenderType ANATOMY = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath("exile_legends", "textures/entity/anatomy.png"));

    void specimens(double time) {
        panel(ANATOMY,0,3.26,-13.93,8.82,4.96,0,0,256,144,255);
        double beat = Math.pow(.5+.5*Math.cos(time*.40),8) + .45*Math.pow(.5+.5*Math.cos(time*.4-1.65),12);
        panel(ANATOMY,0,3.77,-13.07,2.24+.15*beat,2.84+.22*beat,8,144,84,110,255);
        for (int side : new int[]{-1,1}) {
            double drift = Math.sin(time*.045+side);
            panel(ANATOMY,side*2.59+.07*drift,2.68+.09*drift,-11.97,1.28,1.97,side<0?120:183,162,60,94,255);
            for (int i=0; i<10; i++) {
                double y = 1.49 + (time*.015 + i*.59)%2.45;
                double x = side*2.59+.56*Math.sin(i*34+y*.33);
                spark(x,y,-11.68,.035+i%3*.012);
            }
        }
    }

    void cartouche() {
        panel(SILK,0,-.247,0,1.30,.666,48,207,44,23,255);
    }

    void caseGlass() {
        for (int side=0; side<4; side++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(side*90));
            panel(LIGHT,0,1.635,side%2==0 ? .475 : .611,side%2==0 ? 1.22 : .95,1.0,240,0,16,16,185);
            pose.popPose();
        }
    }

    void spark(double x, double y, double z, double size) {
        panel(LIGHT, x, y, z, size * 3.8, size * 3.8, 48, 169, 32, 32, 232);
        panel(LIGHT, x, y, z + .008, size, size, 53, 149, 15, 15, 255);
    }

    private void panel(RenderType type, double x, double y, double z, double w, double h,
                       int u, int v, int width, int height, int alpha) {
        var out = buffers.getBuffer(type);
        float a = (u + .125f) / 256, b = (v + .125f) / 256;
        float c = (u + width - .125f) / 256, d = (v + height - .125f) / 256;
        vertex(out, x - w / 2, y - h / 2, z, a, d, alpha);
        vertex(out, x + w / 2, y - h / 2, z, c, d, alpha);
        vertex(out, x + w / 2, y + h / 2, z, c, b, alpha);
        vertex(out, x - w / 2, y + h / 2, z, a, b, alpha);
    }

    private void vertex(VertexConsumer out, double x, double y, double z, float u, float v, int alpha) {
        out.addVertex(pose.last(), (float)x, (float)y, (float)z).setColor(255,255,255,alpha).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0,0,1);
    }
}
