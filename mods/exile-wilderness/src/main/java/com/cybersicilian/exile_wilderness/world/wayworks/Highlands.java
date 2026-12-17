// From Wayworks' Flight, then fitted to the pack's own ground (#3560): no longer an export.
package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.function.IntBinaryOperator;

/** Folded ridges on a broad regional field, with solution arches above shallow halls. */
final class Highlands {
    /** An arch. {@code lift} is how far the ground here stands above the model's street, and the whole cut with it. */
    record Vault(int x,int z,int floor,boolean rotate,int rise,int lift) {
        /** On lifted ground the pit under the arch stops short of the halls, which carry on below it. */
        boolean raised() {return lift>12;}
        int pit() {return raised() ? 50+lift : floor;}
        int along(int x,int z) {return rotate ? x-this.x : z-this.z;}
        int across(int x,int z) {return rotate ? z-this.z : x-this.x;}
    }
    record Cut(int floor,int roof) {}

    private static final int STREET=77;
    // Over this much lift the crown would meet the height where the relief stops (224).
    private static final int LIFT=55, TILT=24, SHORE=66;
    private final Relief model;
    Highlands(Relief model) {this.model=model;}

    private static double ease(double t) {
        t=Math.clamp(t,0.,1.);
        return t*t*(3-2*t);
    }

    // Ridges start some way out from the start of the land.
    private static double strength(int x,int z) {
        return ease((Math.max(Math.abs(x),Math.abs(z))-550)/180.);
    }

    /** The arch over a shallow hall, or null. {@code pack} is the ground before any Wayworks relief. */
    Vault vault(Karst.Hall h,IntBinaryOperator pack) {
        int x=h.x(),z=h.z();
        if(h.floor()<20 || strength(x,z)<.99 || model.field(x,z,157,302)<-.12) return null;
        boolean rotate=model.field(x,z,89,303)>0;
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE,sum=0;
        for(int a=-1;a<=1;a++) for(int b=-1;b<=1;b++) {
            int y=pack.applyAsInt(x+a*(rotate?49:36),z+b*(rotate?36:49));
            low=Math.min(low,y); high=Math.max(high,y); sum+=y;
        }
        int lift=Math.max(0,Math.round(sum/9f)-STREET);
        if(low<SHORE || lift>LIFT || high-low>TILT) return null;
        return new Vault(x,z,h.floor(),rotate,111+(int)(29*model.field(x,z,81,304)),lift);
    }

    // Arches have their own crown: no ridge runs into one.
    private static double edge(int x,int z,Vault vault) {
        if(vault==null) return 0;
        return ease((52-Math.max(Math.abs(vault.across(x,z)),Math.abs(vault.along(x,z))))/12.);
    }

    private double scree(int x,int z) {return model.field(x,z,17,310)+.45*model.field(x,z,6,311);}

    /** How far the ridges raise the ground. {@code base} is the model's height, which holds its streams. */
    double rise(int x,int z,int base,Vault vault) {
        double scale=strength(x,z)*(1-edge(x,z,vault));
        if(scale==0) return 0;
        double warp=model.field(x,z,67,306);
        double fold=model.field(x,z,149,307)+.24*warp+.08*model.field(x,z,21,308);
        double ridge=ease(1-Math.abs(fold)*2.1);
        double range=ease(.48+model.field(x,z,271,309));
        // Keep incised waterways between fluted walls.
        return scale*range*(15+ridge*(100+32*warp+23*scree(x,z)))*ease((base-62)/12.);
    }

    /** How far an arch stands over the ground it is set on. */
    double crown(int x,int z,double ground,Vault vault) {
        double edge=edge(x,z,vault);
        if(edge==0) return 0;
        int u=vault.across(x,z),v=vault.along(x,z);
        double scree=scree(x,z);
        // A resistant rib crosses the softer bed. The two shoulders
        // survive as spires while the stream cuts through the middle.
        double cut=Math.abs(v+8*model.field(x,z,24,312)+3*scree);
        double spur=ease((48-Math.abs(u))/22.)*ease((40-cut)/24);
        double crown=vault.rise+28*scree+24*ease((Math.abs(u)-10)/12.);
        return edge*Math.max(0,STREET-1+vault.lift-ground+spur*crown);
    }

    Cut cut(Vault vault,int x,int z) {
        if(vault==null) return null;
        int u=vault.across(x,z),v=vault.along(x,z);
        if(Math.abs(u)>36 || Math.abs(v)>49) return null;
        double grit=model.field(x,z,7,313);
        double side=u+6*model.field(x,z,21,314)+2*grit;
        double width=23+4*model.field(x,z,23,315)+3*grit;
        if(Math.abs(side)>=width) return null;
        double arch=Math.sqrt(1-side*side/(width*width));
        // Two broken terraces drop away from the mouths to the pit.
        double lip=ease((Math.abs(v)+2*grit-4)/19);
        int floor=vault.pit()+(int)Math.round(lip*(70+vault.lift+4*grit-vault.pit()));
        int roof=86+vault.lift+(int)(arch*(50+14*model.field(x,z,14,316)+7*grit));
        return new Cut(floor,roof);
    }
}
