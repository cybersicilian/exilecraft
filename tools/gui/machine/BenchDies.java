package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Cast brass, enamel, glass and machined edges at the same design pitch as the Work page. */
abstract class BenchDies extends Alloy {
    static final int[] COPPER_PIPE={0x321407,0xc2612f,0xffcc92,0xbc5824,0x7b3210,0xdf8655,0x461505};
    static final int[] VERMILION={0x300800,0xd72209,0xff8e5b,0xd42b0b,0x710a04,0xb81e03,0x350900};
    static final int[] BLACK={0x150805,0x554334,0x988679,0x392d24,0x211716,0x342823,0x0c0907};
    static final int[] NICKEL={0x251813,0xa38465,0xffefcf,0xbaa181,0x72543e,0xb59879,0x362016};
    static final int[] AZURE={0x130d10,0x1d737e,0x9ee3d3,0x30808a,0x0d4f56,0x46848a,0x191310};
    static final int[] HONEY={0x361304,0xf58c1e,0xffe48a,0xb05c04,0x993509,0xe88713,0x501d01};
    final double cx,cy;
    BenchDies(RackSprite s) { super(s.width,s.height,s.name().hashCode()^0xc1a71); cx=w/2.;cy=h/2.; }
    abstract void paint(RackSprite s);

    Paint rays(double x,double y,double r,int... colors) {
        var stops=new float[colors.length];
        var shades=new Color[colors.length];
        for(int i=0;i<colors.length;i++) { stops[i]=i/(colors.length-1f); shades[i]=new Color(colors[i]); }
        return new RadialGradientPaint((float)x,(float)y,(float)r,stops,shades);
    }
    void turn(double x,double y,double degrees,Runnable draw) {
        var t=g.getTransform();
        g.rotate(toRadians(degrees),x,y);
        draw.run();
        g.setTransform(t);
    }
    void turned(double x,double y,double r,int[] metal) {
        dot(x+.35,y+.56,r+.55,tint(0,195));
        dot(x,y,r+.16,INK);
        dot(x,y,r,line(x-.5*r,y-r,x+r,y+r,metal[2],metal[5],metal[3],metal[0],metal[1]));
        // Machining lines and bright alternating arcs on the lip.
        arc(x,y,r-.38,202,92,.56,tint(LIGHT,216));
        arc(x,y,r-.45,300,44,.36,tint(LIGHT,140));
        arc(x,y,r-.42,44,96,.48,tint(0,155));
        arc(x,y,r-.91,4,118,.27,tint(FOIL,130));
    }
    void bezel(double x,double y,double r,double thickness,int[] metal,Paint face) {
        turned(x,y,r,metal);
        double inner=r-thickness;
        dot(x,y,inner+1.35,v(y-r,r*2,metal[4],metal[2],metal[1],metal[0],metal[5]));
        dot(x,y,inner+.8,v(y-r,r*2,INK,metal[0],metal[2]));
        dot(x,y,inner+.28,INK);
        dot(x,y,inner,face);
        arc(x,y,r-.85,213,75,.32,tint(FOIL,130));
    }
    void dial(double x,double y,double radius,double start,double angle,int count,int interval,int color) {
        for(int i=0;i<=count;i++) {
            boolean major=i%interval==0;
            turn(x,y,start+angle*i/count,()->path(major?.91:.48,color,
                    x+radius-(major?3.15:1.62),y,x+radius,y));
        }
    }
    void rivets(double x,double y,double right,double bottom,double size) {
        for(double a:new double[]{x,right}) for(double b:new double[]{y,bottom}) bolt(a,b,size,true);
    }
    void bar(double x,double y,double width,double height,double cut,int[] dye) {
        cast(x,y,width,height,cut);
        plate(x,y,width,height,cut,INK);
        plate(x+.35,y+.3,width-.7,height-.6,cut-.15,v(y,height,dye));
        path(.56,tint(dye[2],194),x+cut,y+.79,x+width-cut,y+.79);
        path(.43,tint(0,124),x+cut,y+height-.84,x+width-cut,y+height-.84);
    }
    void post(double x,double y,double width,double height,int[] dye) {
        plate(x-.45,y+.4,width+.9,height+.3,1.5,tint(0,195));
        plate(x,y,width,height,1.05,u(x,width,dye));
        path(.36,tint(dye[2],175),x+.9,y+.53,x+width-1,y+.53);
        path(.38,tint(0,131),x+.8,y+height-.36,x+width-.8,y+height-.36);
    }
    void fitting(double x,double y,double width,double height,int[] dye) {
        post(x,y,width,height,dye);
        for(double j:new double[]{x+1,x+width-1.25}) {
            path(.45,dye[0],j,y+.7,j,y+height-.7);
            path(.32,dye[2],j+.45,y+.7,j+.45,y+height-.7);
        }
    }
    void knob(double x,double y,double r,int[] color) {
        turned(x,y,r,color);
        dot(x,y,.91*r,rays(x-.32*r,y-.48*r,1.45*r,color[2],color[1],color[3],color[4],color[0]));
        arc(x,y,r*.86,183,88,.5,tint(LIGHT,162));
        oval(x-r*.32,y-r*.55,r*.19,r*.12,tint(LIGHT,209));
        dot(x-.25*r,y-.56*r,.067*r,LIGHT);
    }
    void stripe(double x,double y,double width,double height) {
        var clip=g.getClip();
        g.clip(cut(x,y,width,height,2));
        box(x,y,width,height,v(y,height,0x573521,0x1a1411,0x36261c));
        for(double u=x-2*height;u<x+width;u+=12)
            poly(v(y,height,0xfce293,0xfea919,0x9a5c16,0xe89111),u,y+height,u+6,y+height,u+6+height*.71,y,u+height*.71,y);
        g.setClip(clip);
    }
    void studs(double x,double y,double radius,int n,int[] metal) {
        for(int j=0;j<n;j++) turn(x,y,j*360./n,()->{
            path(.85,metal[0],x+radius-1.5,y,x+radius,y);
            path(.42,metal[2],x+radius-1.5,y+.5,x+radius,y+.5);
        });
    }

    void wheel(double x,double y,double radius,int n,int[] alloy) {
        var s=new Path2D.Double();
        for(int j=0;j<n;j++) for(int i=0;i<4;i++) {
            double phase=PI*2*(j+new double[]{0,.12,.48,.60}[i])/n;
            double r=radius*(i==1 || i==2?1:.86);
            double a=x+cos(phase)*r,b=y+sin(phase)*r;
            if(j==0 && i==0) s.moveTo(a,b); else s.lineTo(a,b);
        }
        s.closePath();
        stroke(s,1.54,tint(0,180));
        fill(s,line(x-radius,y-radius,x+.6*radius,y+radius,alloy[2],alloy[1],alloy[5],alloy[4],alloy[1]));
        stroke(s,.46,v(y-radius,2*radius,LIGHT,GOLD,SHADOW));
        bezel(x,y,radius*.79,2,alloy,rays(x,y,radius,0x291208,0x241509,0x461f0d));
        for(int j=0;j<5;j++) turn(x,y,j*72,()->bar(x,y-1.9,radius*.75,3.8,.8,alloy));
        turned(x,y,radius*.33,alloy);
        bolt(x,y,radius*.45,true);
    }
}
