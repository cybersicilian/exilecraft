package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Rotary controls, hand drives, ratchets and transport stops. */
final class RegulatorDies extends BenchDies {
    RegulatorDies(RackSprite sprite) { super(sprite); }
    @Override void paint(RackSprite s) {
        switch(s) {
            case KNOB -> {
                var p=scallop(6,18.1,15.3);
                stroke(p,2.84,tint(0,185));
                fill(p,line(7,3,29,38,0x9e7961,0x372318,0x18100b,0x372216,0x27190f));
                stroke(p,1.18,line(3,5,19,39,0xffe4b4,0x582c16,0x0f0b0a,0xc37a3c));
                dot(cx,cy,14.2,rays(16,15,20,0x54402f,0x342119,0x190f0b));
                plate(cx-1.5,2.1,3.1,14,.57,LIGHT);
                dot(cx-7,cy-10,.9,tint(0xfff1cb,122));
            }
            case TRIM -> {
                bezel(cx,cy,22.6,6.7,GILT,tint(INK));
                studs(cx,cy,22.2,84,GILT);
                studs(cx,cy,19.51,72,GILT);
                arc(cx,cy,19.9,200,56,1.24,tint(0xffebb2,174));
            }
            case FINE -> {
                bezel(cx,cy,14.9,2.8,NICKEL,line(1,1,27,29,0x74635b,0xffecd7,0xafa18f,0xf6d9be,0x9b785e));
                for(double r=1;r<12;r+=.53) arc(cx,cy,r,0,360,.17,tint(0x3b2218,83));
                studs(cx,cy,14.8,35,NICKEL);
                box(14.54,2.1,2,9.3,0x9f1c03);
            }
            case WHEEL -> {
                for(int i=0;i<6;i++)turn(cx,cy,i*60,()->bar(cx,cy-2.8,23,5.6,1.3,VERMILION));
                var p=scallop(8,26.2,24.9);
                var metal=line(8,7,40,58,0x711109,0xf84923,0x8a1307,0xd02709,0x691209);
                stroke(p,6.9,tint(0,185)); stroke(p,6.1,metal);
                var old=g.getTransform();
                g.translate(-.2,-1.2);stroke(p,1,tint(0xff9366,195));g.setTransform(old);
                for(int i=0;i<8;i++)turn(cx,cy,45*i,()->arc(cx,cy,27,261,18,.61,tint(0xffd29f,163)));
                turned(cx,cy,9.3,VERMILION); bolt(cx,cy,11.5,true);
            }
            case DIGITS -> {
                well(.5,.5,w-1,h-1,4.72,2.7,true);
                border(3,3,w-6,h-6,3.4,2,GILT);
                plate(4.2,4.2,w-8.4,h-8.4,2.4,v(4,h-8,0xc9842f,0x6b310e,0x864316,0xcd8937));
                rivets(5.7,5.7,w-5.7,h-5.7,4.96);
            }
            case BARREL -> {
                well(.35,.4,w-.7,h-.8,2.1,.87,false);
                for(int j=0;j<4;j++) for(double y:new double[]{2+j*1.6,h-3.3-j*1.6}) {
                    bar(1.68,y,w-3.36,1.44,.34,IRON);
                    for(int k=0;k<8;k++)path(.41,tint(0,165),2.3+1.84*k,y,2.3+1.84*k,y+1.2);
                }
                box(2,10,14,14,v(10,14,0x0e0907,0x2c1d16,0x271912,0x0b0706));
            }
            case TOOTHED -> {
                var p=new Path2D.Double();
                p.moveTo(1,44);p.curveTo(1,-13,89,-13,89,44);p.closePath();
                stroke(p,1.8,tint(0,172));fill(p,line(6,7,86,31,GILT));
                arc(45,44,42.9,181,178,.62,tint(FOIL));
                arc(45,44,35.7,180,180,.76,tint(SHADOW));
                arc(45,44,29.5,180,180,3,tint(INK));
                for(int j=0;j<28;j++) turn(45,44,j*180./27,()->box(11.22,42.7,4,2.6,0x1b1009));
                var hole=new Arc2D.Double(17,16,56,56,0,180,Arc2D.PIE);
                g.setComposite(AlphaComposite.Clear);fill(hole,Color.BLACK);g.setComposite(AlphaComposite.SrcOver);
                dial(45,44,41,185,170,36,4,INK);
            }
            case ARM -> post(.4,.4,w-.8,h-.9,IRON);
            case HANDLE -> {
                bar(.3,2,w-.6,h-4,2.3,GILT);
                bar(4,.6,w-8,h-1.2,3,WOOD);
                for(int j=0;j<36;j++){
                    double x=random.nextDouble(6,32),y=random.nextDouble(2,13);
                    path(.3,tint(j%3==0?FOIL:0x170c04,65),x,y,x+random.nextDouble(.6,6),y-.25);
                }
                for(int x:new int[]{1,37}) fitting(x,.55,6,13.9,GILT);
            }
            case RAIL -> {
                well(.5,.6,w-1,h-1.2,8.2,3.72,false);
                well(4.6,5.25,w-9.2,h-10.5,4.96,1.53,false);
                plate(7,8,w-14,6,2.5,v(8,6,0x412306,0xa96113,0x281106));
            }
            case THUMB -> {
                bar(.65,.52,w-1.3,h-1.04,4.2,GILT);
                for(double x:new double[]{2,5,9,13,17}) fitting(x,.8,4.1,20.3,GILT);
                bar(cx-1.3,2.1,2.6,17,.66,BLACK);
            }
            case LOW,HIGH -> {
                boolean low=s==RackSprite.LOW;
                turn(cx,cy,low?0:180,()->{
                    bar(.7,1,20.6,6.1,1.8,GILT);
                    for(double x:new double[]{3.9,18.1})bolt(x,4,4.7,true);
                    var p=polygon(true,2.3,5.8,19.7,5.8,11,17.2);
                    stroke(p,1.47,v(5,12,FOIL,BRASS,SHADOW));
                    fill(p,low?v(6,11,0x3d80bf,0x112e69,0x5688a8):v(6,11,0xe12507,0x8a0901,0xd7350d));
                    path(.55,FOIL,4,6.5,18,6.5);
                });
            }
            case FADER -> {
                well(.45,.6,w-.9,h-1.2,6.45,2.32,false);
                post(5.6,5.7,2.8,45.6,IRON);
                bolt(7,4.78,5,true); bolt(7,h-4.78,5,true);
            }
            case BLUE,IVORY_KNOB,BRONZE -> {
                var dye=s==RackSprite.BLUE?AZURE:s==RackSprite.BRONZE?HONEY:WHITE;
                bar(.58,1,w-1.16,h-2,4.3,dye);
                path(.45,tint(dye[2],236),4.6,2.65,w-4.6,2.65);
            }
            case FLYWHEEL -> {
                for(int j=0;j<3;j++)turn(cx,cy,j*120,()->bar(cx,cy-3.45,24.6,6.9,2,GILT));
                arc(cx,cy,25.51,0,360,6.99,line(4,7,42,59,BRASS,FOIL,BRONZE,SHADOW,GOLD));
                arc(cx,cy,26.16,0,360,4.84,line(7,6,50,51,GILT));
                arc(cx,cy,28.66,204,125,.66,tint(LIGHT,186));
                arc(cx,cy,22.4,7,161,.51,tint(LIGHT,158));
                turned(cx,cy,9.27,GILT);pin(cx,cy,7.2);
            }
            case BRACE -> {
                bar(3,3,29,8,2,GILT);turned(7,7,6.36,GILT);turned(29,7,5.9,GILT);
                pin(7,7,4.4);
            }
            case CRANK -> {
                bar(1,5,29,7,3.3,GILT);
                oval(16,8.3,13.9,7.44,v(.7,15,0x280f07,0xb96531,0xfbba7f,0x903a13,0x572007,0x341609));
                for(int i=0;i<45;i++) {
                    double x=random.nextDouble(8,21),y=random.nextDouble(3.6,13);
                    path(.33,tint(i%4==0?FOIL:0,71),x,y,x+random.nextDouble(1.5,5),y-.5);
                }
                pin(25,8.5,5);
            }
            case PUMP -> {
                for(int x:new int[]{8,38})post(x,5,6,37,GILT);
                post(11,28,30,16,GILT);
                bar(.46,38,51.08,6.3,1.3,GILT);
                bar(4,2,44,7,1.6,GILT);
                rivets(8,5,44,41,4.74);
            }
            case PLUNGER -> {
                bar(1,.68,w-2,h-1.36,6.2,VERMILION);
                path(.59,tint(FOIL,179),6,2.6,w-7,2.6);
                post(22.53,1,14.94,13,VERMILION);
                bar(1.5,1,w-3,h-2,5.8,VERMILION);
            }
            case WIND -> {
                var body=new Area(new Ellipse2D.Double(1,1,28,27));
                body.add(new Area(new Ellipse2D.Double(36,1,28,27)));
                body.add(new Area(polygon(true,19,2,31,4,46,2,47,24,39,24,37,32,28,32,26,24,14,24)));
                for(int x:new int[]{7,42})body.subtract(new Area(new Ellipse2D.Double(x,6,16,15.6)));
                stroke(body,1.62,tint(0,191));fill(body,line(2,4,55,30,GILT));
                stroke(body,.55,line(2,2,55,22,LIGHT,BRASS,GOLD,FOIL));
                fitting(27,26,11,7,GILT);
            }
            case PAWL -> {
                var p=polygon(true,1,17,6,7,18,1,25,2,26,9,19,9,11,9,12,15);
                stroke(p,.99,tint(INK)); fill(p,line(0,1,19,14,NICKEL));
                pin(21,5.5,3.7);
            }
            case HOPPER -> {
                poly(v(3,46,0x351a0a,0x9b5425,0x56250c),3,3,65,3,51,45,17,45);
                for(int j=0;j<4;j++) wood(5+2.75*j,7+j*8.6,58-5.5*j,9.2,true);
                for(int j=0;j<2;j++) {
                    int x0=j==0?4:64,x1=j==0?17:51;
                    beam(x0,2,x1,42,4.2,GILT);
                    post(x1-3,35,6,20,GILT);
                    for(double f:new double[]{.09,.48,.92})bolt(x0*(1-f)+x1*f,2+40*f,4.74,true);
                }
                bar(.52,1,w-1.04,5,1.6,WOOD);
                well(12,38,44,17,2,1.4,false);
                for(int x:new int[]{16,52})bolt(x,51,4,true);
            }
            case GATE -> {
                bar(25,5,37,5,1.2,NICKEL);
                border(.7,1,39,13,1.65,1.15,NICKEL);
                plate(2,2.6,36,9.8,.92,v(2,10,0x4a362b,0x61483b,0x38291f));
                for(double x:new double[]{5,35})bolt(x,7.5,3.4,true);
                knob(59.4,7.45,6.74,VERMILION);
            }
            default -> throw new AssertionError(s);
        }
    }
    private Shape scallop(int n,double outer,double inner) {
        var p=new Path2D.Double();
        for(int j=0;j<n*20;j++) {
            double a=2*PI*j/(n*20)-PI*.5,r=(outer+inner)*.5+(outer-inner)*.5*cos((a+PI*.5)*n);
            if(j==0)p.moveTo(cx,cy-r);else p.lineTo(cx+cos(a)*r,cy+sin(a)*r);
        }
        p.closePath();
        return p;
    }
}
