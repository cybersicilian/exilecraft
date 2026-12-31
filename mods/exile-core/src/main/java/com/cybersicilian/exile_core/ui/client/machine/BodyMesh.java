package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;

/** Solids in the master renderer's turned block coordinates. Reuses the plate
 * batches, normal transform, cutout/transparent passes and native light maps. */
final class BodyMesh {
    private static final Matrix3x2f ID=new Matrix3x2f();
    private static final Vec3 Y=new Vec3(0,1,0), X=new Vec3(1,0,0);
    private static final int FULL=0xf000f0;
    static final int SIDES=12;
    private static final double[] COS=new double[SIDES], SIN=new double[SIDES];

    static {
        for (int i=0;i<SIDES;i++) {
            COS[i]=cos(i*PI*2/SIDES);
            SIN[i]=sin(i*PI*2/SIDES);
        }
    }

    record Finish(ResourceLocation art,double u,double v,double du,double dv,int colour,int light) {
        Finish(ResourceLocation art,int colour,int light) { this(art,0,0,1,1,colour,light); }
        Finish tint(int argb) { return new Finish(art,u,v,du,dv,argb,light); }
        Finish dim(double f) { return tint(shade(colour,f)); }
        Finish lit(int argb) { return new Finish(art,u,v,du,dv,argb,FULL); }
    }

    private final SurfaceMesh target;
    final Finish frame,shaft,edge,brace;
    final boolean detail;

    BodyMesh(SurfaceMesh target,WorkingBook.Metals stock,int light,boolean detail) {
        this.target=target;
        this.detail=detail;
        frame=new Finish(stock.frame(),-1,light);
        shaft=new Finish(stock.shaft(),-1,light);
        edge=new Finish(stock.edge(),-1,light);
        brace=new Finish(stock.brace(),-1,light);
    }

    static Finish light(int argb) { return new Finish(SurfaceMesh.WHITE,argb,FULL); }
    static int shade(int c,double f) {
        return (c&0xff000000) | (min(255,(int)((c>>16&255)*f))<<16)
                | (min(255,(int)((c>>8&255)*f))<<8) | min(255,(int)((c&255)*f));
    }

    /** The order of the corners defines the outward normal. */
    void quad(Finish mat,Vec3 a,Vec3 b,Vec3 c,Vec3 d) {
        double ax=b.x-a.x,ay=b.y-a.y,az=b.z-a.z,bx=d.x-a.x,by=d.y-a.y,bz=d.z-a.z;
        double x=ay*bz-az*by,y=az*bx-ax*bz,z=ax*by-ay*bx;
        double length=sqrt(x*x+y*y+z*z);
        if (!(length>1e-11)) return;
        float nx=(float)(x/length),ny=(float)(y/length),nz=(float)(z/length);
        double l=mat.light==FULL?.93:.81;
        l=clamp(l+.2*ny+.075*nx+.065*abs(nz),.57,1.13);
        int tint=shade(mat.colour,l);
        var q=target.batch(mat.art,tint,tint>>>24!=255,mat.light);
        double u=mat.u,v=mat.v,r=u+mat.du,s=v+mat.dv;
        q.point(ID,a.x,a.y,a.z,u,s,nx,ny,nz);
        q.point(ID,b.x,b.y,b.z,r,s,nx,ny,nz);
        q.point(ID,c.x,c.y,c.z,r,v,nx,ny,nz);
        q.point(ID,d.x,d.y,d.z,u,v,nx,ny,nz);
    }

    void box(Finish mat,Vec3 center,double x,double y,double z) {
        if (min(x,min(y,z))<=0) return;
        double r=x*.5,h=y*.5,d=z*.5;
        solid(mat,center.add(-r,-h,-d),center.add(r,-h,-d),center.add(r,h,-d),center.add(-r,h,-d),
                center.add(-r,-h,d),center.add(r,-h,d),center.add(r,h,d),center.add(-r,h,d));
    }

    /** Flat bar, its long axis in the working plane. Length follows the two pins. */
    void bar(Finish mat,Vec3 a,Vec3 b,double width,double depth) {
        double x=b.x-a.x,y=b.y-a.y,d=hypot(x,y);
        if (d<.00001) return;
        double u=-y*width*.5/d,v=x*width*.5/d,r=depth*.5;
        solid(mat,a.add(-u,-v,-r),b.add(-u,-v,-r),b.add(u,v,-r),a.add(u,v,-r),
                a.add(-u,-v,r),b.add(-u,-v,r),b.add(u,v,r),a.add(u,v,r));
    }

    private void solid(Finish mat,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 e,Vec3 f,Vec3 g,Vec3 h) {
        quad(mat,a,d,c,b); quad(mat,e,f,g,h);
        quad(mat,a,e,h,d); quad(mat,f,b,c,g);
        quad(mat,d,h,g,c); quad(mat,a,b,f,e);
    }

    void rod(Finish mat,Vec3 a,Vec3 b,double radius) {
        taper(mat,a,b,radius,radius);
    }

    void taper(Finish mat,Vec3 a,Vec3 b,double start,double end) {
        if (min(start,end)<=0 || a.distanceToSqr(b)<1e-12) return;
        var axis=b.subtract(a).normalize();
        var u=axis.cross(abs(axis.y)>.94?X:Y).normalize();
        var v=axis.cross(u);
        int sides=detail?SIDES:6,step=SIDES/sides;
        Vec3 first=null,last=null,prev=null,root=null,tip=null,back=null;
        for (int i=0;i<=sides;i++) {
            int slot=i*step%SIDES;
            double co=COS[slot],si=SIN[slot];
            double x=co*u.x+si*v.x,y=co*u.y+si*v.y,z=co*u.z+si*v.z;
            var p=a.add(x*start,y*start,z*start);
            var q=b.add(x*end,y*end,z*end);
            if (i==0) { first=p;root=q; }
            else {
                quad(mat,last,p,q,tip);
                if (i%2==1 && i>=3 && i<sides) {
                    quad(mat,first,p,last,prev);
                    quad(mat,root,back,tip,q);
                }
            }
            prev=last;last=p;back=tip;tip=q;
        }
    }

    void axle(Finish mat,Vec3 c,double z0,double z1,double radius) {
        rod(mat,new Vec3(c.x,c.y,z0),new Vec3(c.x,c.y,z1),radius);
    }

    void post(Finish mat,Vec3 c,double y0,double y1,double radius) {
        rod(mat,new Vec3(c.x,y0,c.z),new Vec3(c.x,y1,c.z),radius);
    }

    /** Two crossed fins are visible from both elevations. The glow broadens
     * across the same axis without forming a jointed tube or obscuring the core. */
    void flare(Vec3 a,Vec3 b,double width,int core,int corona) {
        var axis=b.subtract(a).normalize();
        var u=axis.cross(abs(axis.y)>.94?X:Y).normalize();
        var v=axis.cross(u);
        double len=width*.46;
        var p=a.subtract(axis.scale(len));
        var q=b.add(axis.scale(len));
        for (int pass=0;pass<2;pass++) {
            double r=width*(pass==0?1:3.62);
            var medium=light(pass==0?core:corona);
            var x=u.scale(r);
            var y=v.scale(r);
            quad(medium,p.subtract(x),q.subtract(x),q.add(x),p.add(x));
            quad(medium,p.subtract(y),q.subtract(y),q.add(y),p.add(y));
        }
    }
}
