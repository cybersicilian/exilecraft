package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;

/** The immovable parts of a fitting, in the same 100 by 60 coordinates as the gesture.
 * All faces stay below the switch's bearing. The raised station has its own casting. */
final class ControlSeat {
    private ControlSeat() {}

    static void fit(InstrumentCanvas ink,ConsoleSkin skin,Shape shape) {
        int iron=skin.casting(), brass=skin.trim();
        int steel=shade(iron,.83), lining=shade(iron,.29);
        switch(shape) {
            case RUN_HOLD -> {
                foot(ink,skin,7,21,86,18,4,steel);
                foot(ink,skin,19,1,46,57,7,shade(iron,1.11));
                bed(ink,22,3,40,53,lining);
                foot(ink,skin,73,3,24,54,6,steel);
                bed(ink,76,6,18,48,lining);
                boss(ink,12,30,6);
                boss(ink,85,30,5);
                for(int i=0;i<2;i++) {
                    double x=16+48*i;
                    band(ink,x,26,5,8,brass);
                }
            }
            case SELECTOR -> {
                // Lugs sit below the Roman legends and outside the spindle sweep.
                foot(ink,skin,7,27,86,20,5,steel);
                for(int i=0;i<2;i++)boss(ink,14+i*72,37,7);
                collar(ink,50,RotaryDrive.SELECTOR_Y,22.45,skin);
            }
            case FINE_TUNE,VALVE,CRANK,WINDER,KEY_SWITCH,ROCKER -> {
                foot(ink,skin,9,21,82,18,5,steel);
                for(int i=0;i<2;i++)boss(ink,15+70*i,30,6.2);
                if(shape==Shape.ROCKER)foot(ink,skin,21,1,58,57,6,iron);
                if(shape==Shape.FINE_TUNE || shape==Shape.WINDER)collar(ink,50,30,25,skin);
            }
            case FEED_RATE,LIMITS -> {
                boolean rate=shape==Shape.FEED_RATE;
                foot(ink,skin,1,rate?17:18,98,rate?34:25,5,steel);
                bed(ink,4,rate?20:20.5,92,rate?27:19,lining);
                if(rate)band(ink,14,16,73,1.2,brass);
                for(int i=0;i<2;i++)band(ink,11+72*i,rate?47:39.5,6,2,brass);
            }
            case SLIDE_GATE -> {
                foot(ink,skin,2,16,96,20,4,steel);
                bed(ink,70,18,24,14,lining);
                foot(ink,skin,11,35,58,23,3,iron);
            }
            case START,STOP,RESET -> {
                boolean stop=shape==Shape.STOP;
                foot(ink,skin,stop?9:3,stop?5:3,stop?82:94,54,6,iron);
                bed(ink,stop?12:6,stop?8:6,stop?76:88,48,lining);
            }
            case MIXTURE -> {
                for(int i=0;i<2;i++)foot(ink,skin,5,9+28*i,90,12,3,steel);
            }
            case THROTTLE,THUMBWHEELS -> {
                foot(ink,skin,4,10,92,40,7,iron);
                bed(ink,6,13,88,34,lining);
            }
            case PULL_CORD -> {
                foot(ink,skin,7,1,86,19,5,iron);
                foot(ink,skin,68,14,20,24,3,steel);
            }
            case PLUNGER -> foot(ink,skin,19,19,71,23,5,iron);
            // These cuts already carry their own wide mica, ceramic or key bed.
            case TOGGLE,KNIFE_SWITCH,REVERSER,JOG,MODE_BANK -> {}
        }
        if(ink instanceof WorldInk w)w.plane(3.2);
    }

    /** A bearing bridge supports the signed needle below the ivory arc.
     * Clear the numeric scale, the pointer sweep and the two spring anchors. */
    static void beam(InstrumentCanvas ink,ConsoleSkin skin,boolean load) {
        int metal=skin.casting();
        foot(ink,skin,3,load?16:12,94,22,5,shade(metal,.75));
        for(int i=0;i<2;i++)boss(ink,7.2+85.6*i,load?27:24,4.6);
        if(!load) {
            foot(ink,skin,16,26,68,25,5,shade(metal,.69));
            bed(ink,19,28,62,21,shade(metal,.3));
            foot(ink,skin,25,44,50,14,3,metal);
        }
        if(ink instanceof WorldInk w)w.plane(3.2);
    }

    static void indicator(InstrumentCanvas ink,ConsoleSkin skin) {
        foot(ink,skin,1,.5,98,57.5,6,shade(skin.casting(),.8));
        bed(ink,4,3,92,51,shade(skin.casting(),.24));
        for(int j=0;j<4;j++)band(ink,6,7+j*10.5,86,.89,shade(skin.trim(),.43));
    }

    private static void collar(InstrumentCanvas ink,double x,double y,double r,ConsoleSkin skin) {
        int metal=skin.casting(),gold=skin.trim();
        if(ink instanceof WorldInk w) {
            double z=2.77+skin.recess()*.39;
            w.mould.ring(x,y,r,r,2,.986,z-.43,shade(metal,.62));
            w.mould.ring(x,y,r*.986,r*.986,z-.43,.95,z,shade(metal,1.6));
            w.mould.ring(x,y,r*.937,r*.937,z,.95,z-.05,gold);
            w.mould.ring(x,y,r*.89,r*.89,z-.05,.94,2.67,0x1b1311);
        } else {
            ink.tint(RackSprite.RIM,x-r+.8,y-r+1.2,2*r,2*r,0x120b08,.75);
            ink.die(RackSprite.RIM,x-r,y-r,2*r,2*r);
            ink.tint(RackSprite.COLD,x-r*.897,y-r*.897,1.794*r,1.794*r,0x281b12,1);
        }
    }

    private static void foot(InstrumentCanvas ink,ConsoleSkin skin,double x,double y,
                             double w,double h,double corner,int metal) {
        if(ink instanceof CabinetInk gui)BenchMetal.pad(gui,skin,x,y,w,h,corner,metal);
        else if(ink instanceof WorldInk world) {
            double edge=2.37+.2*skin.recess();
            world.mould.shoe(x,y,w,h,1.6,edge,metal,shade(metal,1.53));
            world.mould.band(x,y,w,h,corner,edge+.01,.98,edge+.15,shade(metal,1.41));
        } else ink.tile(x,y,w,h,metal|0xff000000);
    }

    private static void bed(InstrumentCanvas ink,double x,double y,double w,double h,int dark) {
        if(ink instanceof WorldInk world) {
            world.mould.band(x,y,w,h,3,2.97,1.48,2.78,dark);
            world.solid(x+1.4,y+1.4,w-2.8,h-2.8,2.79,shade(dark,.59),world.light);
        } else {
            ink.tile(x,y,w,h,0xff0f0b0a);
            ink.tile(x+1.2,y+1.56,w-2.1,h-1.56,dark);
            ink.tile(x+.44,y+h-1,w-1.42,.97,shade(dark,2.5));
        }
    }

    private static void band(InstrumentCanvas ink,double x,double y,double w,double h,int trim) {
        if(ink instanceof WorldInk world)world.slab(x,y,w,h,2.6,2.95,shade(trim,.52),trim);
        else {
            ink.tile(x,y,w,h,shade(trim,.79));
            ink.tile(x,y,w,min(.94,h*.55),shade(trim,1.43));
        }
    }

    private static void boss(InstrumentCanvas ink,double x,double y,double d) {
        if(ink instanceof WorldInk w)w.plane(2.84);
        ink.die(InstrumentSprite.SCREW,x-d*.5,y-d*.5,d,d);
    }
}
