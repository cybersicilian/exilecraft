package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.PressWindow.Stroke;

/** The two bronze slides travel with the crosshead. The column base belongs
 * to the fixed bed. Both projections use the same clearances and cam. */
final class PressGuide {
    private PressGuide() {}
    static final double CAP=73, SEAL=73.25, BASE=96, FOOT=94.72;
    static final double SHOE=10, COLLAR=9.1, COLLAR_INSET=.45;
    static final double HALF=49, BORE=3.2, OUTER=7.75;
    static final double RAM_LEFT=38, RAM_RIGHT=122;
    static final double RISE=.6, MAX_TRAVEL=10;

    static double head(double travel) { return CAP+RISE+clamp(travel,0,MAX_TRAVEL); }
    static double column(int hand) { return 80+hand*HALF; }

    static void draw(InstrumentCanvas ink,ConsoleSkin skin,Stroke d,double lip) {
        var tool=new Die(ink,skin,d);
        int iron=skin.casting(),brass=skin.trim();
        double jaw=d.jaw(), top=jaw+COLLAR_INSET;
        // This recess occludes any wiring behind it, including between the dies.
        tool.stripe(21,67,118,BASE-67,2.24,0xff100b09,false);
        tool.stripe(38,72,84,BASE-72,2.26,shade(iron,.25),false);
        tool.stripe(39,top+COLLAR,82,min(1.45,BASE-top-COLLAR),2.29,0xff100a07,false);
        tool.stripe(48,BASE-1.08,64,1.08,2.33,shade(iron,.64),false);

        // The fixed gland has a mouth at SEAL. The polished shaft extends to
        // the moving platen. The hidden overlap is behind the platen, never
        // inside its sliding contact. Highlight moves with the viewing angle.
        tool.piston(80,SEAL,10.8,jaw-SEAL,3.44,iron);
        tool.block(64,69,32,SEAL-69,2.38,4.91,shade(iron,.83),brass);
        tool.stripe(66,SEAL-.92,28,.92,5.04,shade(brass,1.36),true);
        tool.block(62,jaw,36,3.7,2.62,4.08,shade(iron,.74),brass);

        for(int side=-1;side<=1;side+=2) {
            double cx=column(side);
            tool.piston(cx,CAP,BORE,FOOT-CAP,3.38,iron);
            tool.block(cx-6.4,66,12.8,CAP-66,2.31,4.18,iron,brass);
            tool.block(cx-8.3,FOOT,16.6,BASE-FOOT,2.31,5.33,iron,shade(brass,.87));
            // The slide takes up the bore in front of the polished column.
            // Its inner edge overlaps only the crosshead's lateral lug.
            double lug=side<0?cx+5:RAM_RIGHT-4;
            tool.block(lug,top+1.1,6,6.85,3.71,4.08,shade(iron,.73),iron);
            double cap=lip-.7;
            tool.block(cx-OUTER,top,2*OUTER,COLLAR,3.71,cap,shade(iron,.81),shade(brass,1.04));
            tool.stripe(cx-5.6,top+1.44,11.2,1.15,cap+.12,shade(brass,1.57),true);
            tool.stripe(cx-5.6,top+COLLAR-2.25,11.2,.93,cap+.16,shade(brass,.79),false);
            if(tool.near()) {
                tool.stripe(cx-2.45,top+2.52,4.9,4.34,cap+.23,shade(brass,.46),false);
                tool.stripe(cx-1.68,top+2.87,3.4,3.28,cap+.28,shade(brass,1.17),true);
                tool.stripe(cx-1.19,top+4.14,2.42,.92,cap+.36,0xff3d2712,false);
            }
        }
    }

    /** Only the finish is projection specific. Flats use the same light
     * calculation as the normal-bearing faces of the world casting. */
    private record Die(InstrumentCanvas ink,ConsoleSkin skin,Stroke drive) {
        boolean near() { return !(ink instanceof WorldInk w) || w.close; }

        void block(double x,double y,double w,double h,double rear,double front,int metal,int edge) {
            if(ink instanceof WorldInk world) {
                if(world.close)world.mould.shoe(x,y,w,h,rear,front,metal,edge);
                else world.slab(x,y,w,h,rear,front,metal,metal);
            } else {
                var gui=(CabinetInk)ink;
                BenchMetal.pad(gui,skin,x,y,w,h,min(1.19,h*.15),
                        drive.tint(metal,x+w*.5,y+h*.5,front,0,0,1));
                stripe(x+1,y+.39,w-2,.82,front+.2,edge,true);
            }
        }

        void stripe(double x,double y,double w,double h,double z,int rgb,boolean glint) {
            if(w<=0 || h<=0)return;
            int pigment=drive.tint(rgb|0xff000000,x+w/2,y+h/2,z,0,glint?-.87:0,glint?.43:1);
            if(ink instanceof WorldInk world)world.solid(x,y,w,h,z,pigment,glint?world.print:world.light);
            else ink.tile(x,y,w,h,pigment);
        }

        void piston(double cx,double y,double r,double h,double z,int iron) {
            if(h<=0)return;
            double left=cx-r;
            stripe(left-.75,y,2*r+1.5,h,z-.26,0xff100c0a,false);
            stripe(left,y,r*2,h,z,shade(iron,1.31),false);
            if(!near())return;
            double look=ink instanceof WorldInk world?clamp(world.eyeX,-1.,1.):0;
            double shine=cx+r*(-.45+.26*look);
            stripe(shine-r*.36,y,.69*r,h,z+.11,shade(iron,1.88),false);
            stripe(shine-r*.12,y,.23*r,h,z+.18,0xffe9d5b2,true);
            stripe(cx+r*.51,y,.48*r,h,z+.13,shade(iron,.59),false);
        }
    }
}
