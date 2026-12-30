package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;

import java.awt.Paint;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

final class CabinetDies extends Alloy {
    CabinetDies(InstrumentSprite s) { super(s.width,s.height,s.name().hashCode()); }

    private CabinetDies() { super(528,330,183); }

    static BufferedImage cabinet() {
        var d=new CabinetDies();
        d.cast(4,1,520,326,4);
        d.plate(4,1,520,326,4,VOID);
        d.border(5,2,518,324,4,2,IRON);
        d.border(6,2.5,516,322.5,3.6,.75,GILT);
        d.plate(6.8,3.3,514.4,320.4,3,d.v(3,321,0x261811,INK,0x20150e,0x2a1a10,INK));
        d.stroke(d.cut(8,4.15,512,318.5,2.7),.5,d.tint(COPPER,123));
        d.plate(10,3,507,22,4,d.v(3,22,INK,0x241910,0x1e120c,VOID));
        d.path(.66,0x050200,8,25.55,521,25.55);
        d.path(.43,0x7d4b20,9,26.15,520,26.15);
        for(int x:new int[]{10,518}) for(int y:new int[]{7,322}) {
            d.dot(x,y+.65,5.23,0x110704);
            d.poly(d.u(x-5,10,COPPER,BRASS,COPPER),x-4.9,y,x,y-4.9,x+4.9,y,x,y+4.9);
            d.poly(d.v(y-4,8,GOLD,0x995319,0x52220c),x-4,y,x,y-4,x+4,y,x,y+4);
            d.poly(d.u(x-4,5,BRONZE,FOIL),x-4,y,x,y-4,x,y);
            d.path(.48,d.tint(FOIL,211),x,y-4,x,y+.15,x+2.7,y+.15);
            d.dot(x,y,.73,FOIL);
        }
        return d.finish();
    }

    BufferedImage draw(InstrumentSprite s) {
        switch(s) {
            case TITLE, ANNUNCIATOR, SCALE, BRIEF, LINEAR, TAG -> {
                well(.6,.55,w-1.2,h-1.45,min(5,h*.24),s==TITLE?2.65:1.73,true);
                if (s!=BRIEF) for (double x:new double[]{4.75,w-4.75}) bolt(x,h*.5-.4,s==TITLE?3.8:2.65,false);
                if(s==TITLE) for(double x:new double[]{7.7,w-7.7}) for(double y:new double[]{4.3,h-4.8}) bolt(x,y,1.7,false);
                if(s==ANNUNCIATOR) {
                    box(9,3,w-18,h-6,u(9,w-18,0x1c0b04,0x391603,0x281002,0x1c0a03));
                    path(.5,0x814215,9,h-3.2,w-9,h-3.2);
                }
            }
            case TAB, DOWN, MINUS, PLUS -> key(s);
            case BANK, BRIDGE, RACK, STRIP, LEDGER, CASE, MODEL, PACK, BELT -> {
                well(.14,.32,w-.35,h-.87,4.25,.98,false);
                if(s==BANK) {
                    path(1,SHADOW,4,77,w-4,77);
                    path(.55,BRONZE,6,76.5,w-6,76.5);
                }
                if(s==RACK) {
                    path(1.2,SHADOW,4,73,w-4,73);
                    path(.6,BRONZE,5,72.4,w-5,72.4);
                }
                for(int x:new int[]{6,w-6}) for(int y:new int[]{6,h-7}) {
                    if (s==BRIDGE || s==LEDGER || s==RACK && y==6 || s==PACK || s==BELT || s==BANK && y>6 && x>6) continue;
                    bolt(x,y,s==STRIP?4.4:5.3,false);
                }
            }
            case TILE, CHOSEN -> {
                plate(0,0,w,h,.9,v(0,h,0x876139,0x402717,0x3f2716,0x8a5c30));
                plate(.55,.55,w-1.1,h-1.1,.6,v(0,h,0x080503,0x1a100d,0x21140e,0x0f0906));
                if (s==CHOSEN) {
                    stroke(cut(.6,.6,w-1.2,h-1.2,1.7),.9,tint(0xffad03));
                    for(int i=0;i<2;i++) for(int j=0;j<2;j++) {
                        double x=i==1?w-1:1,y=j==1?h-1:1;
                        path(1.4,0xffda43,x,y+(1-j*2)*5,x,y,x+(1-i*2)*6,y);
                        glow(x,y,7,0xff8a00,153);
                    }
                }
            }
            case SOCKET,KEY_BASE -> {
                well(1,.7,w-2,h-2.2,4,1.75,true);
                if (s==SOCKET) for(double x:new double[]{5,w-5}) for(double y:new double[]{5,h-5.5}) bolt(x,y,3.5,false);
                else stroke(cut(4,4,w-8,h-9,3),1,tint(0x503628));
            }
            case EMPTY -> {
                for(int i=0;i<8;i++){
                    var keep=g.getTransform();g.rotate(i*PI/4,11,11);
                    plate(9.5,1.5,3,4,.5,0x48342a);
                    g.setTransform(keep);
                }
                dot(11,11,7.8,0x62442a);dot(11,11,7.2,0x3c2b21);dot(11,11,3.9,0x130c08);
            }
            case LOCK -> {
                arc(6.5,5,3,180,180,1.9,v(2,5,GOLD,BRONZE));
                path(2,BRASS,3.5,4.9,3.5,8);path(2,BRASS,9.5,4.9,9.5,8);
                plate(1,6,11,7,1,u(1,11,GILT));dot(6.5,9.1,1,SHADOW);box(6,10,1,1.65,SHADOW);
            }
            case SLIDE -> slide();
            case LEVER -> lever();
            case ARM -> {
                plate(.25,0,w-.5,h,1.6,u(0,w,GILT));plate(2,1,w-4,h-3,1,u(2,w-4,BRASS,COPPER,0xba7120));
                path(.42,GOLD,2,1,2,h-2,w-2,h-2,w-2,1);
            }
            case KNOB, NEEDLE_MARK -> knob(s);
            case CLIP -> {
                path(.78,GOLD,2,4,5,1.8,10,1.8); dot(2.8,3.4,1.81,v(2,2,FOIL,GOLD,BRONZE));
            }
            case READY, FAULT, OFF, IDLING, SIGNAL, DARK -> lamp(s);
            case PORCELAIN -> {
                oval(15,14,12.8,10.5,tint(0,177));oval(15,12.4,11.4,10.5,u(3,24,WHITE));
                oval(15,9.6,11.2,8.5,line(6,2,21,16,0xfff2d7,0xf6dcb8,0xd2a67b,0xab855c));
                arc(15,10,9,210,110,1,tint(LIGHT));
                oval(15,9,6.8,5.7,tint(0xffedcc));oval(15,8.75,6.7,5.35,u(8,13,GILT));oval(15,8.7,5,4,tint(VOID));
            }
            case THROW -> {
                dot(7,19,4,SHADOW);
                poly(u(1,12,GILT),2,5,12,5,10.3,20,8.5,22,5.5,22,3.7,20);
                dot(7,5.3,5.18,u(1,11,GILT));dot(7,4.5,4.6,v(0,9,FOIL,BRASS,COPPER));
                dot(6,2.65,1.8,tint(0xffeda1,140));dot(5.8,2.34,.9,LIGHT);
                path(.6,tint(GOLD,162),4,7,5.4,19);
            }
            case LOCATOR -> {
                well(.8,.7,27.4,27.4,3.8,2.1,true);
                glow(14.5,14.5,13,0xff7400,83);
                for(int i=0;i<4;i++) {
                    arc(14.5,14.5,6,90*i+12,66,1.08,tint(0xffce58));
                    g.rotate(PI/2,14.5,14.5);
                    path(.97,0xffed94,14.5,5.2,14.5,10);
                }
                dot(14.5,14.5,1.2,FOIL);
                path(.6,GOLD,12,14.5,17,14.5);path(.6,GOLD,14.5,12,14.5,17);
            }
            case DIAL -> dial();
            case POINTER -> {
                poly(tint(0,184),.25,4,45,1.75,46,6.8);
                poly(v(1,4,0xffeaad,0xe9a556,0x763508),.35,3,45,.93,45,5.1);
                path(.43,LIGHT,.3,3,44,1.2);
            }
            case HUB -> pin(7,7,6);
            case PAPER -> {
                well(.12,.52,w-.27,h-1.3,2,1.28,true);
                box(17,14,w-23,39,v(14,39,0x110906,0x1e130e,0x160c09));
                for(int i=0;i<=20;i++) path(.42,0x452a17,17+(w-23)*i/20.,14,17+(w-23)*i/20.,53);
                for(int i=0;i<=8;i++) path(.44,0x462914,17,14+i*4.875,w-6,14+i*4.875);
                path(.6,COPPER,17,14,17,53,w-6,53);path(.5,BRONZE,17,14,w-6,14);
                path(.58,COPPER,w/2.,56,w/2.,64);
            }
            case DRUM -> {
                plate(3,2,11,65,2,u(3,11,IRON));
                for(int y=7;y<65;y+=5) {
                    path(.35,tint(FOIL,117),3,y,14,y);
                    path(.66,tint(VOID,117),3,y+.5,14,y+.5);
                }
                for(int y:new int[]{2,61}) {
                    plate(.8,y,15.4,6.6,1.9,u(0,17,GILT));
                    path(.6,GOLD,2,y+.82,14,y+.82);
                    path(.76,0x4b2507,1.3,y+5.6,15.6,y+5.6);
                }
                oval(8.5,66.9,4.5,2.2,v(65,4,COPPER,GOLD,SHADOW));
            }
            case PEN -> {
                poly(v(2,6,GILT),0,5,7,2,16,2,16,8,7,8);poly(FOIL,0,5,5,3,5,7);pin(13,4.7,3.4);
            }
            case WIRE -> {
                beam(.5,6,21.5,6,6,GILT);for(int x:new int[]{1,16})plate(x,.5,5,11,1,v(.5,11,GILT));
            }
            case HALO -> glow(w*.5,h*.5,w*.5,0xff8c07,125);
            case SCREW -> bolt(4,3.73,6.3,true);
            case BOLT -> pin(6,5.6,5.3);
            default -> throw new IllegalArgumentException(s.name());
        }
        return finish();
    }

    private void key(InstrumentSprite s) {
        boolean big=s==TAB||s==DOWN;
        cast(.4,.6,w-.8,h-2,3);
        border(.55,.5,w-1.1,h-2,2.6,2.2,GILT);
        plate(1.35,1,w-2.7,h-3,2.45,v(1,h-4,0x6a3b20,0x26150e,0x100807));
        double top=s==DOWN?2:.65;
        plate(2.48,top,w-5,h-4.8,2.3,s==TAB?u(0,w,WHITE):u(0,w,GILT));
        plate(3.27,top+.66,w-6.54,h-6.4,1.7,s==TAB?v(1,h-6,0xf9dfba,0xd5ae7a,0xb88d5d):
                v(1,h-6,0x684325,0x432515,0x311e10));
        path(.5,s==TAB?0xfff2d2:GOLD,4.2,top+1.25,w-5,top+1.25);
        if(s==DOWN) {
            glow(w*.5,h-4,12,0xff7900,101);
            plate(9,h-4.4,w-18,2.5,.6,0xb75b02);
            plate(11,h-4,w-22,1.5,.4,0xffb804);
            box(13,h-4,w-26,.87,0xffeb5a);
        }
        if(!big) {
            int a=s==MINUS?1:-1;
            path(1,FOIL,9+2*a,3,9-1*a,5.5,9+2*a,8);
        }
    }
    private void slide() {
        plate(1.7,1,34,70,3,0x100804);
        for(double x:new double[]{2,28}) {
            plate(x,2.5,8,67,1.7,u(x,8,GILT));
            plate(x+1,4,5,62,.65,u(x+1,5,0x261609,0x7c4616,0x291405));
            box(x+2.3,4,.5,61,0xf6b754);
        }
        plate(10,4,18,62,1.5,u(10,18,0x3f1b08,0x1e0e04,0x753911));
        plate(11.65,4.4,14.7,60.7,1.3,0x9b602a);
        plate(12.3,5,13.4,59.5,.65,0x110a06);
        for(int y:new int[]{3,66}) {
            beam(3,y,35,y,5,GILT);
            for(int x:new int[]{4,34}) plate(x-1.8,y-3.7,3.6,7,1,u(x-1.8,3.6,GILT));
        }
    }
    private void lever() {
        cast(2,1,45,17,3);
        plate(1,2,47,16,3,u(1,47,IRON));
        plate(2,2,45,14,2.8,v(2,14,GILT));
        for(int x:new int[]{5,40}) {
            plate(x,.9,4,17,1.2,v(.9,17,GILT));
            box(x+.4,3,.56,6,FOIL);
        }
        plate(7,1,35,17,1.6,v(1,17,RED));
        for(int y:new int[]{4,7,11,14}){
            path(.65,tint(0x411509,190),8,y,41,y);path(.5,tint(0xff9855,y<9?207:99),8,y+.66,41,y+.66);
        }
        for(int x:new int[]{8,40}) path(.6,tint(SHADOW,156),x,1.5,x,17.5);
        path(.6,tint(LIGHT,195),9,3.2,31,3.2);
    }
    private void knob(InstrumentSprite s) {
        double x=17.5,y=16.8;
        if(s==NEEDLE_MARK) {
            path(2.6,tint(0,165),x+6,y+.6,x+12,y+.6);
            path(2.2,0xffe698,x+6,y,x+12,y); return;
        }
        dot(x,18.8,16.1,tint(0,206));
        dot(x,y,15.8,line(6,3,25,27,0xa68f7d,0x413434,0x100a09));
        for(int i=0;i<18;i++) {
            g.rotate(PI/9,x,y);
            plate(x-2.1,y-15.5,4.2,5.5,.65,v(y-15.5,5.5,i<6||i>13?IRON:new int[]{0x332625,0x19100d}));
        }
        dot(x,y,12.4,line(8,7,24,25,0x110b08,0x49332a,0x080606));
        dot(x,y,11.5,line(7,7,23,24,0xd5b796,0x867065,0x4d3b30,0x110b0a));
        dot(x+.3,y+.5,10.6,line(10,7,20,26,0x3f302b,0x342624,0x1a110d));
        arc(x,y,11.35,197,69,.6,tint(0xffedd5));
    }
    private void lamp(InstrumentSprite s) {
        boolean small=s==SIGNAL||s==DARK, lit=s!=OFF&&s!=DARK;
        int edge= switch (s) {case READY->0x315700;case FAULT->0x810704;case IDLING,SIGNAL->0x9c4304;default->0x33241a;};
        int bulb=switch(s){case READY->0xabf612;case FAULT->0xff1b08;case SIGNAL,IDLING->0xffb200;default->0x523322;};
        double x=w*.5,y=h*.48,r=w*.436;
        dot(x,y+1,r+.4,tint(0,199));
        dot(x,y,r,v(y-r,r*2,shift(edge,52),edge,0x1a0f08,edge));
        dot(x,y,r*.84,0x210b00);
        dot(x,y,r*.75,v(y-r,r*2,shift(edge,62),edge,0x210a02));
        if (lit) glow(x,y,r*1.14,bulb,148);
        arc(x,y,r*.71,190,96,.55,tint(lit?shift(bulb,50):0x88634c));
        if(s==FAULT){
            glow(x,y,r*.68,bulb,219);poly(LIGHT,x-1.3,y-5.4,x+1.3,y-5.4,x+.7,y+1.8,x-.7,y+1.8);
            box(x-1,y+3.24,2,2.02,LIGHT);
        } else if(s==READY){
            glow(x,y,r*.66,bulb,228);poly(0xe5ff49,x-2.45,y-5,x+5,y,x-2.45,y+5);
        } else if(!small) {
            for(double a:new double[]{-3.1,.7}) box(x+a,y-3.5,2.35,7,s==OFF?0xcdb083:FOIL);
        } else if(lit) { dot(x,y,3.7,0xffb500);dot(x-.36,y-.36,2.37,0xffe53b);dot(x-1,y-1.1,1,LIGHT); }
    }
    private void dial() {
        double r=51.6;
        dot(53,53.8,52,tint(0,187));
        for(int i=0;i<11;i++) {
            var a=line(12,7,87,92,i%2==0?GILT:new int[]{0xffd380,0xca9448,0xffd581,0x90511f,0xda9337,0x41200b});
            dot(53,52.3,r-i*.49,a);
        }
        arc(53,52.3,50.6,213,86,.66,tint(FOIL));arc(53,52.3,48.4,178,52,.62,tint(FOIL));
        dot(53,52.3,46.35,0x090604);
        dot(53,52.3,44.9,v(7,90,0x140d0a,0x241711,0x180f0b,0x160f0b));
        arc(53,52.3,44.4,181,179,.7,tint(0x794722,79));
        for(int i=0;i<=40;i++){
            double a=154+i*5.8,t=toRadians(a);
            double x=cos(t),y=sin(t),r2=i%10==0?38:i%2==0?40.2:41.3;
            path(i%10==0?1.52:i%2==0?1.03:.61,i%2==0?FOIL:0xcc9959,53+44.5*x,52.3+44.5*y,53+r2*x,52.3+r2*y);
        }
        for(int i=0;i<4;i++) bolt(i%2==0?9:97,i<2?9:95,6.8,true);
    }
}
