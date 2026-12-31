package com.cybersicilian.exile.rules.spellcraft;

import static java.lang.Math.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;

/** Two uninterrupted annuli. A pair of vertices is the end of one quad and the start of the
 * next, including at 360 degrees. Glyphs and links never cull or split the geometry. */
public final class RuneBands {
    private RuneBands(){}
    public static final double STEP=.14, INNER_WIDTH=.031, OUTER_WIDTH=.023;
    @FunctionalInterface public interface Quads {
        void quad(double ax,double az,double bx,double bz,double cx,double cz,double dx,double dz);
    }
    public static int segments(Orbit ring){return 16*max(6,(int)ceil(ring.radius()*4));}
    public static void emit(Orbit ring,boolean outer,Quads out){
        double r=ring.radius()+(outer?STEP:0);
        double half=(outer?OUTER_WIDTH:INNER_WIDTH)/2;
        strip(ring,r-half,r+half,out);
    }
    public static void fill(Orbit ring,Quads out){
        strip(ring,ring.radius()+INNER_WIDTH/2,ring.radius()+STEP-OUTER_WIDTH/2,out);
    }
    private static void strip(Orbit ring,double low,double high,Quads out){
        if(!ring.drawable())return;
        int n=segments(ring);
        double firstIn=ring.x()+low,firstOut=ring.x()+high;
        double ix=firstIn,iz=ring.z(),ox=firstOut,oz=ring.z();
        for(int i=1;i<n;i++){
            double a=i*(2*PI/n),x=cos(a),z=sin(a);
            double u=ring.x()+low*x,v=ring.z()+low*z;
            double s=ring.x()+high*x,t=ring.z()+high*z;
            out.quad(ix,iz,u,v,s,t,ox,oz);
            ix=u;iz=v;ox=s;oz=t;
        }
        out.quad(ix,iz,firstIn,ring.z(),firstOut,ring.z(),ox,oz);
    }
}
