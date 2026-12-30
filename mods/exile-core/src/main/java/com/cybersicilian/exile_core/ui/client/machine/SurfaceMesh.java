package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3x2f;

/**
 * Batch by material, not by rivet. Vertices are in the same top-left drawing units as the face,
 * with +z out towards the observer. Keep normals and light map channels for the active entity shader.
 * No global GL state, frame buffer, custom render stage or hard dependency on a shader pack.
 */
final class SurfaceMesh {
    static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private final Map<ResourceLocation, Sheet> sheets = new LinkedHashMap<>();
    private static final class Sheet {
        final Batch solid = new Batch(), clear = new Batch();
    }
    static final class Batch {
        int size;
        // x,y,z,u,v,nx,ny,nz per vertex, packed light and tint per quad.
        float[] vertices = new float[1024];
        int[] pixels = new int[64];
        void begin(int tint,int light) {
            int i=size/16;
            if (i==pixels.length) {
                pixels=Arrays.copyOf(pixels,i*2);
                vertices=Arrays.copyOf(vertices,vertices.length*2);
            }
            pixels[i]=tint;
            pixels[i+1]=light;
        }
        void point(Matrix3x2f t,double x,double y,double z,double u,double v,float nx,float ny,float nz) {
            vertices[size++]=(float)(t.m00*x+t.m10*y+t.m20);
            vertices[size++]=(float)(t.m01*x+t.m11*y+t.m21);
            vertices[size++]=(float)z;
            vertices[size++]=(float)u;
            vertices[size++]=(float)v;
            vertices[size++]=nx;
            vertices[size++]=ny;
            vertices[size++]=nz;
        }
        void emit(PoseStack.Pose pose,VertexConsumer sink) {
            var m=pose.pose();
            for(int i=0;i<size;i+=8) {
                int j=(i/32)*2;
                sink.addVertex(m,vertices[i],vertices[i+1],vertices[i+2])
                        .setColor(pixels[j]).setUv(vertices[i+3],vertices[i+4])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(pixels[j+1])
                        .setNormal(pose,vertices[i+5],vertices[i+6],vertices[i+7]);
            }
        }
    }

    Batch batch(ResourceLocation art,int argb,boolean transparent,int light) {
        var sheet=sheets.computeIfAbsent(art,ignored->new Sheet());
        var b=transparent || argb>>>24<255 ? sheet.clear : sheet.solid;
        b.begin(argb,light);
        return b;
    }

    void front(Matrix3x2f m,ResourceLocation art,double x,double y,double w,double h,double z,
               double u,double v,double du,double dv,int colour,int light,boolean clear) {
        if (w<=0 || h<=0 || (colour>>>24)==0) return;
        var b=batch(art,colour,clear,light);
        b.point(m,x,y,z,u,v,0,0,1);
        b.point(m,x,y+h,z,u,v+dv,0,0,1);
        b.point(m,x+w,y+h,z,u+du,v+dv,0,0,1);
        b.point(m,x+w,y,z,u+du,v,0,0,1);
    }

    /** The cap of a flap has a real slope, including its lighting normal. */
    void tilted(Matrix3x2f m,ResourceLocation art,double x,double y,double w,double h,double start,double end,
                double u,double v,double du,double dv,int colour,int light,boolean clear) {
        if (start==end) { front(m,art,x,y,w,h,start,u,v,du,dv,colour,light,clear); return; }
        double span=h*hypot(m.m10,m.m11);
        if (span<1e-6 || w<=0 || (colour>>>24)==0) return;
        double slope=(start-end)/span;
        double unit=1/sqrt(1+slope*slope);
        float nx=(float)(slope*unit*m.m10*h/span),ny=(float)(slope*unit*m.m11*h/span),nz=(float)unit;
        var b=batch(art,colour,clear,light);
        b.point(m,x,y,start,u,v,nx,ny,nz);
        b.point(m,x,y+h,end,u,v+dv,nx,ny,nz);
        b.point(m,x+w,y+h,end,u+du,v+dv,nx,ny,nz);
        b.point(m,x+w,y,start,u+du,v,nx,ny,nz);
    }

    void wall(Matrix3x2f t,double x,double y,double u,double v,double back,double front,
              double nx,double ny,int tint,int light) {
        wall(t,x,y,u,v,back,front,back,front,nx,ny,tint,light);
    }

    void wall(Matrix3x2f t,double x,double y,double u,double v,double back,double front,double back2,double front2,
              double nx,double ny,int tint,int light) {
        if (front<=back && front2<=back2) return;
        float a=(float)(t.m00*nx+t.m10*ny), b=(float)(t.m01*nx+t.m11*ny);
        float len=(float)hypot(a,b);
        if (len<1e-6f) return;
        a/=len;
        b/=len;
        var side=batch(WHITE,tint,false,light);
        if ((u-x)*ny-(v-y)*nx>0) {
            double a0=u,b0=v;u=x;v=y;x=a0;y=b0;
            a0=back2;b0=front2;back2=back;front2=front;back=a0;front=b0;
        }
        side.point(t,x,y,back,0,0,a,b,0);
        side.point(t,x,y,front,0,1,a,b,0);
        side.point(t,u,v,front2,1,1,a,b,0);
        side.point(t,u,v,back2,1,0,a,b,0);
    }

    void emit(PoseStack.Pose pose,MultiBufferSource target) {
        for(var pair:sheets.entrySet()) {
            var batch=pair.getValue().solid;
            if (batch.size>0) batch.emit(pose,target.getBuffer(RenderType.entityCutoutNoCull(pair.getKey())));
        }
        for(var pair:sheets.entrySet()) {
            var batch=pair.getValue().clear;
            if (batch.size>0) batch.emit(pose,target.getBuffer(RenderType.entityTranslucent(pair.getKey())));
        }
    }

    void reset() {
        for(var pair:sheets.values()) pair.solid.size=pair.clear.size=0;
        if (sheets.size()>16) sheets.clear();
    }

    int quads() {
        int total=0;
        for (var s:sheets.values()) total+=s.solid.size+s.clear.size;
        return total/32;
    }
}
