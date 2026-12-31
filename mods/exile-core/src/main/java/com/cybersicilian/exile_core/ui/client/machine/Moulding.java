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

    private static final int FLUTES=SIDES*2;
    private static final double[] FX=new double[FLUTES+1],FY=new double[FLUTES+1];
    private static final double[] TX=new double[FLUTES+1],TY=new double[FLUTES+1];
    static {
        // The valleys finish exactly on the straight segments of the turned
        // bevel. This closes the tiny gaps that appear at grazing angles.
        for(int i=0;i<=FLUTES;i++) {
            int a=(i/2)%SIDES,b=((i+1)/2)%SIDES;
            TX[i]=(COS[a]+COS[b])*.5;
            TY[i]=(SIN[a]+SIN[b])*.5;
            double f=i%2==0?1:.935;
            FX[i]=TX[i]*f;
            FY[i]=TY[i]*f;
        }
    }
    void flutes(double cx,double cy,double rx,double ry,double back,double top,int colour) {
        for(int i=0;i<FLUTES;i++) {
            double x=cx+rx*FX[i],y=cy+ry*FY[i];
            double u=cx+rx*FX[i+1],v=cy+ry*FY[i+1];
            face(x,y,u,v,back,cx+rx*TX[i],cy+ry*TY[i],cx+rx*TX[i+1],cy+ry*TY[i+1],top,
                    shade(colour,i%2==0?1.39:.74));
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
        ink.stockFace(x+d,y+d,w-2*d,h-2*d,top,rgb);
    }

    private static final double[] HX={1,.5,-.5,-1,-.5,.5,1};
    private static final double[] HY={0,.8660254,.8660254,0,-.8660254,-.8660254,0};

    /** Six flats on the same normal-bearing stock as a turned rim. */
    void hex(double x,double y,double r,double z,double end,double top,int metal) {
        for(int i=0;i<6;i++)face(x+r*HX[i],y+r*HY[i],x+r*HX[i+1],y+r*HY[i+1],z,
                x+end*HX[i],y+end*HY[i],x+end*HX[i+1],y+end*HY[i+1],top,metal);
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

    void face(double x,double y,double u,double v,double z,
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
        boolean grain=ink.close && !ink.shell.skin().grain().equals(SurfaceMesh.WHITE);
        // The shadowed return and the burnished crest see different lights.
        double light=.57+.44*max(0,nz)-.29*ny-.19*nx+spec*.68;
        var art=grain?ink.shell.skin().grain():SurfaceMesh.WHITE;
        int surface=shade(colour,grain?light*1.075:light);
        if(ink.incident!=null) surface=ink.incident.tint(surface,(x+u+a+c)*.25,(y+v+b+d)*.25,(z+k)*.5,nx,ny,nz);
        var quad=ink.mesh.batch(art,surface,false,ink.light);
        // Rotate stock along the extrusion. The same local dimensions give the same
        // grain at every view angle, without subdividing a wall into small quads.
        double along=clamp((abs(dx)+abs(dy))/525.,.023,.994);
        double across=clamp((abs(hx)+abs(hy)+abs(k-z))/109.,.052,.994);
        double u0=x*.05093+y*.01592, v0=x*.01751+y*.05411;
        double us=grain?(1-along)*(u0-floor(u0)):0;
        double vs=grain?(1-across)*(v0-floor(v0)):0;
        quad.point(m,x,y,z,us,vs,(float)nx,(float)ny,(float)nz);
        quad.point(m,a,b,k,us,vs+across,(float)nx,(float)ny,(float)nz);
        quad.point(m,c,d,k,us+along,vs+across,(float)nx,(float)ny,(float)nz);
        quad.point(m,u,v,z,us+along,vs,(float)nx,(float)ny,(float)nz);
    }
}
