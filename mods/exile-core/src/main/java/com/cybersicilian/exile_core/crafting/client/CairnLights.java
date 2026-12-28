package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StarAura;
import com.cybersicilian.exile_core.crafting.StarMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One world clock drives the sky beam and the moving sign over the basin, including under a roof. */
final class CairnLights {
    private CairnLights() {}

    static void draw(CraftingStumpBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers) {
        var level = be.getLevel();
        if (level == null) return;
        var light = StarAura.display(level,be.getBlockPos());
        if (light == null) return;
        long now = level.getGameTime();
        double t = (Math.floorMod(now,240)+partial)/20.;
        if (level.canSeeSky(be.getBlockPos().above())) {
            beam(pose,buffers,partial,now,light.main().color,.07f);
            if (light.companion()) {
                pose.pushPose();
                pose.translate(.23*Math.cos(Math.PI*t),0,.23*Math.sin(Math.PI*t));
                beam(pose,buffers,partial,now,StarMotion.RENEWAL.color,.032f);
                pose.popPose();
            }
        }
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (light.main()==StarMotion.GOLD || !be.getBlockPos().closerToCenterThan(camera.getPosition(),48)) return;
        var right = new Vector3f(1,0,0).rotate(camera.rotation());
        var up = new Vector3f(0,1,0).rotate(camera.rotation());
        var v = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(.5,1,.5);
        light.main().draw(t,new Sparks(v,pose.last().pose(),right,up,light.main().color));
        if (light.companion()) {
            pose.translate(0,1.22,0);
            StarMotion.RENEWAL.draw(t,new Sparks(v,pose.last().pose(),right,up,StarMotion.RENEWAL.color));
        }
        pose.popPose();
    }

    private static void beam(PoseStack pose, MultiBufferSource buffers, float partial, long now, int color, float radius) {
        BeaconRenderer.renderBeaconBeam(pose,buffers,BeaconRenderer.BEAM_LOCATION,partial,1,
                now,1,BeaconRenderer.MAX_RENDER_Y,color,radius,2*radius);
    }

    /** Billboard each spark in a single additive batch, without spawning entities or sending particles. */
    private record Sparks(VertexConsumer v, Matrix4f matrix, Vector3f right, Vector3f up, int color)
            implements StarMotion.Lights {
        public void at(double x, double y, double z, double halfSize) {
            if (halfSize<.002) return;
            square((float)x,(float)y,(float)z,(float)halfSize*1.9f,32);
            square((float)x,(float)y,(float)z,(float)halfSize,210);
        }

        private void square(float x, float y, float z, float s, int alpha) {
            corner(x,y,z,-s,-s,alpha);
            corner(x,y,z,s,-s,alpha);
            corner(x,y,z,s,s,alpha);
            corner(x,y,z,-s,s,alpha);
        }

        private void corner(float x, float y, float z, float d, float h, int alpha) {
            v.addVertex(matrix,x+right.x*d+up.x*h,y+right.y*d+up.y*h,z+right.z*d+up.z*h)
                    .setColor(color>>16&255,color>>8&255,color&255,alpha);
        }
    }
}
