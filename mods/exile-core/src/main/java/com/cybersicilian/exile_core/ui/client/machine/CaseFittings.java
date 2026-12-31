package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

/** Cast openings around the drive, instrument clusters and operator controls.
 * All upstands sit outside the working cutout. The centre remains at the same
 * height as the contact plane shared by the ordinary and fitted stations. */
final class CaseFittings {
    private CaseFittings() {}

    private static double shoulder(WorldInk ink,double rise) {
        return min(21,3.3+rise*ink.shell.skin().recess()*1.29);
    }

    private static double bezel(WorldInk ink) {
        return 10.7+ink.shell.skin().recess()*5.5;
    }

    // Number tablets crossing the outer return need to clear both nested lips.
    static double tablet(WorldInk ink) { return max(shoulder(ink,9),bezel(ink))+1.36; }

    static void well(WorldInk ink,double x,double y,double w,double h,double edge,double cut,
                     double rise,int metal,int trim) {
        wellAt(ink,x,y,w,h,edge,cut,shoulder(ink,rise),metal,trim);
    }

    static void wellAt(WorldInk ink,double x,double y,double w,double h,double edge,double cut,
                       double front,int metal,int trim) {
        var die=ink.mould;
        int gasket=shade(metal,.26);
        edge=min(edge,min(w,h)*.21);
        cut=max(edge+2,cut);
        double a=edge*.24,b=edge*.43,c=edge*.67;
        // Shadow on the casting, outside shoulder, machined edge, return wall and gasket.
        die.band(x-.7,y+1.7,w+4,h+4,cut+2,1.15,4.2,1.36,0x0b0705);
        die.band(x+.4,y+3.8,w+5,h+4.5,cut+3,1.12,2.6,1.19,0x160f0c);
        die.band(x,y,w,h,cut,1.23,a,front*.74,shade(metal,.57));
        die.band(x+a,y+a,w-2*a,h-2*a,cut-a*.58,front*.74,b-a,front,metal);
        die.band(x+b,y+b,w-2*b,h-2*b,cut-b*.58,front,c-b,front,trim);
        die.band(x+c,y+c,w-2*c,h-2*c,cut-c*.58,front,edge-c,2.21,gasket);
        // The dark bottom covers only the region inside the roll.
        ink.stockFace(x+edge,y+edge,w-2*edge,h-2*edge,2.11,shade(metal,.34));
        double ix=x+edge,iy=y+edge,iw=w-2*edge,ih=h-2*edge;
        double shade=min(11,min(iw,ih)*.15);
        ink.solid(ix,iy,iw,shade,2.22,0xff100a07,ink.light);
        ink.solid(ix,iy+shade,shade*.70,ih-shade,2.22,0xff170e09,ink.light);
        ink.solid(ix+2,iy+ih-1.2,iw-4,1.2,2.26,shade(trim,.43),ink.light);
    }

    /** A raised escutcheon closes the wide spans above and beside a round instrument. */
    static void dialSeat(WorldInk ink,double cx,double cy,double size,double width) {
        var die=ink.mould;
        double h=size+5,w=min(width,size*1.4),x=cx-w*.5,y=cy-h*.5;
        int cast=iron(ink),gold=alloy(ink);
        well(ink,x,y,w,h,15,26,9,shade(cast,.68),shade(cast,1.2));
        // Room for the scale and a shadow below its spindle. The rim overlaps the
        // flat turned land, while the number plate bridges the return at the bottom.
        double r=size*.478;
        double cap=bezel(ink);
        double y0=cy-size*.012;
        die.ring(cx,y0,r+7,r+7,1.7,(r+5)/(r+7),cap-3.1,shade(cast,.49));
        die.ring(cx,y0,r+5,r+5,cap-3.1,(r+2)/(r+5),cap,shade(gold,1.08));
        die.ring(cx,y0,r+2,r+2,cap,(r-.3)/(r+2),cap-.38,shade(cast,1.41));
        die.ring(cx,y0,r-.3,r-.3,cap-.38,.976,3.4,0x160e0a);
        if (ink.shell.fasteners()) {
            double a=w*.5-29,b=h*.5-24;
            for (int i=0;i<4;i++) {
                double dx=(i%2==0?-a:a),dy=i<2?-b:b;
                if (hypot(dx,dy)>r+10) stud(ink,cx+dx,cy+dy,8.3,gold);
            }
        }
    }

    /** Split retaining bands clamp the upright to the backing. The rolled tube
     * returns into a feed-through at each end instead of stopping in mid-air. */
    static void riser(WorldInk ink,double x,double y,double length,int side) {
        riser(ink,x,y,length,side,false);
    }

    static void riser(WorldInk ink,double x,double y,double length,int side,boolean glass) {
        var m=ink.mould;
        int gold=alloy(ink),cast=iron(ink),copper=0xb46333;
        double v=y+24,span=length-48;
        if(glass) {
            // Each stub ends in its own clamp. A full-length pipe would occlude
            // the lower face of the transparent glass.
            double stem=length*.25-20;
            pipe(ink,x,v,stem,copper);
            pipe(ink,x,v+span-stem,stem,copper);
        } else pipe(ink,x,v,span,copper);
        for (int i=0;i<2;i++) {
            int sign=i==0?-1:1;
            double u=i==0?v:v+span;
            // Faceted elbow, two overlapping cast collars and the tail at the socket.
            double ex=x+side*25,ey=u+sign*23;
            m.shoe(ex-17,ey-17,34,34,1.26,6,shade(cast,.36),cast);
            m.shoe(ex-13,ey-12,26,24,5,13.2,shade(gold,.53),gold);
            // Apply a local transform around the centre of the elbow.
            ink.pivot(x,u,toDegrees(atan2(-side,sign)));
            pipe(ink,x,u-5,42,copper);
            ink.pop();
            double band=y+length*(i==0?.25:.75);
            m.shoe(x-30,band-17,60,34,1.4,7.8,shade(cast,.6),cast);
            m.shoe(x-21,band-13,42,26,7.1,18.2,shade(gold,.84),shade(gold,1.25));
            ink.stockFace(x-18,band-9.5,36,19,18.5,gold);
            ink.solid(x-13,band-9.5,5,19,18.8,shade(gold,1.55),ink.print);
            ink.solid(x+11,band-9.5,4,19,18.8,shade(gold,.59),ink.light);
        }
    }

    private static void pipe(WorldInk ink,double x,double y,double span,int copper) {
        ink.slab(x-11,y,22,span,1.56,9.6,shade(copper,.41),shade(copper,.53));
        ink.stockFace(x-8,y,15,span,9.9,copper);
        ink.solid(x-6,y,3,span,10.15,shade(copper,1.42),ink.print);
        ink.solid(x+5,y,3,span,10.15,shade(copper,.72),ink.light);
    }

    /** The outer straps anchor to the machine side. Their projected extent stays
     * inside this installed cell, including the two halves of a perpendicular fit. */
    static void lug(WorldInk ink,double x,double y,int sign,double back,int cast,int trim) {
        var m=ink.mould;
        int dark=shade(cast,.45);
        double left=sign>0?x:x-15;
        m.shoe(left,y-9,15,62,back,4,dark,cast);
        // The clamp steps in from the shoe. Returning the full cap down to the
        // machine here would put two walls on one plane when seen from the side.
        m.shoe(left+1.5,y-3,12,50,3.3,8,shade(trim,.52),trim);
        double width=20,at=sign>0?x-8:x+8-width;
        m.shoe(at,y+1,width,42,7.2,12.5,trim,shade(trim,1.16));
        ink.stockFace(at+2,y+4,width-4,35,12.75,shade(trim,.95));
        ink.solid(at+4,y+5,4,33,13.05,shade(trim,1.47),ink.print);
        ink.solid(at+width-7,y+4,4,34,13.05,shade(trim,.48),ink.light);
        if(ink.shell.fasteners()) {
            for(int dy:new int[]{11,33})CornerPlate.bolt(ink,at+width*.5,y+dy,6.3,13.18,2.6,trim);
        }
    }

    /** A separate turned shoulder for small individual gauges. The flange sits
     * behind the shared printed scale and cannot cover the number strip. */
    static void flange(WorldInk ink,InstrumentBook.Area box) {
        int size=PanelMeters.diameter(box);
        double x=box.x()+(box.w()-size)/2+size*.5,y=box.y()+(box.h()-size)/2+size*53./110;
        double rx=size*.5,ry=size*53./110;
        int metal=iron(ink),lip=alloy(ink);
        double cap=min(9.2,shoulder(ink,4.5));
        var d=ink.mould;
        d.ring(x+1.6,y+2.7,rx+6.6,ry+6.6,1.17,.88,1.22,0x100b08);
        d.ring(x,y,rx+5.6,ry+5.6,1.24,(rx+4)/(rx+5.6),cap-2.3,shade(metal,.62));
        d.ring(x,y,rx+4,ry+4,cap-2.3,(rx+2)/(rx+4),cap,shade(metal,1.51));
        d.ring(x,y,rx+2,ry+2,cap,rx/(rx+2),cap-.32,lip);
        d.ring(x,y,rx,ry,cap-.32,.96,3.28,0x120e09);
    }
}
