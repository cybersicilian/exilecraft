package com.cybersicilian.exile_command.client;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Forward labels and inverse picking share one captured world frame, including modded projection changes. */
final class ViewProjection {
    private final Matrix4f forward=new Matrix4f(), inverse=new Matrix4f();
    private Vec3 eye=Vec3.ZERO;
    private boolean ready;

    void clear() { ready=false; }
    boolean ready() { return ready; }
    Vec3 eye() { return eye; }

    void capture(Matrix4f projection,Matrix4f modelView,Vec3 camera) {
        eye=camera;
        forward.set(projection).mul(modelView);
        forward.invert(inverse);
        ready=forward.isFinite() && inverse.isFinite() && finite(camera);
    }

    private static boolean finite(Vec3 p) {
        return Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z);
    }

    /** World origin plus unit direction. Reject unavailable or degenerate frames, including resize. */
    @Nullable Vec3[] ray(double x,double y,int w,int h) {
        if (!ready || w<=0 || h<=0 || !Double.isFinite(x) || !Double.isFinite(y)) return null;
        float nx=(float)(2*x/w-1),ny=(float)(1-2*y/h);
        Vector4f a=inverse.transform(new Vector4f(nx,ny,-1,1));
        Vector4f b=inverse.transform(new Vector4f(nx,ny,1,1));
        if (Math.abs(a.w)<1e-8 || Math.abs(b.w)<1e-8) return null;
        a.div(a.w);
        b.div(b.w);
        Vec3 origin=eye.add(a.x,a.y,a.z);
        var direction=new Vec3(b.x-a.x,b.y-a.y,b.z-a.z).normalize();
        if (!finite(origin) || !finite(direction) || direction.lengthSqr()<.9) return null;
        return new Vec3[]{origin,direction};
    }

    @Nullable double[] project(Vec3 p,int w,int h,boolean depth) {
        if (!ready || w<=0 || h<=0) return null;
        Vector4f c=forward.transform(new Vector4f((float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z),1));
        if (c.w<=.05F || !c.isFinite()) return null;
        double x=(c.x/c.w+1)*.5*w,y=(1-c.y/c.w)*.5*h;
        return depth?new double[]{x,y,1.0/c.w}:new double[]{x,y};
    }
}
