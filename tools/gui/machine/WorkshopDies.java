package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import java.awt.image.BufferedImage;

/** The suspended mesh, loose charge, pick-up and crank are separate sprites for the linkage solver. */
final class WorkshopDies extends Alloy {
    WorkshopDies(InstrumentSprite s) { super(s.width,s.height,s.name().hashCode()); }

    BufferedImage draw(InstrumentSprite s) {
        switch(s) {
            case STOCK -> {
                well(.4,.41,w-.86,h-1.38,5.3,3,true);
                path(1,0x58381c,46,4,46,h-5);path(.47,0xbe8f57,46.8,4,46.8,h-5);
                path(.72,0x92501e,49,25,w-6,25);path(.8,0x0e0904,49,25.8,w-6,25.8);
                for(double x:new double[]{4.3,w-4.3}) for(double y:new double[]{4.65,h-5.3}) bolt(x,y,2.28,false);
            }
            case PIPE -> {
                beam(0,11,38,11,10.5,GILT);
                for(int x:new int[]{0,7,28,35}) plate(x,4,4,14,.8,v(4,14,GILT));
                plate(3,1,5,20,1,v(1,20,GILT));
                plate(30,1,6,20,1,v(1,20,GILT));
                path(.42,LIGHT,3.4,6,3.4,15);path(.42,LIGHT,30.3,5,30.3,14);
                for(int x=14;x<26;x+=6) {
                    box(x,5.8,.75,10.5,tint(SHADOW,107));box(x+.82,6,.58,10,tint(FOIL,112));
                }
            }
            case CHAMBER -> furnace();
            case FIRE -> fire();
            case GLASS -> {
                plate(0,0,w,h,2,v(0,h,0x100707,0x230d04,0x190a05,0x361505,0x511905));
                for (int i=0;i<90;i++){
                    int x=random.nextInt(w-2),y=random.nextInt(h-6,h-2);
                    box(x,y,random.nextInt(1,3),1,tint(0xb34508,random.nextInt(30,133)));
                }
            }
            case SCALE_BEAM -> {
                well(1,1.25,w-2,16.8,3.1,1.65,true);
                plate(13,5,w-26,9,1,v(5,9,0x0b0604,0x281207,0x371702,0x441d03));
                path(.8,BRONZE,13,13,w-13,13);
                for(int i=0;i<=100;i++) {
                    double x=14+(w-28)*i/100.;
                    path(i%5==0?.67:.41,i%5==0?FOIL:BRASS,x,i%5==0?6:i%2==0?8:10,x,12);
                }
                for(int x:new int[]{1,w-15}) {
                    border(x,1,14,17,3,1.5,GILT);
                    plate(x+1.65,2.6,10.7,13.6,2.5,v(3,14,0xcea251,COPPER,SHADOW));
                    bolt(x+7,9.25,7,true);
                }
            }
            case BATTERY -> {
                well(.45,.61,w-.9,18.5,4.25,2.2,true);
                plate(4,5,w-8,10,1.5,VOID);
                for(double x:new double[]{4,w-4}) for(double y:new double[]{4.3,15.4}) bolt(x,y,2.1,false);
            }
            case CURSOR -> {
                plate(4.6,5,3.2,13,1,u(4.5,3.2,GILT));
                poly(0x35210d,.6,1,11.9,1,6.5,11.8);
                poly(v(1,9,0xffde62,0xffb402,0x9c5316),1,1.5,11,1.5,6,10.4);
                path(.55,LIGHT,6,9,1.98,2.1,10,2.1);
                poly(0xffef7e,3,2.9,8.2,2.9,6,7.1);
            }
            case CELL -> {
                plate(.3,.6,7.4,7.7,.36,0xb75506);
                plate(.93,1.24,6.25,6.48,.6,v(1,7,0xff8c00,0xffcf06,0xffed28,0xffa103));
                glow(4,4,3.45,0xffee51,214);box(2.3,2.5,2.68,2.75,tint(0xfffab2,190));
            }
            case LINE -> {plate(.3,.6,7.4,7.7,.36,v(.6,7.7,0x150c08,0x36251e,0x211812));box(1,1.5,5.7,.46,0x553824);}
            case SCALE_TICK -> {poly(0x643016,0,0,6,0,3,6);poly(0xffc139,.73,.64,5.33,.64,3,5);}
            case FRAME -> frame();
            case SIEVE -> sieve();
            case STONE -> heap();
            case FLECK -> pebble(1.95,2,1.7,0xc6aa95);
            case SHACKLE -> {
                for(int i=0;i<3;i++) {
                    double a=4.4+i*5.55;
                    double b=i%2==0?1.95:1;
                    g.translate(3.5,a);g.scale(b/4.,1);
                    arc(0,0,3.77,0,360,1.38,v(-4,8,GILT));
                    g.scale(4./b,1);g.translate(-3.5,-a);
                }
                box(3,4,1,10,u(3,1,GILT));
            }
            case FLYWHEEL -> wheel();
            case WOOD_HANDLE -> {
                beam(0,10.5,11,10.5,8,GILT);
                plate(2,4,5,13,1.35,v(4,13,GILT));
                poly(v(2.4,16,RED),6,6,25,1.8,31,2,34,7,34,14,31,18.4,27,18.7,6,14);
                for(int i=0;i<23;i++) {
                    double x=random.nextDouble(6,20),y=random.nextDouble(6.4,13.9);
                    path(.46,tint(i%3==0?0xffb07c:0x4a1505,106),x,y,x+random.nextDouble(3,9),y+.16*(y-10));
                }
                oval(29.5,10,6.6,8.2,v(1,18,RED));oval(31.3,10,5.4,7.75,v(2,16,0xf28242,0x7e2a0d,0x3c1005,0x290a04));
                oval(31.7,10.5,4.37,6.36,line(28,4,35,14,0x8b3314,0x441307,0x2d0d08));
                path(.7,0xffad72,12,5.6,25.6,3.6);
            }
            case ROD -> {
                beam(3,4.5,45,4.5,5.8,GILT);
                plate(5,3,38,3,.5,v(3,3,BRASS,BRONZE,COPPER));
                pin(4,4,3.56);pin(44.5,4,3.9);
            }
            case TURN -> {
                arc(10,10,7.8,177,324,1.33,tint(FOIL));poly(FOIL,1,14,6,13,4.2,18);
            }
            case TRAY -> {
                wood(10,1,102,10,true);
                poly(v(6,16,0x211008,0x392014,0x674333),10,8,113,8,121,21,3,21);
                brace(3,23,11.5,3,4.45);brace(120,23,111.5,3,4.45);
                wood(1,18,w-2,10,true);
                path(.7,0xf8bb75,2,18.65,119,18.65);
            }
            default -> throw new IllegalArgumentException(s.name());
        }
        return finish();
    }
    private void furnace(){
        cast(1,2,w-2,h-6,7);
        border(1,3,w-2,h-7,6,3,IRON);
        plate(3,5,w-6,h-12,5,u(3,w-6,IRON));
        for(double x:new double[]{3,72}) {
            for(int y=6;y<34;y+=6)plate(x,y,9,5.7,.45,u(x,9,0x695347,0x48352b,0x21140e));
            plate(x+1,6,2,26,.4,u(x,2,IRON));
        }
        for(int y:new int[]{1,28}) {
            border(17,y,51,11,2,2,IRON);
            for(int x=20;x<=58;x+=13)plate(x,y+1.45,11.75,8,1,v(y,8,0x756156,0x564239,0x31221b));
        }
        border(9,5.5,66,32,4,3,GILT);
        plate(10.5,6.9,63,29,3.5,v(7,29,0x774822,0x432010,0x834613));
        stroke(cut(12,8,60,26,3),1,tint(GOLD));
        plate(13,9,58,24,2.6,0x180805);
        for(double x:new double[]{11.55,72.45}) {
            for(double y:new double[]{9.2,32.7}) bolt(x,y,3.4,false);
            path(.6,BRASS,x,12,x,29);
        }
        for(int x:new int[]{20,57}) plate(x,1.5,6.5,7,1,v(1,7,IRON));
    }

    private void fire(){
        plate(.1,.2,w-.2,h-.5,1.5,v(0,h,0x4d1203,0xa12800,0xfc7300,0xffcd17,0xff8100));
        for(int j=0;j<9;j++)for(int i=0;i<23;i++){
            double x=i*2.4,y=j*2.33;
            if (i==0 && j==0 || i==22 && j==8)continue;
            double d=sin(x*.43)*.8+3*random.nextDouble()+j*.78-abs(i-11)*.17;
            int c=d<1?0x5a1102:d<2?0x8a1700:d<3?0xd43a00:d<4?0xee5000:d<5?0xff8d01:d<6?0xffb000:d<7?0xffd511:0xfff184;
            box(x,y,2.57,2.46,tint(c,random.nextInt(160,256)));
        }
        glow(25,18,20,0xff9200,130);
        for(int i=0;i<16;i++) {
            double x=random.nextDouble(3,w-3),y=random.nextDouble(4,h-2);
            box(x,y,random.nextDouble(.8,2.4),random.nextDouble(.8,2.7),tint(0xffed46,205));
        }
        path(.89,0xf59510,.8,18.5,w-1,18.5);
    }

    private void frame(){
        wood(3,99,158,12,true);
        wood(18,11,9,88,false);
        wood(137,11,9,88,false);
        wood(18,66,132,9,true);
        for(int x:new int[]{5,150}) {
            wood(x,7,10.7,95,false);
            plate(x+2,48,8,16,1.5,u(x+2,8,GILT));
            pin(x+5.5,55,3.3);
            poly(0x462313,x-1,96,x+3,92,x+15,92,x+11,96);
            wood(x-2,96,15,15,false);
            plate(x-1,91.3,13,4.72,.67,v(91,5,IRON));
            for(int q:new int[]{2,9})pin(x+q,93.4,.9);
        }
        wood(2.8,4,w-5.6,10.67,true);
        poly(v(.1,4,0x844219,0xcc7a39),3,4,10,.64,155,.64,162,4);
        for(int j=0;j<24;j++){
            double a=random.nextDouble(11,143),b=random.nextDouble(.3,3.8);
            path(.41,tint(0x39200d,91),a,b,a+11,b);
        }
        brace(10,23,35,1.85,6.4);brace(155,23,130,1.85,6.4);
        for(int x:new int[]{42,123}) {
            plate(x-5,8.4,10,7.85,.9,v(8,8,IRON));
            pin(x,12.6,2.26);
        }
    }

    private void sieve(){
        wood(14,1,98,8,true);
        poly(0x231610,15,8,111,8,119,32,5,32);
        for(int i=0;i<=34;i++) {
            double a=15+i*96/34.,b=5+i*115/34.;
            path(.58,tint(0xffdbbe,169),a,8,b,33,b,45.7);
            path(.35,tint(0x180e07,146),a+.7,8,b+.7,33,b+.7,45.7);
        }
        for(int j=0;j<=10;j++) {
            double d=j/10.;
            path(.63,tint(j%2==0?0xffdeba:0xab8876,185),15-d*10,9+23*d,111+d*9,9+23*d);
        }
        for(int j=0;j<2;j++)path(.63,tint(0xffe1bc,187),6,42+2.7*j,119,42+j*2.7);
        brace(5,35,15,3,4.34);brace(120,35,110,3,4.34);
        wood(4,29.5,118,12,true);
        path(.6,0xf5b270,6,30.24,120.6,30.24);
        for(int x:new int[]{10,115}) {
            plate(x-3,28.2,6.4,14.6,1,u(x-3,6.4,GILT));
            bolt(x,30.7,2,false);bolt(x,40,2.1,false);
        }
        for(int x:new int[]{4,122}) {
            plate(x-3,26,6,9,1,v(26,9,GILT));pin(x,30,2.24);
        }
    }

    private void heap(){
        for(int i=0;i<245;i++){
            double x=random.nextDouble(3,w-3),a=abs(x-w*.5)/(w*.5);
            double y=random.nextDouble(4+12*a,22);
            pebble(x,y,random.nextDouble(.34,1.68),shift(0x8f7d73,random.nextInt(-57,52)));
        }
        for(int i=0;i<44;i++){
            double x=random.nextDouble(8,w-7),d=abs(x-w*.5)/(w*.5);
            double y=5+11*d+random.nextDouble(.1,4.7)+(.31*i)*(1-d);
            pebble(x,min(19.33,y),random.nextDouble(1.65,5.45),shift(0x938780,random.nextInt(-54,48)));
        }
    }
    private void pebble(double x,double y,double size,int c){
        var old=g.getTransform();
        g.translate(x,y);g.rotate(random.nextDouble(-.55,.55));g.scale(size,size);
        oval(0,.62,1.1,.48,tint(0,138));
        poly(shift(c,-29),-.98,-.42,-.21,-.83,.72,-.51,.97,.23,.39,.81,-.83,.61);
        poly(shift(c,33),-.94,-.37,-.21,-.81,.72,-.51,.16,-.04,-.52,.08);
        poly(c,-.96,-.37,-.52,.08,-.43,.72,-.83,.61);
        poly(shift(c,-7),-.52,.08,.16,-.04,.39,.81,-.43,.72);
        poly(shift(c,59),-.94,-.37,-.55,-.56,-.58,-.21,-.52,.08);
        box(-.15,.19,.12,.12,shift(c,55));
        g.setTransform(old);
    }
    private void wheel(){
        dot(26,27,25.6,tint(0,199));dot(26,26.3,25.1,v(1,51,IRON));
        dot(27.3,26.1,24.2,line(6,5,47,48,GILT));
        dot(28.5,26,22.5,v(3,46,0x4b260f,0x6e380e,0x371703));
        dot(28.6,26,21.4,v(4,44,0xffcb6d,0xb9711f,0x904911,0x713607));
        dot(28.6,26,19.1,line(17,8,46,48,0x482408,0xa5631b,0x8f480e,0x6e3409,0xbd7a27));
        arc(28.6,26,20.1,211,118,.85,tint(FOIL));
        arc(28.6,26,16.6,16,173,.45,tint(0xfaba55,112));
        for(int i=0;i<21;i++){
            double a=i*2*PI/21;
            path(.42,tint(0x642e03,78),28.6+8*cos(a),26+8*sin(a),28.6+18*cos(a),26+18*sin(a));
        }
        pin(27,26,7.7);
    }
}
