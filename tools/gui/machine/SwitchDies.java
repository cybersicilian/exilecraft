package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Hinged switches and sprung keys. Moving parts are separate from their stops and indicator lamps. */
final class SwitchDies extends BenchDies {
    SwitchDies(RackSprite s) { super(s); }
    @Override void paint(RackSprite s) {
        switch(s) {
            case SLIDE -> {
                well(2,1,29,53,7,4.35,true);
                well(8,7,17,41,4.8,1,false);
                plate(9.5,8,14,39,3.2,0x080606);
                for(int i=0;i<6;i++) {
                    double y=10+i*7;
                    path(.52,tint(BRASS,134),4,y,6.6,y);
                }
                bolt(cx,4,4.75,true);
                bolt(cx,50.4,4.75,true);
            }
            case LEVER -> {
                bar(1,4,w-2,8,1,GILT);
                bar(6,1.35,w-12,h-2.7,2.4,VERMILION);
                for(int j=0;j<14;j++) {
                    double x=9.2+3.18*j;
                    path(.91,tint(0x3a0a04,160),x,2,x,h-2);
                    path(.51,tint(0xffad71,161),x+.79,2.15,x+.79,h-3.2);
                    path(.46,tint(0xffeab9,166),x+.8,4.35,x+3,4.35);
                }
                for(int x:new int[]{4,50}) fitting(x,1,7,14,GILT);
            }
            case WHITE_BASE -> {
                cast(2,3,82,50,5);
                border(2,2,82,51,5,2,NICKEL);
                plate(3.3,3,79.4,47.4,4.3,line(15,0,62,52,0xfff9e5,0xe5c9a3,0xffefd3,0xbda083));
                path(1.16,tint(0xfffefa,196),4.4,23,4.4,7.4,7.2,4.3,76,4.3);
                path(.64,tint(0xa76f43,172),5.2,42,8.6,48.4,78.1,48.4);
                rivets(8,9,78,45,6.2);
                poly(0x351c0d,46.7,12.5,35.6,27,42.1,27.2,39.5,36.7,50.5,22.8,44.4,22.8);
                for(double x:new double[]{27,59}) {
                    plate(x-6.4,35,12.8,12,2.5,u(x-6.4,12.8,COPPER_PIPE));
                    bar(x-6.2,40,12.4,3.7,.8,BLACK);
                }
                bezel(43,43.8,5.65,1.3,BLACK,tint(INK));
            }
            case CONTACT -> {
                // The two open jaws are on the same 32-unit pitch as the bus and both bearings.
                for(double x:new double[]{7.5,39.5}) {
                    plate(x-6.8,4.2,13.6,18.6,2.8,u(x-6.8,13.6,COPPER_PIPE));
                    plate(x-3,4.6,6,16.8,.7,0x241108);
                    for(int side:new int[]{-1,1}) {
                        double u=x+side*4.83;
                        post(u-1.92,3,3.84,16.8,COPPER_PIPE);
                        path(.66,tint(0xffe7c5,182),u-.56,4.8,u-.56,17.7);
                    }
                    pin(x,22.1,2.46);
                }
            }
            case BUS -> {
                for(double x:new double[]{8.5,40.5}) {
                    plate(x-2.83,0,5.66,40,1,u(x-2.83,5.66,BLACK));
                    plate(x-2.41,0,4.82,40,.6,u(x-2.41,4.82,COPPER_PIPE));
                    path(.48,tint(0xfff3dd,210),x-.75,.4,x-.75,39.6);
                    path(.32,tint(0x471100,122),x+1.6,.5,x+1.6,39.4);
                    for (int i=0;i<3;i++) path(.3,tint(0xffe7cf,117),x-2,5.6+i,x+2,4.6+i);
                }
            }
            case EBONY -> {
                bar(.4,1,w-.8,11,2.1,BLACK);
                for(int i=0;i<56;i++) {
                    double x=random.nextDouble(7,40),y=random.nextDouble(2,10);
                    path(.27,tint(i%2==0?0xffffff:0,random.nextInt(22,68)),x,y,x+random.nextDouble(1.4,5),y+.13);
                }
                for(int x:new int[]{10,42}) {
                    fitting(x-3.5,1,7,11,GILT);
                    pin(x,6.5,1.68);
                }
                path(.48,tint(0xfff6d7,168),15,3.3,37,3.3);
            }
            case TRACK -> {
                well(.5,.6,w-1,h-1.4,10.5,3,true);
                well(6,5.6,w-12,13,5,1.3,false);
                for(double x:new double[]{19,64}) {
                    plate(x-3,12,6,8,2,u(x-3,6,GILT));
                    plate(x-1.9,11,3.8,7,1.3,INK);
                }
                bolt(5,12,5.7,true); bolt(78,12,5.7,true);
            }
            case BALL -> knob(cx,cy,9.7,BLACK);
            case PORCELAIN -> {
                oval(cx,18.3,16,13.7,v(5,26,WHITE));
                oval(cx,16.5,15.95,13.4,v(4,25,0xfff1d3,0xd9ad77,0x775027));
                oval(cx,15.2,15.45,12.97,rays(13,6,23,0xfffef5,0xfff4da,0xf0d7ab,0xffebb6,0xb98150));
                arc(cx,15,12,217,62,.74,tint(0xffffff,194));
                for(int x:new int[]{5,31}) bolt(x,15.1,3.6,true);
                bezel(cx,14.6,10,2.95,GILT,tint(0x30190a));
            }
            case THROW -> {
                post(1.4,4,6.2,26,GILT);
                knob(4.5,4.67,4.1,GILT);
                bar(1.4,8,6.2,1.6,.3,GILT);
            }
            case MICA -> {
                border(.7,.9,w-1.4,h-2,4.6,1.4,IRON);
                plate(2.2,2.3,w-4.4,h-4.9,3.2,rays(cx,cy,46,0x4e3320,0x2f1f16,0x201510));
                rivets(5.8,5.6,w-5.8,h-5.6,4.8);
            }
            case ENAMEL -> {
                bezel(cx,cy,28.5,4.1,GILT,rays(cx,cy,27,0x2f1a0c,0x100c0a));
                for(int j=0;j<8;j++)turn(cx,cy,j*45+22.5,()->bolt(cx+26.3,cy,3.5,true));
            }
            case START -> {
                bezel(cx,cy,24.6,2,GILT,rays(cx,cy-12,36,0x58de3d,0x137004,0x04550b,0x107814,0x052602));
                arc(cx,cy,21,213,84,1.1,tint(LIGHT,143));
                arc(cx,cy,20,41,75,1,tint(0xcaff81,175));
                poly(0x072800,19,14.8,19,39,37.8,27);
                poly(LIGHT,19.6,14,19.6,38,37.9,26);
            }
            case DANGER -> {
                border(.7,.9,w-1.4,h-2,6,2.4,GILT);
                stripe(3,3,w-6,h-6);
                rivets(7,7,w-7,h-7,5.3);
                oval(cx,cy+4,24,20,v(7,40,GILT));
                oval(cx,cy+4,21,17,tint(0x2c0e05));
                bezel(66,cy,5.51,1.26,BLACK,tint(INK));
            }
            case COLLAR -> {
                post(6,7,w-12,18,VERMILION);
                oval(cx,23,17.24,4.3,u(6,w-12,VERMILION));
                for(int j=0;j<17;j++) {
                    double x=7+j*2;
                    path(.6,tint(0,102),x,12,x,23);
                }
            }
            case STOP -> {
                oval(cx,23,23,17.9,u(1,46,VERMILION));
                for(int j=0;j<23;j++) {
                    double x=2+2*j, y=22.1+17.85*sqrt(1-pow((x-cx)/23.,2));
                    path(.65,tint(0x380000,186),x,y-5.1,x,y);
                    path(.4,tint(0xff7155,127),x+.74,y-5,x+.74,y);
                }
                oval(cx,17.5,22.85,16.9,v(.6,34,0xff9667,0x9e1106,0xff3512,0x580404));
                oval(cx,17.4,21.1,15.53,rays(21,6,33,0xff6537,0xe32008,0x970600,0xe41e0c));
                path(.68,tint(0xffedc2,166),8,8.3,14,5,21,3.2,30,3.7);
                plate(16.3,10.18,15.4,13.9,.6,LIGHT);
            }
            case RESET -> {
                bezel(cx,cy,14.7,3,GILT,rays(cx-1,cy-5,17,0xffce43,0xf17207,0xe65303,0x902103));
                arc(cx,cy,6.37,173,296,2.16,tint(LIGHT));
                poly(LIGHT,5.8,13.4,13.7,13.4,9.8,18.4);
            }
            case GUARD -> {
                well(1,1,w-2,h-2,5,2.74,false);
                plate(4.5,4.5,w-9,h-9,3,line(6,3,53,42,0xffdb83,0x995013,0xbc6c18,0x68320c));
                plate(7,7,w-14,h-14,2.7,v(7,31,0x402108,0x9a5917,0x50270a));
                stripe(10,11,w-20,h-21);
                path(1.23,tint(0xffffff,115),11,2.4,w-11,2.4);
                path(.9,tint(0x351000,175),6,h-3.9,w-6,h-3.9);
                bar(17,h-7,23,6,2,GILT);
            }
            case KEYBED -> {
                bar(.3,cy-5,w-.6,10,2,GILT); well(4,.6,w-8,h-1.2,5.1,3,true);
                bolt(4.1,cy,5.3,true);bolt(w-4.1,cy,5.3,true);
            }
            case KEY,KEY_DOWN -> {
                var ink=s==RackSprite.KEY_DOWN?VERMILION:WHITE;
                plate(.65,.4,w-1.3,h-1.3,3,INK);
                plate(1,1,w-2,h-2,3,u(1,w-2,ink[4],ink[5],ink[3],ink[4]));
                plate(1,1,w-2,h-6,3,v(1,h-6,ink[2],ink[1],ink[3],ink[1]));
                plate(2.3,2,w-4.6,h-8.3,2.2,v(2,h-9,ink[2],ink[3],ink[3],ink[2]));
                path(.56,tint(LIGHT,170),3.8,h-7,2.1,h-9,2.1,5,4,2,25,2);
            }
            case KEYWAY -> {
                bezel(cx,cy,28.4,3.45,GILT,rays(cx,cy,27,0x4f2a0c,0x281710,0x150c08));
                arc(cx,cy,18,68,81,.82,tint(FOIL,183));
                for (int i=0;i<=4;i++) {
                    double a=toRadians(68+i*20.);
                    path(.88,tint(FOIL),cx+18*cos(a),cy+18*sin(a),cx+20*cos(a),cy+20*sin(a));
                }
                bezel(cx,cy,12.8,3,GILT,line(21,21,36,37,FOIL,BRASS,COPPER));
                plate(cx-2.4,cy-7.8,4.8,15.6,1.45,INK);
                for(int x:new int[]{19,40}) {
                    arc(x,11.8,2.66,173,x<20?131:194,1.24,tint(FOIL));
                    plate(x-3.6,11.6,7.2,5.7,.52,FOIL);
                    dot(x,13.9,.95,INK);box(x-.52,13.85,1.1,2.17,INK);
                }
                bolt(7,cy,3.55,true);
                bolt(51.7,cy,3.55,true);
            }
            case KEY_BIT -> {
                bar(.5,8.7,22,6.6,1.1,GILT);
                path(.7,tint(0x351704,171),2,13,20,13);
                post(12.6,5.3,4.5,13.4,GILT);
                bezel(23,12,8.84,3.5,GILT,tint(0x20120b));
                var restore=g.getComposite();
                g.setComposite(AlphaComposite.Clear);
                dot(23,12,5.25,INK);
                g.setComposite(restore);
                arc(23,12,5.65,44,88,.73,tint(LIGHT,155));
            }
            case FOB -> {
                plate(1,.5,15,19,3.1,INK);
                plate(1.75,1.27,13.5,17.5,2.5,v(1,18,0xbb6130,0x58230e,0x774020,0x3e1906));
                pin(8.5,3.5,1.67);
                for(int j=0;j<5;j++)for(double x:new double[]{3.4,13.6})path(.34,FOIL,x,5+j*2.3,x,6.45+j*2.3);
            }
            case ROCKER -> {
                well(1,1,w-2,h-2,4.3,2.65,false);
                rivets(6.25,6.3,w-6.25,h-6.3,4.8);
                well(8,4,33,52,3,1.4,false);
            }
            case PADDLE -> {
                plate(.4,.5,27.2,25,1.5,u(.2,27,BLACK));
                plate(1.3,1.25,25.4,24,1.3,v(1,25,0x886f57,0x493124,0x2c2019,0x160f0d));
                for(int j=0;j<5;j++) path(.38,tint(0,93),2,20.1+.94*j,26,20.1+.94*j);
                plate(5,2.48,18,2.25,.76,v(2.5,2.2,0x260f08,0xa1642e));
            }
            case LINK -> {
                var p=new RoundRectangle2D.Double(1.4,1.4,w-2.8,h-2.8,5,5);
                stroke(p,2.8,tint(0,155));
                stroke(p,2.24,line(1,1,6,12,IRON));
                stroke(p,.39,tint(0xffdd94,164));
            }
            case PULL -> {
                var p=polygon(true,cx,4,40,30,5,30);
                stroke(p,7,tint(INK));
                stroke(p,6.43,line(2,0,w-5,h-1,VERMILION));
                stroke(p,3.75,v(3,h-4,0xf33a20,0x970500,0xe92303));
                path(.64,tint(0xffcba4,163),5,28,cx,2,39,28,6,28);
                post(18.5,1,8,7,IRON);
            }
            case HOOK -> {
                post(12,4,7,11,IRON);
                oval(cx,8,14.6,5.31,u(.8,29,GILT));
                oval(cx,8.9,9.6,3.8,tint(INK));
                plate(2,.54,27,6,1.6,u(2,27,GILT));
                pin(cx,8.3,3.1);
            }
            default -> throw new AssertionError(s);
        }
    }
}
