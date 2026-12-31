package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import org.joml.Matrix3x2f;

/** Sweep a section around a case, ferrule or spindle. Heights are always in cabinet units.
 * Each facet gets its own normal. Only the highlight varies with the observer. */
final class Moulding {
    private static final int SIDES=20;
    private static final double[] COS=new double[SIDES], SIN=new double[SIDES];
    static {
        for(int i=0;i<SIDES;i++) {
            COS[i]=cos(2*PI*i/SIDES);
            SIN[i]=sin(2*PI*i/SIDES);
        }
    }

    private final WorldInk ink;
    private final Matrix3x2f transform;

    Moulding(WorldInk ink,Matrix3x2f transform) {
        this.ink=ink;
        this.transform=transform;
    }

    /** A rectangular return with clipped corners. The second station can recede into a well. */
    void band(double x,double y,double w,double h,double corner,double back,
              double inset,double front,int rgb) {
        double c=clamp(corner,.01,min(w,h)*.49);
        double d=clamp(c-inset*.58,.01,min(w,h)*.49-inset);
        double r=x+w,b=y+h,l=x+inset,t=y+inset,u=r-inset,v=b-inset;
        face(x+c,y,r-c,y,back,l+d,t,u-d,t,front,rgb);
        face(r-c,y,r,y+c,back,u-d,t,u,t+d,front,rgb);
        face(r,y+c,r,b-c,back,u,t+d,u,v-d,front,rgb);
        face(r,b-c,r-c,b,back,u,v-d,u-d,v,front,rgb);
        face(r-c,b,x+c,b,back,u-d,v,l+d,v,front,rgb);
        face(x+c,b,x,b-c,back,l+d,v,l,v-d,front,rgb);
        face(x,b-c,x,y+c,back,l,v-d,l,t+d,front,rgb);
        face(x,y+c,x+c,y,back,l,t+d,l+d,t,front,rgb);
    }

    /** Rectangular casting with a rolled edge and solid cap, at most sixteen facets. */
    void shoe(double x,double y,double w,double h,double back,double top,int rgb,int trim) {
        double d=min(3.6,min((top-back)*.24,min(w,h)*.16));
        if (d<=0) return;
        band(x,y,w,h,d*1.45,back,0,top-d,rgb);
        band(x,y,w,h,d*1.45,top-d,d,top,trim);
        ink.solid(x+d,y+d,w-2*d,h-2*d,top,shade(rgb,1),ink.light);
    }

    /** A closed annulus or the sides of a turned cap. Independent axial radii allow elliptical glass. */
    void ring(double cx,double cy,double rx,double ry,double back,double fraction,double top,int rgb) {
        if (rx<=0 || ry<=0 || fraction<0 || (fraction==1 && top==back)) return;
        double ax=rx,ay=0;
        for(int i=1;i<=SIDES;i++) {
            double bx=COS[i%SIDES]*rx,by=SIN[i%SIDES]*ry;
            face(cx+ax,cy+ay,cx+bx,cy+by,back,
                    cx+ax*fraction,cy+ay*fraction,cx+bx*fraction,cy+by*fraction,top,rgb);
            ax=bx;
            ay=by;
        }
    }

    private void face(double x,double y,double u,double v,double z,
                      double a,double b,double c,double d,double k,int colour) {
        // Normals in plate coordinates. Account for any rotation or scaling of the parent first.
        var m=transform;
        double dx=m.m00*(u-x)+m.m10*(v-y),dy=m.m01*(u-x)+m.m11*(v-y);
        double hx=m.m00*(a-x)+m.m10*(b-y),hy=m.m01*(a-x)+m.m11*(b-y);
        double nx=dy*(k-z),ny=-dx*(k-z),nz=dx*hy-dy*hx;
        double length=sqrt(nx*nx+ny*ny+nz*nz);
        if (!(length>1e-7)) return;
        nx/=length;ny/=length;nz/=length;
        // A fixed light from upper left, with a moving specular lobe. The normal and light map
        // also reach the entity pass for shader packs. Keep the underside readable in vanilla.
        double lx=-.39+ink.eyeX,ly=-.57+ink.eyeY;
        double lz=.73+sqrt(max(0,1-ink.eyeX*ink.eyeX-ink.eyeY*ink.eyeY));
        double cos=clamp((nx*lx+ny*ly+nz*lz)/sqrt(lx*lx+ly*ly+lz*lz),0,1);
        double spec=ink.close?ink.finish.polish()*pow(cos,16):0;
        double light=.68+.36*max(0,nz)-.24*ny-.16*nx+spec*.84;
        int tint=shade(colour,light);
        var quad=ink.mesh.batch(SurfaceMesh.WHITE,tint,false,ink.light);
        quad.point(m,x,y,z,0,0,(float)nx,(float)ny,(float)nz);
        quad.point(m,a,b,k,0,1,(float)nx,(float)ny,(float)nz);
        quad.point(m,c,d,k,1,1,(float)nx,(float)ny,(float)nz);
        quad.point(m,u,v,z,1,0,(float)nx,(float)ny,(float)nz);
    }
}
