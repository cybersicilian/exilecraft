package com.cybersicilian.exile_core.multiblock.form.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** A bounded section of the block atlas on all six sides. Surface normals
 * follow the posed mechanism, including non-uniform scales. */
final class DisplayBoxes {
    private DisplayBoxes() {}
    private static final Direction[] SIDES=Direction.values();

    static void draw(PoseStack pose,VertexConsumer out,Vec3 p,float w,float h,float d,
                     TextureAtlasSprite sprite,int shade,int lit) {
        if (w<=0 || h<=0 || d<=0) return;
        pose.pushPose();
        try {
            pose.translate(p.x,p.y,p.z);
            pose.scale(w,h,d);
            for (var side:SIDES) {
                var normal=Vec3.atLowerCornerOf(side.getNormal());
                var right=side.getAxis()==Direction.Axis.Y?new Vec3(1,0,0):new Vec3(normal.z,0,-normal.x);
                var up=normal.cross(right);
                Vec3 n=normal.scale(.5),u=right.scale(.5),v=up.scale(.5);
                emit(out,pose.last(),n.subtract(u).subtract(v),side,sprite.getU0(),sprite.getV1(),shade,lit);
                emit(out,pose.last(),n.add(u).subtract(v),side,sprite.getU1(),sprite.getV1(),shade,lit);
                emit(out,pose.last(),n.add(u).add(v),side,sprite.getU1(),sprite.getV0(),shade,lit);
                emit(out,pose.last(),n.subtract(u).add(v),side,sprite.getU0(),sprite.getV0(),shade,lit);
            }
        } finally {
            pose.popPose();
        }
    }

    private static void emit(VertexConsumer out,PoseStack.Pose pose,Vec3 p,Direction side,float u,float v,int argb,int light) {
        out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(argb).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose,side.getStepX(),side.getStepY(),side.getStepZ());
    }
}
