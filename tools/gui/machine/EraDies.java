package com.cybersicilian.exile_core.ui.client.machine;

import java.awt.AlphaComposite;
import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.Alloy.*;
import static com.cybersicilian.exile_core.ui.client.machine.BenchDies.*;

/**
 * Alternate physical builds of a fitting, cut on the same jig as the Mill original.
 * Contact points, lens apertures, moving silhouettes and the masks for danger colours stay put.
 */
enum EraDies {
    HEARTH("hearth",0x120b08,0x673515,0xb07138,0xffd984),
    MILL("fittings",0x150c06,0x904f19,0xe9b653,0xffe5a2),
    FOUNDRY("foundry",0x101011,0x514c49,0xa9b1b4,0xffb95e),
    STAR("star",0x10111a,0x71655c,0xf5e6cc,0x8ff5ed);

    final String asset;
    private final int deep,middle,light,edge;
    EraDies(String asset,int deep,int middle,int light,int edge) {
        this.asset=asset;this.deep=deep;this.middle=middle;this.light=light;this.edge=edge;
    }

    void forge(BenchDies d,RackSprite s) {
        d.paint(s);
        if (this==MILL) return;
        // Preserve the transparent stamp and all semantic enamel, ink, oil, paper and glass.
        switch(s) {
            case CROSS, CHECK, HOT, COLD, GEM, GEM_OFF, SPRITE, MARKER, BULB, MENISCUS, TICKET,
                    VITRINE, REEL, TAPE, AMBER_CELL, IVORY_KNOB, PIN, FOIL, IVORY, BLUE, DANGER -> { return; }
            default -> metal(d);
        }
        var original=d.g.getComposite();
        d.g.setComposite(AlphaComposite.SrcAtop);
        switch (s) {
            case FASCIA -> housing(d);
            case LABEL,NUMBER -> plaque(d);
            case LEVER,HANDLE,PLUNGER,CRANK -> handle(d);
            case EBONY -> {
                handle(d);
                for (int x:new int[]{10,42}) {
                    d.fitting(x-3.25,.8,6.5,11.4,this==HEARTH?IRON:NICKEL);
                    d.bolt(x,6.5,3.8,true);
                }
            }
            case GATE -> {
                // Preserve the two runners, the slender connecting rod and its outboard knob.
                d.plate(10,4,20,7,1.2,d.v(4,7,deep,middle,deep));
                for(int i=0;i<4;i++) d.path(.84,d.tint(edge,193),14+4*i,5.7,14+4*i,9.3);
            }
            case RIM, WATCH, KEYWAY, ENAMEL, TRIM, KNOB, FINE, RING, WHEEL, FLYWHEEL -> rim(d);
            case WHITE_BASE, MICA, KEYBED, PUMP, SOCKETS, TRACK, RAIL, TOOTHED,
                    RESERVOIR, THERMAL, CYLINDER, TURBINE, HOPPER, COUNTER, BELT, ROCKER,
                    DIGITS, BULKHEAD, WIND, CONTACT, GUARD, SLIDE, PADDLE -> corners(d);
            case START, STOP, RESET, BALL -> contour(d);
            case THUMB, LOW, HIGH, BRONZE, WEIGHT, PAWL, FADER, STOPPER -> grip(d);
            default -> {}
        }
        d.g.setComposite(original);
    }

    private void metal(BenchDies d) {
        var tile=d.tile;
        for(int y=0;y<tile.getHeight();y++) for(int x=0;x<tile.getWidth();x++) {
            int c=tile.getRGB(x,y),alpha=c>>>24;
            if (alpha<12) continue;
            int r=c>>16&255,g=c>>8&255,b=c&255;
            // A warm metal carries a lot more red than blue. Do not plate red enamel or fluid.
            if (g<r*.44 || b>r+3 || g>r+3 || g+3<b) continue;
            double value=(.47*r+.39*g+.14*b)/255.;
            double t=clamp(value,0,1);
            double grain=sin(y*.91+.33*sin(x*.08))+sin(y*2.81);
            if (this==FOUNDRY) t+=.009*grain;
            if (this==HEARTH) t+=.021*sin(y*.56+1.56*sin(x*.056)+.15*sin(.14*x));
            if (this==STAR) t+=.047*pow(sin(x*.03+y*.019),8);
            int dye=t<.42?mix(deep,middle,t/.42):t<.76?mix(middle,light,(t-.42)/.34):
                    mix(light,this==STAR?0xfffaf1:this==HEARTH?0xffeabb:0xfff6e1,(t-.76)/.24);
            double strength=this==HEARTH?.84:this==STAR?.96:.91;
            if (value<.16) strength*=.62;
            tile.setRGB(x,y,(c&0xff000000)|mix(c,dye,strength));
        }
    }
    private static int mix(int a,int b,double amount) {
        double t=clamp(amount,0,1);
        int r=0;
        for (int i=0;i<=16;i+=8) r|=(int)round((a>>i&255)*(1-t)+(b>>i&255)*t)<<i;
        return r;
    }

    private void housing(BenchDies d) {
        double w=d.w,h=d.h;
        if (this==HEARTH) {
            var clip=d.g.getClip();
            d.g.clip(d.cut(2.7,2.7,w-5.4,h-5.4,3.5));
            d.wood(2,1,w-4,h-2,true);
            d.box(1,1,w-2,h-2,d.tint(0x0e0804,175));
            for(double y:new double[]{32.1,63.9}) {
                d.path(1,0x100702,0,y,w,y);
                d.path(.51,d.tint(0xfba25a,42),0,y+.79,w,y+.79);
            }
            d.g.setClip(clip);
            for (double x:new double[]{5.6,w-5.6}) {
                d.post(x-2.9,4,5.8,h-8,IRON);
                for (double y:new double[]{8,h-8}) d.bolt(x,y,4.4,true);
                for (int i=-2;i<=2;i++) {
                    double y=h*.5+3.7*i;
                    d.path(2.6,0x321404,x-2.7,y+1.1,x+2.7,y-1.1);
                    d.path(1.3,0xa37248,x-2.7,y+.72,x+2.7,y-1.39);
                    d.path(.49,0xf8bc76,x-2.7,y+.16,x+2.7,y-1.96);
                }
            }
        } else if (this==FOUNDRY) {
            d.plate(2.5,2.6,w-5,h-5.2,4.5,d.rays(d.cx,d.cy,80,0x29282b,0x1a1817,0x161112,0x090807));
            for(int j=0;j<94;j++) {
                double x=d.random.nextDouble(6,w-26),y=d.random.nextDouble(4,h-4);
                d.path(.35,d.tint(0xefe7cf,14),x,y,x+d.random.nextDouble(2,21),y);
            }
            for(double x:new double[]{3.7,w-7.3}) {
                d.post(x,8,3.6,h-16,IRON);
                for (double y:new double[]{8,h-8}) {
                    d.plate(x-1.1,y-4.3,8.2,8.6,1.7,d.u(x,6,NICKEL));
                    d.bolt(x+2.9,y,4.55,true);
                }
                for(int i=-3;i<=3;i++) {
                    double y=d.cy+i*3.22;
                    d.path(1.58,0x0d0908,x,y+1,x+3.45,y-1);
                    d.path(.75,0xd7802c,x,y+1.3,x+3.45,y-.7);
                }
            }
        } else {
            d.plate(1.3,1.2,w-2.6,h-2.4,6.1,d.v(0,h,0xffedd2,0x958676,0x68554b,0xcbbaa0,0x4a3833));
            d.plate(4,3,w-8,h-6,6,d.rays(d.cx,d.cy,78,0x302535,0x191822,0x121019,0x0c0a12));
            for (int dir:new int[]{-1,1}) {
                double x=dir<0?7:w-7;
                for(double y:new double[]{9,h-9}) {
                    d.dot(x,y,2.85,0x4f3935);
                    d.dot(x,y,2.05,0xfff3de);
                    d.dot(x,y,.99,0x55443f);
                }
                for(int i=0;i<2;i++) {
                    double y=16+i*4;
                    d.path(.62,d.tint(edge,175),x,y,x,d.cy-19+i*6,x-dir*(3+i*2),d.cy-15+i*6,
                            x-dir*(3+i*2),d.cy+10+i*3,x,d.cy+17+i*3,x,h-y);
                    d.dot(x-dir*(3+i*2),d.cy-15+i*6,1.05,edge);
                }
            }
        }
    }

    private void plaque(BenchDies d) {
        double y=d.cy;
        for (double x:new double[]{3,d.w-3.}) {
            if (this==STAR) {
                d.dot(x,y,1.35,0x18272c);
                d.dot(x,y,.8,edge);
            } else if (this==HEARTH) d.bolt(x,y,2,true);
            else d.box(x-.44,y-2,.92,4,edge);
        }
    }

    private void handle(BenchDies d) {
        double w=d.w,h=d.h;
        if (this==HEARTH) {
            d.bar(.35,.91,w-.7,h-1.82,2.1,WOOD);
            for(double x:new double[]{1.2,w-5.4}) d.fitting(x,.2,4.2,h-.4,IRON);
            for(double x=6.2;x<w-7;x+=3.58) {
                d.path(2.57,d.v(0,h,0x2c1208,0xa05b36,0x653119,0x241107),x,1.12,x+2.7,h-1.12);
                d.path(.61,d.tint(0xffc27e,154),x-.9,1.1,x+1.87,h-1.1);
                d.path(.82,d.tint(0xffdcab,110),x,d.cy-2,x+2.7,d.cy-2.5);
            }
        } else if (this==FOUNDRY) {
            d.bar(.35,.62,w-.7,h-1.24,1.6,BLACK);
            d.fitting(1,.7,3.5,h-1.4,NICKEL);
            d.fitting(w-4.5,.7,3.5,h-1.4,NICKEL);
            for(double x=5.4;x<w-6;x+=3.25) {
                d.path(1.32,d.v(0,h,BLACK),x,1.42,x,h-1.42);
                d.path(.52,0x9f8a78,x+.52,2,x+.52,h*.42);
            }
            d.bar(w*.38,h*.29,w*.24,h*.39,.78,HONEY);
        } else {
            d.bar(.55,.6,w-1.1,h-1.2,3,WHITE);
            for (double x:new double[]{w*.17,w*.83}) d.post(x-1.8,.8,3.6,h-1.6,BLACK);
            d.plate(w*.29,h*.33,w*.42,h*.34,1.36,0x291c20);
            d.box(w*.33,h*.43,w*.34,h*.09,edge);
        }
    }

    private void rim(BenchDies d) {
        double r=min(d.cx,d.cy)-2.6;
        if (this==HEARTH) {
            d.arc(d.cx,d.cy,r,0,360,2,d.tint(0x391b0b));
            for (int i=0;i<24;i++) d.arc(d.cx,d.cy,r,i*15,10,1.22,d.tint(0xd7944e));
            d.studs(d.cx,d.cy,r,6,IRON);
        } else if (this==FOUNDRY) {
            d.arc(d.cx,d.cy,r-.42,0,360,1.6,d.tint(0x211e1b));
            d.studs(d.cx,d.cy,r,10,NICKEL);
            for(int i=0;i<4;i++) d.arc(d.cx,d.cy,r+1,i*90,12,1.12,d.tint(0xffb04c));
        } else {
            for(int i=0;i<4;i++) {
                d.arc(d.cx,d.cy,r-.7,90*i+7,76,.88,d.tint(edge));
                d.arc(d.cx,d.cy,r+.4,90*i+2,17,1,d.tint(0xfff8d4));
            }
        }
    }

    private void corners(BenchDies d) {
        double w=d.w,h=d.h;
        for (int a:new int[]{1,-1}) for(int b:new int[]{1,-1}) {
            double x=a>0?2:w-2,y=b>0?2:h-2;
            if (this==HEARTH) {
                d.path(1.4,0x312019,x,y+b*4,x+a*4,y);
                d.dot(x+a*1.76,y+b*1.74,.62,0xd59855);
            } else if (this==FOUNDRY) {
                d.path(.97,0x181311,x,y+b*5,x,y,x+a*6,y);
                d.bolt(x+a*1.9,y+b*1.86,2.41,true);
            } else d.path(.8,edge,x,y+b*6,x,y+b*3,x+a*3,y,x+a*7,y);
        }
    }

    private void contour(BenchDies d) {
        double r=min(d.cx,d.cy)-2.6;
        if (this==HEARTH) d.studs(d.cx,d.cy,r,5,IRON);
        else if (this==FOUNDRY) d.studs(d.cx,d.cy,r,12,NICKEL);
        else for(int i=0;i<4;i++)d.arc(d.cx,d.cy,r,12+90*i,66,.78,d.tint(edge));
    }
    private void grip(BenchDies d) {
        for (int i=-1;i<=1;i++) {
            double x=d.cx+i*2.5;
            d.path(1.3,deep,x,d.cy-2.5,x,d.cy+2.5);
            d.path(.62,edge,x+.5,d.cy-2,x+.5,d.cy+2);
        }
    }
}
