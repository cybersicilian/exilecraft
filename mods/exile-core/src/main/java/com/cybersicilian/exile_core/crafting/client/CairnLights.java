package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CairnMotion;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StarAura;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle;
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
        long now = level.getGameTime();
        var master = HeartbloodCircle.master(level,be.getBlockPos());
        if (master==null) return;
        var cast = HeartbloodCircle.casting(master,now);
        var light = StarAura.display(master,cast);
        long left=master.data().getLong("tempest_until")-now;
        boolean strike=left>0 && left<=CairnMotion.FLASH_TICKS
                && !Minecraft.getInstance().options.hideLightningFlash().get();
        if (light==null && cast.sign==null && !strike) return;
        double t = (Math.floorMod(now,240)+partial)/20.;
        if (light!=null && level.canSeeSky(be.getBlockPos().above())) {
            pose.pushPose();
            pose.translate(0,StarMotion.JOIN,0);
            beam(pose,buffers,partial,now,light.main().color,.072f);
            if (light.companion()) {
                pose.pushPose();
                pose.translate(.23*Math.cos(Math.PI*t),0,.23*Math.sin(Math.PI*t));
                beam(pose,buffers,partial,now,StarMotion.RENEWAL.color,.032f);
                pose.popPose();
            }
            if (light.orbit()!=null) {
                pose.translate(-.31*Math.cos(Math.PI*t),0,-.31*Math.sin(Math.PI*t));
                beam(pose,buffers,partial,now,light.orbit().color,.045f);
            }
            pose.popPose();
        }
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (!be.getBlockPos().closerToCenterThan(camera.getPosition(),64)) return;
        var right = new Vector3f(1,0,0).rotate(camera.rotation());
        var up = new Vector3f(0,1,0).rotate(camera.rotation());
        var v = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(.5,1,.5);
        if (strike) {
            CairnMotion.strike(CairnMotion.FLASH_TICKS-left+partial,
                    new Sparks(v,pose.last().pose(),right,up,0x91B5FF));
            if (light==null && cast.sign==null) {
                pose.popPose();
                return;
            }
        }
        int tint=cast.sign!=null ? cast.sign.color : light.main().color;
        int arc=0x7f7f7f+((tint & 0xfefefe)>>1);
        StarMotion.crackle(t,cast.sign==null,new Sparks(v,pose.last().pose(),right,up,arc));
        if (light!=null) {
            var sparks = new Sparks(v,pose.last().pose(),right,up,light.main().color);
            StarMotion.horns(t,sparks);
            if (cast.sign==null) {
                light.main().draw(t,sparks);
                if (light.orbit()!=null) {
                    // Keep the field just below the junction, clear of the central sign and Renewal.
                    var field=new Sparks(v,pose.last().pose(),right,up,light.orbit().color);
                    light.orbit().draw(t,(x,y,z,r) -> field.at(.74*x,1.43+.46*y,.74*z,.82*r));
                }
                if (light.companion()) {
                    pose.translate(0,1.22,0);
                    StarMotion.RENEWAL.draw(t,new Sparks(v,pose.last().pose(),right,up,StarMotion.RENEWAL.color));
                }
            }
        }
        if (cast.sign!=null) {
            var sign = new Sparks(v,pose.last().pose(),right,up,cast.sign.color);
            // Keep the seal readable from any side while its depth and orbit stay in the world.
            cast.sign.draw(HeartbloodCircle.channelPhase(master,now,partial),
                    (x,y,z,r) -> sign.at(x*right.x-z*right.z,y,x*right.z+z*right.x,r));
        }
        pose.popPose();
    }

    /** Called with the pose centred on the liquid, in world axes. */
    static void pour(PoseStack pose, MultiBufferSource buffers, float phase) {
        var rotation=Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        var sparks = new Sparks(buffers.getBuffer(RenderType.lightning()),pose.last().pose(),
                new Vector3f(1,0,0).rotate(rotation),new Vector3f(0,1,0).rotate(rotation),0xFF153C);
        CairnMotion.drops(phase,sparks);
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
            // A soft shoulder around each core keeps the seal luminous without a shader pack.
            square((float)x,(float)y,(float)z,(float)halfSize*3.25f,9);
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
