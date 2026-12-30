package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import java.awt.image.BufferedImage;

/** Mechanisms and consumables that need their own silhouette even on a pocket-sized dial. */
final class TradeDies extends Alloy {
    TradeDies(InstrumentSprite cut) { super(cut.width,cut.height,cut.name().hashCode()); }

    BufferedImage draw(InstrumentSprite cut) {
        switch(cut) {
            case SAIL -> sail();
            case LOUVRE -> {
                plate(1,1,w-2,h-2,2,v(1,h-2,IRON));
                plate(3,1,w-6,h-4,1,line(4,1,9,h,0xbaede1,0x698d8b,0x2a4442,0x244844));
                for (int x=6;x<w-7;x+=16) {
                    path(1.3,tint(0xdcfff1,130),x+3,2,x,h-4);
                    beam(x+7,1,x+7,h-3,2.4,GILT);
                }
                beam(3,h-3,w-3,h-3,2.2,WOOD);
                pin(3,h*.5,2.4);pin(w-3,h*.5,2.4);
            }
            case CANOPY -> {
                wood(0,h-7,w,7,true);
                for(int i=0;i<13;i++) {
                    double x=5+i*7.4,y=random.nextDouble(4,h*.5);
                    path(1.2,0x71893d,x,h-6,x,y);
                    for(int j=0;j<4;j++) {
                        int sign=j%2==0?1:-1;
                        double sy=y+(h-y-6)*j/4;
                        double u=x+sign*(3+random.nextDouble(1.5));
                        poly(v(sy-4,7,0xc2cb63,0x689236,0x2e5a35,0x183524),x,sy+3,x,sy,u,sy-3,u,sy,x+sign*1.4,sy+2.7);
                        path(.45,tint(0xeeef97,100),u,sy-3,x,sy+2);
                    }
                    if(i%3==1) {
                        dot(x+2,y+4,2.15,v(y+1,5,0xffc268,0xdc5726,0x852313));
                        dot(x+1.35,y+3,.45,LIGHT);
                    }
                }
                path(.7,0xce8648,1,h-6,w-1,h-6);
                for(int x=3;x<w;x+=15)pin(x,h-3,1.25);
            }
            case EYELET -> {
                for(double a:new double[]{3,8}) {
                    beam(a,0,a,h,1.6,GILT);
                    beam(a+.72,0,a+.72,h,.35,WHITE);
                }
                plate(1,12,9,26,1.8,u(1,9,IRON));
                plate(3,16,5,17,1.7,0x1d1310);
                beam(5.5,15,5.5,33,1,WHITE);
                pin(5.5,13,1.6);pin(5.5,36,1.6);
            }
            case FABRIC -> {
                plate(0,0,w,h,1.7,0x2a1819);
                for(int y=0;y<h-2;y++)for(int x=1;x<w-2;x+=2){
                    int z=(x/2+y)%2;
                    int c=x<5||x>w-7?0xdfab4d:y%12<2?0xe8bf94:x%15<2?0xe1c695:0x496977;
                    box(x+z,y,1.04,1.68,shift(c,z*29-18));
                    box(x+1-z,y,.94,1.12,shift(c,-24));
                }
                beam(1,h-3,w-1,h-3,5,WOOD);
                beam(1,2,w-1,2,3,GILT);
            }
            case SHUTTLE -> {
                poly(v(1,14,0xf0af6b,0x994019,0x461908),1,8,11,2,43,2,54,8,44,14,10,14);
                poly(0x271204,5,8,14,4,41,4,50,8,41,12,14,12);
                plate(14,4,26,8,2,v(4,8,0xfff4cd,0xead295,0xb66426,0x602209));
                for(int i=16;i<=38;i+=2)path(.53,tint(0x743013,157),i,4,i+1,12);
                pin(9,8,1.8);pin(45,8,1.8);
            }
            case CUT -> {
                arc(9,5,3.8,103,260,1.6,v(0,9,IRON));
                path(1.4,0x907663,8,9,8,13);
                var form=polygon(true,7,10,12,10,12,14,17,17,18,27,12,36,6,33,2,28,1,21,6,15);
                fill(form,u(1,17,0x752113,0xb84f26,0x923522,0xa6492a,0x4a130a));
                stroke(form,1,tint(0x451909));
                path(2.4,0xffbf79,4,23,9,17,13,18,14,19);
                path(1.2,0xfb9867,6,28,10,26,14,23);
                path(.6,0xffdfa5,7,10,12,10,12,15);
                for(int i=0;i<15;i++) dot(random.nextDouble(6,14),random.nextDouble(17,30),.34,tint(0x401509,185));
            }
            case SEDIMENT -> {
                for(int i=0;i<720;i++){
                    double x=random.nextDouble(3,w-3),d=abs(x-w*.5)/(w*.5);
                    double y=random.nextDouble(2+6*d,h-1);
                    dot(x,y,random.nextDouble(.16,.86),shift(0xb59782,random.nextInt(-52,53)));
                }
            }
            case AUGER -> {
                plate(4,0,13,31,2,u(3,14,IRON));
                for(int y=3;y<=25;y+=6){
                    poly(v(y-1,9,0xffd484,0xa4672f,0x472d1d),2,y,18,y+4,18,y+8,2,y+4);
                    path(.72,0xffd865,2,y,18,y+4);
                }
                plate(2,30,16,4,1,u(2,16,GILT));
                poly(u(3,14,IRON),4,34,16,34,10,47);
                path(.67,0xd1ba9a,5,34,10,45);
            }
            case BOILER -> {
                oval(38,18,34,15,v(3,31,0x170902,0x6f2d12,0xae5619));
                oval(38,15,31,10,v(7,17,0x8a3213,0xc75c1c,0xe78e30));
                for(int i=0;i<65;i++) {
                    int[] dyes={0x94270f,0x5e8845,0xf5bd6c,0xe4ac46};
                    dot(random.nextDouble(13,61),random.nextDouble(12,22),random.nextDouble(.3,2.2),dyes[i%4]);
                }
                poly(u(4,68,IRON),3,14,13,22,38,25,63,22,73,14,62,43,51,47,25,47,14,43);
                for(int q:new int[]{-1,1})arc(38+q*30,24,7,0,360,2.35,u(38+q*30-7,14,GILT));
                arc(38,-43,68,63,54,2.8,u(5,66,GILT));
                for(int x=15;x<=63;x+=12)pin(x,34,1.5);
            }
            case SAW -> {
                for(int i=0;i<28;i++){
                    g.rotate(PI/14,28,28);
                    poly(v(0,6,0xbeb39f,0x64594e),24,6,30,.6,29,6);
                }
                dot(28,28,23,line(4,8,51,49,0x463c37,0xa29480,0x584d44,0x978979,0x322620));
                arc(28,28,21,0,360,.9,tint(0xe8ddc6,100));
                for(int i=0;i<6;i++){g.rotate(PI/3,28,28);dot(28,11,2.1,0x261510);}
                pin(28,28,10.6);bolt(28,28,9,true);
            }
            case REAGENT -> {
                plate(1,1,w-2,h-2,3,u(1,w-2,0x23413f,0x65bc9c,0x379c82,0x266e6a,0x1a3835));
                oval(w*.5,3,w*.46,2.3,tint(0x82ddd3,204));
                for(int i=0;i<24;i++)
                    dot(random.nextDouble(2,w-3),random.nextDouble(4,h-4),random.nextDouble(.25,1.1),tint(0x9dffff,130));
            }
            case REFLECTOR -> {
                plate(1,1,w-2,h-2,3,v(1,h-2,GILT));
                plate(3,2,w-6,h-5,2,line(5,3,12,12,0xc8faff,0x496676,0x28445b,0x203247));
                for(int i=9;i<w-5;i+=6)path(.62,0x98b7bf,i,2,i,h-3);
                pin(3,h*.5,1.8);pin(w-3,h*.5,1.8);
            }
            default -> throw new IllegalArgumentException(cut.name());
        }
        return finish();
    }

    private void sail() {
        var fabric=polygon(true,11,5,54,1,54,17,17,15);
        fill(fabric,line(12,3,40,14,0x937347,0xdac290,0xffebbc,0xb79460));
        stroke(fabric,.95,tint(0x6b4626));
        for(int x=17;x<55;x+=6) {
            double d=(x-17)/37.;
            beam(x,4.4-3*d,x,15+2*d,1.04,WOOD);
            path(.4,tint(0x674425,130),x+1,6,x+1,15+1.5*d);
        }
        beam(1,4,55,2,3.2,WOOD);
        beam(3,4,13,3.7,1.74,GILT);
        pin(8,4,1.2);pin(50,2.3,1.3);
    }
}
