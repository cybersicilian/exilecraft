package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Parts common to different workshops. Machines arrange these in their own resource definitions. */
final class ProcessDies extends Alloy {
    ProcessDies(InstrumentSprite s) { super(s.width,s.height,s.name().hashCode()); }

    BufferedImage draw(InstrumentSprite s) {
        switch (s) {
            case PISTON -> {
                beam(1,11,w-1,11,15,IRON);beam(9,11,43,11,12,GILT);
                for(int x:new int[]{2,6,40,44}) plate(x,1,4,19,1,v(1,19,x%4==0?GILT:IRON));
                for(int x=13;x<=35;x+=5)path(.75,SHADOW,x,5,x+3.3,17);
            }
            case PLATEN -> {
                border(2,2,78,19,3,3,IRON);plate(3,5,76,13,2,v(5,13,0x8a7162,0x443b36,0x352820,0x211713));
                for(int x:new int[]{7,69})plate(x,3,6,16,1,u(x,6,GILT));
                for(int x=17;x<67;x+=7)poly(v(5,13,0xe7a944,0x854512),x,6,x+3,6,x,17,x-3,17);
                beam(5,20,77,20,5,IRON);
                for(int x:new int[]{9,72})bolt(x,10,4,true);
            }
            case AXLE,REED -> plate(.38,.13,w-.76,h-.3,.95,u(.3,w-.6,s==AXLE?IRON:WOOD));
            case SPROCKET, FAN, WHEEL, ROLLER, LENS -> rotor(s);
            case GLOBE, VIAL -> {
                double rx=w*.45,ry=h*.41;
                oval(w*.5,h*.5,rx,ry,u(0,w,0xaccacb,0x244040,0x142020,0x60807f));
                oval(w*.5,h*.5,rx*.91,ry*.95,v(4,h-8,0x1a1615,0x171412,0x101111,0x1e302d));
                for(int y:new int[]{3,h-10})plate(2,y,w-4,8,1.9,u(2,w-4,GILT));
                for(int x:new int[]{1,w-6}) plate(x,7,5,h-14,1,u(x,5,IRON));
                oval(w*.31,h*.26,w*.063,h*.06,tint(0xe3ffff,103));
                oval(w*.235,h*.32,w*.027,h*.077,tint(0xe3ffff,60));
                for(int y=14;y<h-13;y+=5)path(.6,0xa5bcb9,w*.7,y,w*.8,y);
            }
            case COIL -> {
                plate(4,1,w-8,h-2,3,u(4,w-8,IRON));
                for(int y=6;y<h-7;y+=6) {
                    beam(2,y+3,w-2,y-2,5.9,new int[]{0x55260c,0x993d15,0xffbf78,0xcc6222,0x441e11});
                    path(.51,0x7d3815,6,y+4,6,y);path(.65,0xffbe86,11,y,11,y-3);
                }
                for(int y:new int[]{1,h-8}) plate(.7,y,w-1.4,7,1.6,u(.7,w-1.4,GILT));
            }
            case RAKE -> {
                for(int x=5;x<70;x+=6)plate(x,4,3,12,1,u(x,3,IRON));
                wood(1,1,70,6,true);bolt(6,3.5,3,false);bolt(65,3.5,3,false);
            }
            case GATE -> {
                for(int x=1;x<w;x+=8)wood(x,1,8,h-2,false);
                for(int y:new int[]{5,h-10}) {
                    beam(.2,y,w-.5,y,5,IRON);
                    for(int x:new int[]{4,w-4})bolt(x,y,3,false);
                }
                pin(w*.5,h*.5,4);
            }
            case BELLOWS -> {
                for(int y=4;y<35;y+=5)plate(5,y,48,6,2.1,v(y,6,0x5e2914,0xbd6937,0x7e3519,0x491e0b,0x201008));
                for(int y:new int[]{1,31}) {wood(1,y,w-2,7,true);bolt(4,y+3,3,true);bolt(54,y+3,3,true);}
                for(int x:new int[]{10,w-15}) plate(x,.5,5,h-1,1,u(x,5,IRON));
            }
            case BLADE -> {
                poly(v(1,11,0x28211d,0x99847b,0x4c4846,0xcdc3b7),2,1,59,1,61,9,58,11,4,11,0,9);
                for(int x=3;x<58;x+=5)poly(v(10,5,0xbbafa6,0x4a4643),x,10,x+5,10,x,15);
                bolt(4,5,4.5,false);bolt(56,5,4.5,false);
            }
            case ANVIL -> {
                poly(v(3,24,IRON),4,4,79,4,75,10,58,13,54,22,68,24,68,28,15,28,15,24,26,21,23,13,10,12);
                plate(2,.55,78,7,1.3,v(.55,7,0xe9d7c2,0x705a4b,0x2c211e));beam(16,25,66,25,5,GILT);
                for(int x:new int[]{24,54})plate(x,9,5,13,1,u(x,5,IRON));
            }
            case HEAT -> {
                plate(.3,.55,w-.6,h-1,2.4,v(0,h,0x441a06,0xd45205,0xffd34c,0xff7200,0x440f03));
                for(int x=3;x<45;x+=4)box(x,2,random.nextDouble(.6,1.8),12,tint(0x9a2900,103));
                glow(w*.5,h*.5,10,0xfe8700,178);
            }
            case ARC -> {
                double last=9;
                for(int x=0;x<85;x+=6){
                    double y=x>=78?9:random.nextDouble(2,16);
                    path(4,tint(0x77dbff,44),x,last,x+6,y);
                    path(1.7,0x70c3eb,x,last,x+6,y);
                    path(.69,0xe9feff,x,last,x+6,y);
                    last=y;
                }
            }
            case GEM -> {
                poly(u(1,11,0x00343a,0x157a81,0x7aede6,0x139091,0x164448),1,6,7,.3,12,5,11,13,5,17.5,1,13);
                poly(0x91e9ca,1,6,7,.3,12,5,5,7);path(.6,0xd6ffff,7,1,5.6,7,5.4,15);
            }
            case SPARK -> {
                glow(4.5,4.5,4.4,0xffa107,204);
                poly(0xffc11f,4.5,.2,5.1,4,8.7,4.7,5,5,4.5,8.8,3.9,5,1,4.6,4,4);dot(4.5,4.5,1.1,LIGHT);
            }
            case TOOTH -> {
                poly(u(.75,13,IRON),1,1,14,1,13,13,5,22,1,17);
                path(.6,0xb5a191,12,2,12,12,5,21);plate(.33,2,14,4,.95,v(2,4,GILT));
            }
            case RUNNER -> {
                wood(1,9,39,20,true);
                for(int x:new int[]{4,30}) {
                    plate(x,4,6,26,1.25,u(x,6,IRON));pin(x+3,24,2.2);pin(x+3,7,4.45);
                }
                beam(1,14,40,14,4,GILT);
                plate(13,16,15,13,1.2,u(13,15,GILT));bolt(20.5,21,6,true);
            }
            case BELTING -> {
                plate(1,1,w-2,h-2,7,v(0,h,0x34231b,0x68574d,0x312520,0x463834,0x211514));
                for(int x=6;x<w-9;x+=7){
                    plate(x,2.2,6.5,16,1.2,v(2.2,16,IRON));dot(x+3,10,1.25,0x180e08);
                }
            }
            case VALVE -> {
                beam(.5,26,38.5,26,13,GILT);
                plate(14,8,11,25,2,u(14,11,IRON));
                plate(9,18,21,17,2,u(9,21,GILT));
                plate(4,2,31,7,1.5,v(2,7,RED));pin(19.5,5,4.4);
            }
            case WINDING -> {
                plate(3,4,39,27,4,v(4,27,WOOD));
                for(int x=8;x<39;x+=2) path(1.53,v(5,25,0x88481a,0xffd36e,0x8b6132,0x563517),x,5,x+1,30);
                for(int x:new int[]{3,37}) plate(x,.5,5.7,34,1.4,v(.5,34,GILT));
            }
            case BOOK -> {
                well(.3,.3,w-.6,h-.6,4,1.85,true);
                for(int x:new int[]{3,w-14})for(int y:new int[]{3,h-9})
                    plate(x,y,10,6,1,v(y,6,GILT));
                beam(15,7,125,7,2.4,IRON);
                beam(15,h-7,125,h-7,2.4,IRON);
            }
            case NET -> {
                for(int i=4;i<79;i+=5)path(.78,0xbb9354,i,1,13+i*.69,34);
                for(int i=1;i<34;i+=4)path(.66,0xb7a079,i*.32+4,i,w-i*.33-5,i);
                wood(1,.6,w-2,6,true);wood(11,31,w-22,5,true);
                brace(5,4,13,33,4);brace(w-5,4,w-13,33,4);
            }
            case WICK -> {
                plate(2,14,16,25,1,u(2,16,WHITE));plate(.8,34,18,5,1,v(34,5,GILT));
                glow(9,9,9,0xff7500,169);poly(v(2,14,0xffb900,0xff6200,0xffef7a),11,.5,15,10,11,15,7,14,5,9);
            }
            default -> throw new IllegalArgumentException(s.name());
        }
        return finish();
    }

    private void rotor(InstrumentSprite s) {
        g.translate(w*.5,h*.5);g.scale(w/60.,h/60.);
        if(s==WHEEL || s==FAN) {
            if(s==WHEEL) {
                arc(0,0,24,0,360,7,v(-24,48,WOOD));
                arc(0,0,26.5,0,360,1.5,v(-26,52,GILT));
            }
            for(int i=0;i<8;i++){
                if(s==WHEEL) {
                    beam(3,0,27,0,4,WOOD);bolt(24,0,4,false);
                } else {
                    poly(line(12,-9,18,6,IRON),3,0,19,-12,26,-10,29,-1,28,4,23,5,6,2);
                    path(.57,0xd5b8a5,7,-2,19,-12,26,-10,28,-5);
                }
                g.rotate(PI/4);
            }
        } else if(s==LENS) {
            dot(0,0,29,line(-19,-19,20,20,GILT));
            dot(0,0,24,0x0c181a);dot(0,0,22,line(-13,-16,16,16,0xb2fff8,0x287a91,0x184161,0x142034,0x172a50));
            arc(0,0,18,205,54,2.5,tint(0xe2ffff,161));dot(10,12,2,0x669fb3);
            return;
        } else {
            boolean gear=s==SPROCKET;
            int[] m=gear?GILT:IRON;
            int count=gear?14:10;
            for(int i=0;i<count;i++){
                plate(-3,-29,6,10,.8,u(-3,6,m));g.rotate(PI*2/count);
            }
            dot(0,0,24.4,line(-16,-17,17,17,m));dot(0,0,21,line(15,16,-16,-12,m));
            dot(0,0,18,line(18,18,-18,-18,IRON));
            for(int i=0;i<6;i++) {
                dot(13.5,0,3.6,VOID);arc(13.5,0,3.7,0,146,.65,tint(BRASS));g.rotate(PI/3);
            }
        }
        pin(0,0,9.2);bolt(0,0,9,true);
    }
}
