package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.DisplayView.Run;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;

/** One graduated ruler for a connected run. Each receiver draws just its physical
 * fraction. Only the ends have ferrules, and the carriage can straddle a seam. */
final class DisplayRail {
    private static final double PITCH=W+X*2;
    private static final double Y0=415;
    private DisplayRail() {}

    static void draw(WorldInk ink,Run run,double share,Kind kind,boolean distant) {
        double left=run.start()?38:-X, right=run.end()?W-38:W+X;
        double margin=38+X;
        double needle=38+(PITCH*run.width()-2*margin)*clamp(share,0,1)-PITCH*run.tile();
        double span=right-left, fill=clamp(needle-left,0,span);
        int gold=alloy(ink),iron=iron(ink);
        int tint=kind==Kind.WORKING?ink.finish.light():MachineKit.colour(kind);
        ink.slab(left,Y0-18,span,36,1.6,5,shade(iron,.38),shade(iron,.62));
        if(!distant) for(int sign:new int[]{-1,1}) {
            double y=Y0+sign*16-3;
            ink.slab(left,y,span,6,4,8.3,shade(gold,.51),shade(gold,.8));
            ink.solid(left,y+.3,span,1.5,8.4,shade(gold,1.55),ink.print);
        }
        ink.solid(left,Y0-12,span,24,5.2,0xff151817,ink.light);
        if(fill>.02) {
            ink.solid(left,Y0-10,fill,20,5.6,shade(tint,.86),ink.print);
            ink.solid(left,Y0-8,fill,4,5.7,shade(tint,1.36),ink.print);
            ink.solid(left,Y0+6,fill,4,5.7,shade(tint,.54),ink.light);
        }
        if(!distant) {
            for(int i=0;i<24;i++) {
                double x=left+span*i/24.;
                int h=i%6==0?21:i%3==0?14:7;
                ink.solid(x,Y0-11,i%6==0?2:1.26,h,6.6,i%6==0?0xfff2dfb4:0xff95784e,ink.print);
            }
            ink.solid(left,Y0-10.8,span,2.1,7.6,0x56fff8dc,ink.print);
            if(run.start()) cap(ink,left-15);
            if(run.end()) cap(ink,right);
        }
        // A single moving index, clipped even when an adjacent chunk is culled.
        for (int i=0;i<3;i++) {
            double r=9-3*i, a=max(left,needle-r), b=min(right,needle+r);
            if(b-a<.001)continue;
            ink.solid(a,Y0-18+i,b-a,36-2*i,10+i,i==0?0xff2c1f14:i==1?gold:0xfffff2be,ink.print);
        }
    }

    private static void cap(WorldInk ink,double x) {
        int brass=alloy(ink);
        ink.mould.shoe(x,Y0-22,15,44,2,13,shade(brass,.66),brass);
        ink.solid(x+3,Y0-18,3,35,13.3,shade(brass,1.42),ink.print);
    }

    /** The vertical feed runs continuously from the lower shoe of one key rail
     * to the matching upper socket of the next. The physical web ends at a gap. */
    static void couple(WorldInk ink,int tint) {
        boolean top=ink.carries(TOP), bottom=ink.carries(BOTTOM);
        if(!top&&!bottom)return;
        int trim=alloy(ink),cast=iron(ink);
        for(boolean high:new boolean[]{true,false}) {
            if(high?!top:!bottom)continue;
            double a=high?-Y:429, b=high?-55:H+Y;
            for(int k=0;k<2;k++) {
                int x=k==0?48:476;
                ink.slab(x-15,a,30,b-a,1.3,7,shade(cast,.50),shade(trim,.65));
                ink.slab(x-10,a,20,b-a,7,9,cast,k==0?tint:shade(cast,.82));
                ink.solid(x-8,a,3,b-a,9.12,shade(trim,1.65),ink.print);
                double y=high?b-18:a+5;
                ink.mould.shoe(x-21,y,42,19,5,13,shade(trim,.7),trim);
                ink.solid(x-17,y+4,34,3,13.1,shade(trim,1.48),ink.print);
            }
            // A protected cable and a pair of brass compression fittings.
            double end=high?-51:429, lo=high?a:end, hi=high?end:b;
            ink.slab(228,lo,72,hi-lo,1.2,5,shade(cast,.49),cast);
            ink.slab(242,lo,44,hi-lo,5,9.3,cast,shade(trim,.58));
            ink.solid(247,lo,5,hi-lo,9.6,shade(trim,1.33),ink.print);
            ink.solid(259,lo,15,hi-lo,9.5,shade(tint,.82),ink.print);
            ink.mould.shoe(216,end-10,96,20,4,13,shade(trim,.75),trim);
            for(double x:new double[]{231,296})stud(ink,x,end,6.8,cast);
        }
    }
}
