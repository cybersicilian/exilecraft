package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Static watch parts, rollers and windows. Liquid, status, labels, graduations and pointers are live layers. */
final class GaugeDies extends BenchDies {
    GaugeDies(RackSprite sprite) { super(sprite); }
    @Override void paint(RackSprite s) {
        switch (s) {
            case FASCIA -> {
                well(.3,.3,w-.6,h-.6,4.9,1.28,false);
                plate(2.4,2.4,w-4.8,h-4.8,3,rays(cx,cy,86,0x271810,0x1d110c,0x130c09,0x080604));
                rivets(7,7,w-7,h-7,5);
                path(.43,tint(BRASS,130),3,10,3,h-10);
            }
            case LABEL,NUMBER -> {
                well(.4,.42,w-.8,h-.84,3.22,1.02,false);
                path(.3,tint(0xffe4a6,144),6,1.3,w-7,1.3);
            }
            case HOT,COLD,CHECK,CROSS -> lamp(s);
            case RIM -> bezel(cx,cy,30,4.6,GILT,rays(cx,cy,27,0x28180f,0x1e120c,0x160e09,0x0d0907));
            case SWEEP -> {
                well(.8,.45,w-1.6,h-1,6,2.3,true);
                rivets(5.8,6.1,w-5.8,h-6.1,4);
                arc(cx,39.6,37,204,132,3.4,tint(BRONZE,132));
                arc(cx,39.6,37,204,132,.85,tint(GOLD,176));
            }
            case IVORY -> ivory();
            case WATCH -> watch();
            case PIN,FOIL -> {
                poly(INK,.2,cy,32,cy-2.55,32,cy+2.55);
                poly(v(.5,5,s==RackSprite.FOIL?RED:GILT),.75,cy,31.4,cy-2.25,31.4,cy+2.25);
                path(.6,FOIL,1.2,cy,29,cy-1.65);
            }
            case MARKER -> {
                poly(INK,0,0,9,0,4.5,8);
                poly(u(.35,8.25,0xaa2306,0xff5a1a,0xffdf7c,0xde3107),.45,.4,8.55,.4,4.5,7.23);
                path(.5,FOIL,.7,.58,8.3,.58);
            }
            case THERMAL -> thermal();
            case BULB -> knob(cx,cy,5.6,VERMILION);
            case CYLINDER,VITRINE -> tank(s==RackSprite.CYLINDER);
            case MENISCUS -> {
                oval(cx,3,18.15,2.6,tint(0xffffff,100));
                oval(cx,3,17.6,2.2,tint(0xfaffff,128));
                path(.44,0xffffff,1,3,8,4.4,20,5.2,31,4.3,36,3);
                for(int j=0;j<16;j++) dot(random.nextDouble(4,32),random.nextDouble(1.5,4),random.nextDouble(.1,.6),tint(0xffffff,187));
            }
            case TURBINE,HOSE -> {
                bar(.6,cy-7,w-1.2,14,1,COPPER_PIPE);
                for(int i:new int[]{1,18,75,92}) fitting(i,cy-10,7,20,COPPER_PIPE);
                if(s==RackSprite.TURBINE) {
                    plate(18,5,64,43,6,v(5,43,GILT));
                    rivets(23,10,77,43,4.8);
                    box(7,cy-4,86,8,v(cy-4,8,0x062928,0x6ce5d9,0x11756b,0x0a302d,0x088c85));
                    bezel(cx,cy,25.5,5.5,GILT,rays(cx,cy,23,0x06484a,0x094746,0x063337,0x1a0c08));
                    arc(cx,cy,18.8,192,104,.7,tint(0xeaffee,119));
                    arc(cx,cy,19,40,89,.45,tint(0x33ffe6,148));
                }
            }
            case IMPELLER -> {
                for(int j=0;j<7;j++) turn(cx,cy,j*360./7,()->{
                    var p=polygon(true,20,17,29,12.1,35,11.7,36,16.2,36,20,30,18.2,21,20.4);
                    stroke(p,.83,tint(0,210)); fill(p,v(12,9,GILT));
                    path(.4,FOIL,22,17,29.2,12.75,34.4,12.3);
                });
                pin(cx,cy,5.2);
            }
            case SPRING -> {
                bar(0,3,55,2,.5,IRON);
                for(int j=0;j<19;j++) {
                    double x=1+2.75*j;
                    var line=polygon(false,x,6,x-.25,2,x+.58,.9,x+1.93,1.2,x+2.53,4,x+2.64,7);
                    stroke(line,2.7,tint(0,205));
                    stroke(line,2.16,u(x-.7,3.8,GILT));
                    path(.49,FOIL,x+.5,1.6,x+1.68,1.8);
                }
            }
            case WEIGHT -> {
                post(cx-2.6,0,5.2,7,GILT); post(1,5,15,9,GILT);
                oval(cx,5.42,7.5,1.2,v(4.1,2.6,BRONZE,FOIL,BRASS));
                oval(cx,13.2,7.5,1.1,v(12.1,2.1,BRONZE,SHADOW));
            }
            case SOCKETS -> {
                well(1,1,w-2,h-2,3.5,1.6,false);
                for(int y:new int[]{2,h-7}) bar(2,y,w-4,5,2,GILT);
                rivets(4.7,4.7,w-4.7,h-4.7,5.4);
            }
            case AMBER_CELL,EMPTY_CELL -> cell(s==RackSprite.AMBER_CELL);
            case GEM,GEM_OFF -> crystal(s==RackSprite.GEM);
            case COUNTER -> {
                bar(1,17,94,11,1,GILT);
                well(6,1,84,45,6,4,true);
                well(9,5,78,32,3.5,1.8,false);
                rivets(11,5,85,40,4.8);
                for(int x:new int[]{5,87}) fitting(x,10,4,25,GILT);
                bar(24,37,48,6,1,IRON);
            }
            case REEL -> {
                plate(0,0,w,h,1,INK);
                box(.48,.53,w-.96,h-1.06,v(.4,h-1,0x090707,0x33261f,0x271d18,0x1d1512,0x100c0a,0x35271c,0x0a0807));
                for(double y:new double[]{2,h-2}) bolt(cx,y,1.9,false);
                path(.4,0x69503a,.56,5.1,w-.56,5.1);
                path(.46,0x735132,.56,h-5.1,w-.56,h-5.1);
            }
            case BULKHEAD -> {
                well(.6,.6,w-1.2,h-1.2,4,2.11,false);
                rivets(4.6,4.6,w-4.6,h-4.6,3.3);
                path(.55,0x714725,3.7,7,3.7,h-7);
            }
            case BELT -> {
                well(6,5,w-12,19,4,1.8,false);
                bar(2,2,w-4,6,2,IRON);
                bar(3,16,w-6,6,2,GILT);
                for(int j=0;j<18;j++) {
                    double x=4+j*4.7;
                    post(x,2,4.4,5.4,IRON);
                }
                bar(12,22,69,4,.7,IRON);
            }
            case STOPPER -> {
                post(4,10,13,32,GILT);
                stripe(5.5,11,10,29);
                bar(.7,38,19,7,1.7,GILT);
                bolt(4,41.5,4,true); bolt(16,41.5,4,true);
                bar(2.5,9,16,3,.6,GILT);
            }
            case RING -> {
                bezel(cx,cy,16.6,3.75,GILT,rays(cx,cy+2,17,0x142322,0x0c1513,INK));
                for(int j=0;j<8;j++) turn(cx,cy,j*45+22.5,()->bolt(cx+14.7,cy,2,false));
                arc(cx,cy,11.5,198,71,.95,tint(0xf4f8ce,111));
            }
            case PIPE_TEE -> {
                for(int x:new int[]{5,39,73}) post(x,2,6,12,GILT);
                bar(3,1,78,6,1.85,GILT);
                for(int x:new int[]{3,37,71}) fitting(x,0,10,8,GILT);
            }
            case RESERVOIR -> {
                bar(1,4,95,17,3,IRON);
                well(6,5,85,15,2.2,1.21,false);
                for(int x:new int[]{4,86}) fitting(x,2,7,21,GILT);
                border(3,27,91,11,2,1.1,GILT);
                plate(7,28.4,83,7.9,1,v(28.4,7.9,0xba7240,0xffda8d,0xf3c677,0xb2703b));
                for(int j=0;j<=40;j++) {
                    double x=10+77*j/40.;
                    path(j%5==0?.72:.4,0x47230b,x,36,x,j%5==0?30:33);
                }
                bolt(5.5,32.5,3,true); bolt(91.5,32.5,3,true);
            }
            case TICKET -> {
                border(.4,.5,w-.8,h-1,3,1.27,GILT);
                plate(2.1,2,w-4.2,h-4,1.62,v(1,13,0x854c27,0xf4d69b,0xe6bb80,0xf8ce94,0x995a2c));
                bolt(w-5,cy,2.7,true);
            }
            case TAPE -> tape();
            case SAW -> saw();
            case GEAR -> wheel(cx,cy,23.6,16,GILT);
            case CROWN -> pin(4,4,3.4);
            case SPRITE -> { glow(cx,cy,2.5,0xffffff,178); dot(cx,cy,.67,0xffffff); }
            default -> throw new AssertionError(s);
        }
    }

    private void lamp(RackSprite s) {
        int light=s==RackSprite.CHECK?0x63ec31:s==RackSprite.CROSS?0xff3112:s==RackSprite.HOT?0xffb212:0x41322a;
        bezel(cx,cy,7,1.8,GILT,rays(cx-1,cy-1,7,shift(light,32),light,shift(light,-80),INK));
        arc(cx,cy,4.42,206,96,.48,tint(FOIL,130));
        if (s==RackSprite.CROSS) {
            path(1.48,LIGHT,5,5,10,10);
            path(1.48,LIGHT,5,10,10,5);
        } else if (s==RackSprite.CHECK) path(1.52,LIGHT,4,7.6,6.5,10,10.8,5.28);
        else if (s==RackSprite.HOT) dot(cx,cy,2,FOIL);
        else dot(6,5,.64,tint(0xffffff,103));
    }
    private void ivory() {
        for(int j=0;j<3;j++) {
            double d=j==0?.52:j==1?1.76:2.57;
            var p=new Path2D.Double();
            p.moveTo(.3+d,10+.6*d);
            p.quadTo(44,-6+1.44*d,87.7-d,10+.6*d);
            p.lineTo(82.4-.8*d,35.8-d);
            p.quadTo(44,23.6-d,5.6+.8*d,35.8-d);
            p.closePath();
            if (j==0) { fill(p,v(1,h,GILT));stroke(p,.57,tint(LIGHT,129)); }
            else fill(p,j==1?tint(INK):v(2,33,0xbe8648,0xffe6b4,0xfad6a5,0xe7bc7e,0xaf6c31));
        }
    }
    private void watch() {
        turn(32,34,-39,()->bar(26,1,12,6,1.3,GILT));
        turn(32,34,40,()->{
            post(30,.4,4,10,GILT);
            arc(32,4,4.8,0,360,1.5,v(0,10,GILT));
        });
        post(29,1.4,6,8,GILT); bar(26,.3,12,4.7,1.2,GILT);
        for(int j=0;j<7;j++) path(.38,SHADOW,27+1.52*j,1,27+1.52*j,4);
        bezel(32,33.25,27.1,4,GILT,rays(29,29,28,0xffebbc,0xf7d4a1,0xe4b879,0xae7339));
        dial(32,33.25,22.3,-90,360,60,5,INK);
        bezel(32,45,6.2,1,NICKEL,tint(0xeecc9e));
        dial(32,45,5,0,360,12,3,INK);
    }
    private void thermal() {
        post(3,3,3,46,GILT);
        for(int j=0;j<27;j++) path(.42,0x5a300e,3,7+j*1.44,6,7+j*1.44-.3);
        for(int y:new int[]{4,27}) {
            bar(1,y,16,4.5,1.16,GILT);
            bolt(4.5,y+2.2,4.7,true);
        }
        well(11.5,.65,16,55,7.1,2.3,true);
        bezel(19.5,51,8.5,2.24,GILT,tint(0x260c08));
        post(15.13,3.85,8.74,48.8,new int[]{0x230909,0x743022,0xa35742,0x642319,0x380e09});
        box(16.5,6,1.04,40,tint(0xffedd3,91));
    }
    private void tank(boolean base) {
        if (base) {
            post(3,5,39,50,IRON);
            oval(cx,5.4,20,5.25,v(0,10,GILT));
            box(4.5,6,36,48,u(4.5,36,0x1c0e08,0x3f3527,0x211710,0x100908,0x3a2b20));
            return;
        }
        for(int x:new int[]{3,39}) post(x,5,3,49,GILT);
        for(double x:new double[]{8.4,12.1,34,37.22})
            box(x,8,x<10?2.85:.89,44,tint(0xffffff,x>30?51:67));
        for(int y:new int[]{5,52}) {
            bar(.4,y-1.5,44.2,5.8,1,GILT);
            post(1,y-1.7,43,5.7,GILT);
            path(.53,FOIL,2,y-1.1,43,y-1.1);
            path(.73,SHADOW,2,y+3.7,43,y+3.7);
            for(int x:new int[]{5,36}) fitting(x,y-2.55,4,7,GILT);
        }
    }
    private void cell(boolean on) {
        post(1.2,2,6.6,36,IRON);
        plate(1.9,5.5,5.2,29,2,on?v(6,28,0xffffff,0xfefefe,0xf4f4f4,0xfafafa):v(6,28,0x130b0a,0x44342b,0x1d130f,0x100907));
        if (on) {
            box(2.15,7,4.7,26,u(2.15,4.7,0x875f2d,0xffffff,0xfff7bc,0xffffff,0xa88448));
            for(int j=0;j<13;j++) dot(random.nextDouble(2.3,6.6),random.nextDouble(7,33),.32,tint(0xffffff,167));
        }
        for(int y:new int[]{2,34}) post(.64,y,7.72,4,GILT);
        box(2.31,7,.7,24,tint(0xffffff,85));
    }
    private void crystal(boolean on) {
        int light=on?0xffffff:0x705349;
        poly(u(.2,5.6,on?new int[]{0x914137,0xffffff,0xf79980,0xffddd2,0x982e24}:new int[]{0x21140f,0x593a35,0x392523,0x47312e,0x150d0d}),
                .31,44,.31,3,3,.3,5.69,3,5.69,44);
        path(.56,light,.42,3,3,.47,5.58,3,3,4.8,.42,3);
        path(.38,light,3,4.9,3,43);
        for(int j=0;j<10;j++) dot(random.nextDouble(1,5),random.nextDouble(5,43),.32,tint(light,170));
        post(.3,43,5.4,2.7,GILT);
    }
    private void tape() {
        well(4,4,90,45,6,2,true);
        bar(0,18,w,16,2,IRON);
        for(int j:new int[]{3,85}) fitting(j,15,10,22,GILT);
        for(int j:new int[]{1,43}) {
            bar(9,j,80,10,2,GILT);
            for(int x:new int[]{9,83}) fitting(x,j-.5,5,11,GILT);
        }
        box(15,4,68,44,v(4,44,0x855324,0xf0c681,0xffedbd,0xf6cf96,0xecc487,0x92511a));
        for(int j=0;j<17;j++) poly(0xe2b976,15+j*4,47,19+j*4,47,17+j*4,49.6);
        for(int j=0;j<3;j++) path(.4,tint(0x6a4316,76),16,19+11*j,82,19+11*j);
    }
    private void saw() {
        var p=new Path2D.Double();
        for(int j=0;j<16;j++) for(int i=0;i<3;i++) {
            double at=2*PI*(j+new double[]{.03,.47,.62}[i])/16;
            double r=i==0?28.6:i==1?23:24;
            double x=cx+r*cos(at),y=cy+r*sin(at);
            if(j==0 && i==0)p.moveTo(x,y);else p.lineTo(x,y);
        }
        p.closePath();
        stroke(p,1.22,tint(0,214));
        fill(p,line(8,9,40,53,0xffe3bc,0x57483e,0xb19a84,0x7b726b,0xc0aca0,0x54463d));
        stroke(p,.62,tint(0xffe4cf,188));
        for(int j=12;j<106;j++) arc(cx,cy,j*.21,random.nextDouble(360),random.nextDouble(75,180),.27,tint(j%2==0?0:0xffffff,random.nextInt(12,45)));
        bezel(cx,cy,8,3,GILT,tint(0x3e312b)); bolt(cx,cy,8,true);
    }
}
