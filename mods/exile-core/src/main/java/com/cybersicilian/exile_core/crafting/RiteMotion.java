package com.cybersicilian.exile_core.crafting;

import static java.lang.Math.*;

/** Every channel runs from 0 to 1, even when a linked station shortens it.
 * Coordinates are in blocks about the sign's centre. X faces the observer, Y is up, Z is depth. */
public enum RiteMotion {
    STORM_SIGHT(0x78d5ff), FEATHERFALL(0xffecbe), WINDSTEP(0x69ffd6), WOLF_CALL(0xadcaff), SUNBREAK(0xffc443),
    RIME_BIND(0x67ccff), TIDE_LUNG(0x35eddb), BLOOM(0xff91cc), RAIN_SONG(0x5ca3ff), SOUL_STITCH(0xce86ff),
    CINDER_SKIN(0xff7023), NIGHT_VEIL(0x9662ff), HEART_WARD(0xff4670), IRON_OATH(0xc1e8eb), TEMPEST(0xb88cff),
    FROST_THORN(0x83f9ff), GALE_NAIL(0xafff86), BELL_BRAND(0xffad39), OWL_EYE(0xffe451), DEEP_PICK(0xe89554),
    FORKED_SKY(0x57b4ff), RED_BRIAR(0xe92e52), HOLLOW_BELL(0x967bff), RALLY(0xffdb7a), WHITE_ASH(0xedffea),
    BATTLE(0xff5935), PEACE(0x9fffc1);

    public final int color;
    RiteMotion(int color) { this.color=color; }

    public void draw(double phase, StarMotion.Lights lights) {
        double a=phase*TAU, wave=sin(2*a), beat=cos(3*a);
        var g=new Pen(lights,.72+.28*min(1,phase*7),.18*phase);
        switch (this) {
            case STORM_SIGHT -> {
                // An electric eye opens around a jagged pupil.
                for (int i=-12;i<=12;i++) {
                    double x=i/12., y=(1-x*x)*(.36+.12*wave);
                    g.dot(x,y); g.dot(x,-y);
                }
                double x=.24*sin(a);
                g.line(x+.15,.4,x-.11,0); g.line(x-.11,0,x+.1,0); g.line(x+.1,0,x-.15,-.46);
            }
            case FEATHERFALL -> {
                double x=.31*wave, y=.43-.86*phase;
                g.line(x-.45,y-.66,x+.45,y+.66);
                for (int i=-3;i<=4;i++) {
                    double h=.115*i, w=.35-.01*i*i;
                    g.line(x+.68*h,y+h,x+.68*h-w,y+h+.1);
                    g.line(x+.68*h,y+h,x+.68*h+w*.85,y+h-.28);
                }
            }
            case WINDSTEP -> {
                for (int i=0;i<3;i++) {
                    double x=.45*sin(a+i*.5)+.35-i*.25,y=.43-i*.43;
                    g.line(x-.76,y,x,y);
                    g.arc(x,y+.14,.14,.14,-PI/2,PI,12);
                }
            }
            case WOLF_CALL -> {
                // The paw pads gather beneath a rising crescent.
                double y=.26*phase-.22;
                g.oval(0,y-.2,.29,.2);
                for (int i=0;i<4;i++) g.oval((i-1.5)*.27,y+.22-.13*abs(i-1.5),.08,.11);
                g.arc(0,y+.08,.78,.78,a*.35,a*.35+PI,24);
            }
            case SUNBREAK -> {
                g.oval(0,0,.38,.38);
                for (int i=0;i<12;i++) g.ray(a*.5+i*PI/6,.49,.77+.1*cos(2*a+i*PI));
            }
            case RIME_BIND -> {
                for (int i=0;i<3;i++) {
                    double b=a+i*TAU/3, r=1-.6*phase;
                    g.oval(r*cos(b),.48*sin(b),.39,.23);
                    g.line(r*cos(b),.48*sin(b),.15*cos(b),.15*sin(b));
                }
            }
            case TIDE_LUNG -> {
                for (int i=0;i<6;i++) {
                    double u=fract(phase*2+i/6.),r=.08+u*.16;
                    g.oval(.52*sin(i*4+a),1.34*u-.63,r,r);
                }
            }
            case BLOOM -> {
                for (int i=0;i<72;i++) {
                    double b=i*TAU/72, r=(.54+.26*cos(b*6))*(.5+.5*phase);
                    g.dot(r*cos(b+a/4),r*sin(b+a/4));
                }
                g.oval(0,0,.13,.13);
            }
            case RAIN_SONG -> {
                for (int i=0;i<7;i++) {
                    double x=(i-3)*.25,y=.42-1.03*fract(phase*4+i*.37);
                    g.line(x,y,x-.05,y-.19);
                    g.arc(x-.12,-.65,.13,.11,0,PI,6);
                    g.dot(x,.53+.1*cos(i+a));
                }
            }
            case SOUL_STITCH -> {
                for (int i=0;i<=24;i++) {
                    double x=i/13.-.92, y=.27*sin(a*2+i*.46);
                    g.dot(x,y); g.dot(x,-y);
                    if (i%4==0) g.line(x,y,x,-y);
                }
            }
            case CINDER_SKIN -> {
                for (int i=0;i<9;i++) {
                    double x=(i-4)*.2,h=(1-abs(x))*(1+.23*sin(i*2+4*a));
                    for (int j=0;j<=9;j++) g.dot(x+.08*sin(j*.6+a*3+i),-.5+h*j/9.);
                }
            }
            case NIGHT_VEIL -> {
                double x=.22*wave;
                g.arc(x,0,.69,.69,.32*PI,1.68*PI,36);
                g.arc(x+.39,0,.45,.58,PI/2,1.5*PI,24);
                for (int i=0;i<9;i++) g.dot(.4+.44*sin(a+i*1.6),.71-1.33*fract(phase+i*.38));
            }
            case HEART_WARD -> {
                double r=.033+.006*pow(max(0,beat),3);
                for (int i=0;i<48;i++) {
                    double b=i*TAU/48;
                    g.dot(16*r*pow(sin(b),3),r*(13*cos(b)-5*cos(2*b)-2*cos(3*b)-cos(4*b)));
                }
                for (int s=-1;s<=1;s+=2) {
                    g.line(s*.81,.35,s*.81,-.33); g.line(s*.81,-.33,s*.32,-.69);
                }
            }
            case IRON_OATH -> {
                // A golem raises both fists beside its iron brow.
                g.line(-.43,.41,.43,.41); g.line(-.31,-.35,.31,-.35);
                for (int s=-1;s<=1;s+=2) {
                    g.line(s*.43,.41,s*.31,-.35); g.line(s*.13,.04,s*.29,.12);
                    g.oval(s*.73,.29*wave,.14,.24);
                }
                g.line(0,.08,0,-.25);
            }
            case TEMPEST -> {
                for (int i=0;i<80;i++) {
                    double u=i/80.;
                    g.xyz((.11+.75*u)*cos(a*4+u*TAU*4),u*1.38-.68,(.11+.75*u)*sin(a*4+u*TAU*4));
                }
            }
            case FROST_THORN -> {
                for (int i=0;i<6;i++) {
                    double b=a*.37+i*PI/3;
                    g.ray(b,.03,.82+.07*wave);
                    for (int s=-1;s<=1;s+=2) g.line(.43*cos(b),.43*sin(b),.69*cos(b+s*.34),.69*sin(b+s*.34));
                }
            }
            case GALE_NAIL -> {
                for (int i=0;i<42;i++) {
                    double b=3*a+i*.48;
                    g.xyz(i*.045-.94,.31*sin(b),.31*cos(b));
                }
                g.line(-.95,0,1.02,0); g.line(.7,.31,1.02,0); g.line(.7,-.31,1.02,0);
            }
            case BELL_BRAND -> {
                double x=.28*wave;
                g.arc(x,.1,.36,.39,0,PI,16);
                for (int s=-1;s<=1;s+=2) {
                    g.line(x+s*.36,.1,x+s*.52,-.33);
                    g.arc(x+s*.6,0,.19,.36,s<0 ? 2.1 : -1,s<0 ? 4.1 : 1,10);
                }
                g.line(x-.52,-.33,x+.52,-.33); g.oval(x+.16*beat,-.45,.08,.08);
            }
            case OWL_EYE -> {
                for (int s=-1;s<=1;s+=2) {
                    double y=.12+.18*abs(cos(a));
                    g.oval(s*.39,0,.3,y); g.line(s*.12,.26,s*.82,.52);
                    g.line(s*.39+.13*wave,-.09,s*.39+.13*wave,.09);
                    g.line(s*.11,-.15,0,-.39);
                }
            }
            case DEEP_PICK -> {
                double b=1.35+.93*wave,x=.71*cos(b),y=.71*sin(b)-.29;
                g.line(-.46*cos(b),-.46*sin(b)-.29,x,y);
                g.arc(x-.68*cos(b),y-.68*sin(b),.75,.75,b-.83,b+.83,23);
                for (int i=0;i<10;i++) g.dot(.47+fract(phase*3+i*.33)*.51,-.56+.29*sin(i+a*4));
            }
            case FORKED_SKY -> {
                for (int s=-1;s<=1;s+=2) {
                    double x=s*(.57+.12*sin(a*5));
                    g.line(0,.69,x,.18); g.line(x,.18,x*.54,.18);
                    g.line(x*.54,.18,x*1.54,-.59); g.line(x,.18,s*.96,.32+.15*beat);
                }
            }
            case RED_BRIAR -> {
                for (int i=0;i<44;i++) {
                    double b=i*.21+a*1.5,r=.59+.12*sin(i*.62),x=cos(b)*r,y=i*.032-.67;
                    g.xyz(x,y,sin(b)*r);
                    if (i%5==0) g.line(x,y,x+copySign(.24,x),y+.19);
                }
            }
            case HOLLOW_BELL -> {
                for (int i=0;i<3;i++) {
                    double r=.2+.79*fract(2*phase+i/3.);
                    g.oval(0,.36-i*.36,r,.26*r);
                }
            }
            case RALLY -> {
                g.line(-.51,-.74,-.51,.75);
                for (int i=0;i<17;i++) {
                    double x=-.51+i*.074,y=.51+.12*sin(i*.36-a*3);
                    g.dot(x,y); g.dot(x,y-.54);
                    if (i==16 || i==8) g.line(x,y,x,y-.54);
                }
                g.line(-.12,.24,.31,.24);
            }
            case BATTLE -> {
                // Twin swords clash, sending sparks out from the crossing.
                for (int side:new int[]{-1,1}) {
                    double tip=side*(.59+.24*beat);
                    g.line(-side*.62,-.64,tip,.64);
                    g.line(-side*.72,-.26,-side*.29,-.61);
                    g.line(tip,.64,tip-.21*side,.58);
                    g.line(tip,.64,tip-.04*side,.42);
                }
                for (int i=0;i<8;i++) g.ray(a+i*PI/4,.14,.23+.14*beat);
            }
            case PEACE -> {
                // A pair of leaves unfolds above expanding ripples.
                for (int side:new int[]{-1,1}) {
                    double h=.45+.19*wave;
                    for (int j=0;j<=19;j++) {
                        double u=j/19., y=.03+h*u;
                        g.dot(side*u*.8,y+.18*sin(PI*u));
                        g.dot(side*u*.8,y-.13*sin(PI*u));
                    }
                }
                g.line(0,-.32,0,.12);
                for (int i=0;i<2;i++) {
                    double u=fract(phase*3+i*.5);
                    g.oval(0,-.33-.25*u,.16+.76*u,.05+.09*u);
                }
            }
            case WHITE_ASH -> {
                for (int i=0;i<28;i++) {
                    double u=fract(i*.382+phase*2),b=i*2.4+u*2;
                    g.xyz(cos(b)*u,.99*u-.39,sin(b)*u);
                }
                for (int s=-1;s<=1;s+=2) for (int i=0;i<3;i++)
                    g.line(0,-.42+i*.16,s*(.92-i*.18),.28+i*.12+.15*wave);
            }
        }
    }

    private static double fract(double x) { return x-floor(x); }

    private record Pen(StarMotion.Lights lights, double scale, double lift) {
        void xyz(double x,double y,double z) { lights.at(x*scale,1.08+y*scale+lift,z*scale,.048*scale); }
        void dot(double x,double y) { xyz(x,y,0); }
        void line(double x,double y,double endX,double endY) {
            int n=max(1,(int)ceil(hypot(endX-x,endY-y)/.089));
            for (int i=0;i<=n;i++) dot(x+(endX-x)*i/n,y+(endY-y)*i/n);
        }
        void oval(double x,double y,double rx,double ry) {
            arc(x,y,rx,ry,0,TAU,max(6,(int)ceil(PI*(rx+ry)/.087)));
        }
        void arc(double x,double y,double rx,double ry,double a,double b,int n) {
            for (int i=0;i<n;i++) {
                double t=a+(b-a)*i/n;
                dot(x+rx*cos(t),y+ry*sin(t));
            }
        }
        void ray(double a,double r,double end) { line(r*cos(a),r*sin(a),end*cos(a),end*sin(a)); }
    }
}
