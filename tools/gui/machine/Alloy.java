package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.DETAIL;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.SplittableRandom;

/** Offline dies for the shared Dusk hardware. One drawing unit equals three texture pixels. */
class Alloy {
    static final int VOID = Dusk.EDGE, INK = 0x120c09, VELVET = Dusk.PANEL, SHADOW = 0x301c0e, COPPER = 0x75431a,
            BRONZE = 0x9b5d20, BRASS = 0xc38534, GOLD = 0xe9b653, FOIL = 0xffe5a2, LIGHT = 0xfff0c6;
    static final int[] GILT = {0x40210e,0xc07a2e,0xffcf70,0x91511a,0x663312,0xaa6826,0x44220f};
    static final int[] IRON = {0x170e0b,0x493628,0x8c7666,0x463b37,0x211816,0x463936,0x160f0d};
    static final int[] WOOD = {0x301408,0x955021,0xc27538,0x7a3919,0x683214,0x8c431c,0x351a0b};
    static final int[] WHITE = {0x40312b,0xb69771,0xfff4dc,0xf2d7ae,0xbda483,0x775c42,0x3a2616};
    static final int[] RED = {0x260d05,0xa2381c,0xff9765,0xcb4522,0x791f0d,0x9f3518,0x310c05};
    final Graphics2D g;
    final int w, h;
    final BufferedImage tile;
    final SplittableRandom random;

    Alloy(int width, int height, long seed) {
        w = width;
        h = height;
        tile = new BufferedImage(w * DETAIL, h * DETAIL, BufferedImage.TYPE_INT_ARGB);
        g = tile.createGraphics();
        g.scale(DETAIL, DETAIL);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        random = new SplittableRandom(seed);
    }

    static int shift(int rgb, double by) {
        int amount = (int) round(by);
        return clamp((rgb >> 16 & 255) + amount,0,255) << 16
             | clamp((rgb >> 8 & 255) + amount,0,255) << 8 | clamp((rgb & 255) + amount,0,255);
    }

    BufferedImage finish() {
        g.dispose();
        // Single-pixel hammer marks over broader mottling, with scratches kept below highlight contrast.
        var grit = new SplittableRandom(9176);
        for (int y = 0; y < h * DETAIL; y++) {
            double row = grit.nextDouble(-1.35,1.35);
            for (int x = 0; x < w * DETAIL; x++) {
                int p = tile.getRGB(x, y);
                if (p >>> 24 == 0) continue;
                int hash = (x / 4 * 99863 ^ y / 4 * 31727) * 9127;
                double d = row + (hash >>> 24) / 55. - 2 + grit.nextDouble(-3,3);
                d += cos(.124 * x + .15*y) + .8 * sin(.261*y - .318*x);
                if (grit.nextInt(210)==0) d += 9;
                tile.setRGB(x,y,(p & 0xff000000) | shift(p,d * (.6 + min(1.85,(p >> 16 & 255)/92.))));
            }
        }
        return tile;
    }

    Paint tint(int c) { return new Color(c); }
    Paint tint(int c, int a) { return new Color(c & 0xffffff | a << 24, true); }
    Paint line(double x1, double y1, double x2, double y2, int... colors) {
        float[] pos = new float[colors.length];
        Color[] c = new Color[pos.length];
        for (int i=0; i<pos.length; i++) {
            c[i]=new Color(colors[i]);
            pos[i]=i/(pos.length-1f);
        }
        return new LinearGradientPaint((float)x1,(float)y1,(float)x2,(float)y2,pos,c);
    }
    Paint v(double y, double height, int... colors) { return line(0,y,0,y+height,colors); }
    Paint u(double x, double width, int... colors) { return line(x,0,x+width,0,colors); }
    void fill(Shape s, Paint p) { g.setPaint(p); g.fill(s); }
    void stroke(Shape s, double thickness, Paint p) {
        g.setPaint(p);
        g.setStroke(new BasicStroke((float)thickness,BasicStroke.CAP_BUTT,BasicStroke.JOIN_BEVEL));
        g.draw(s);
    }
    Shape polygon(boolean shut, double... pt) {
        var p = new Path2D.Double();
        p.moveTo(pt[0],pt[1]);
        for(int i=2;i<pt.length;i+=2) p.lineTo(pt[i],pt[i+1]);
        if(shut) p.closePath();
        return p;
    }
    void poly(int color,double... pt) { poly(tint(color),pt); }
    void poly(Paint color,double... pt) { fill(polygon(true,pt),color); }
    void path(double thickness,int color,double... pt) { path(thickness,tint(color),pt); }
    void path(double thickness,Paint color,double... pt) { stroke(polygon(false,pt),thickness,color); }
    void box(double x,double y,double w,double h,Paint color){ fill(new Rectangle2D.Double(x,y,w,h),color); }
    void box(double x,double y,double w,double h,int color){ box(x,y,w,h,tint(color)); }
    Shape cut(double x,double y,double width,double height,double c) {
        c=max(0,min(c,min(height,width)*.5));
        double r=x+width,b=y+height;
        return polygon(true,x+c,y,r-c,y,r,y+c,r,b-c,r-c,b,x+c,b,x,b-c,x,y+c);
    }
    void plate(double x,double y,double width,double height,double c,Paint p) { fill(cut(x,y,width,height,c),p); }
    void plate(double x,double y,double width,double height,double c,int color) { plate(x,y,width,height,c,tint(color)); }
    void dot(double x,double y,double r,Paint p) { oval(x,y,r,r,p); }
    void dot(double x,double y,double r,int color) { dot(x,y,r,tint(color)); }
    void oval(double x,double y,double rx,double ry,Paint p) {
        fill(new Ellipse2D.Double(x-rx,y-ry,rx*2,ry*2),p);
    }
    void arc(double x,double y,double r,double start,double extent,double width,Paint p) {
        stroke(new Arc2D.Double(x-r,y-r,r*2,r*2,-start,-extent,Arc2D.OPEN),width,p);
    }
    void glow(double x,double y,double r,int color,int alpha) {
        var c = new Color(color);
        dot(x,y,r,new RadialGradientPaint((float)x,(float)y,(float)r,new float[]{0,.34f,1},
                new Color[]{(Color)tint(color,alpha),(Color)tint(color,alpha*2/3),new Color(c.getRed(),c.getGreen(),c.getBlue(),0)}));
    }
    void cast(double x,double y,double width,double height,double c) {
        for (double i=2;i>=0;i-=.5) plate(x-i*.75,y-i*.8+1.35,width+i*1.5,height+i*1.6,c+i*.5,tint(0,53));
    }
    void bolt(double x,double y,double size,boolean slit) {
        double r=size*.5;
        dot(x+.2,y+.48,r*1.19,tint(0,190));
        dot(x,y,r,line(x-r,y-r,x+r,y+r,FOIL,BRONZE,SHADOW,COPPER,GOLD));
        dot(x,y,r*.84,0x291609);
        plate(x-.63*r,y-.63*r,r*1.26,r*1.26,r*.34,line(x,y-r*.66,x+r*.24,y+r*.66,0xffebac,BRASS,0x61330c,0xa2671f));
        if(slit) {
            path(r*.18,INK,x-r*.45,y-r*.45,x+r*.45,y+r*.45);
            path(r*.18,INK,x-r*.45,y+r*.45,x+r*.45,y-r*.45);
        } else dot(x,y,r*.21,0x522501);
        path(.3,tint(0xffeea6,165),x-r*.68,y-r*.6,x-r*.35,y-r*.82);
    }
    void pin(double x,double y,double r) {
        dot(x,y+.7,r+.2,tint(0,186));
        dot(x,y,r,v(y-r,r*2,FOIL,BRASS,0x774014,0x39200d));
        dot(x,y,r*.77,u(x-r,r*2,COPPER,GOLD,BRONZE,0x69300c));
        dot(x,y,r*.52,v(y-r*.5,r,BRASS,SHADOW));
        dot(x,y,r*.39,v(y-r*.4,r*.8,GOLD,BRONZE,0x622e12));
        dot(x-.45*r,y-.6*r,r*.11,LIGHT);
    }

    void border(double x,double y,double width,double height,double c,double a,int[] dye) {
        // Four different reflections along mitred faces, with a very fine lip on the upper edge.
        double r=x+width,b=y+height;
        plate(x,y,width,height,c,v(y,height,dye[2],dye[1],dye[4],dye[1],dye[0]));
        poly(u(x,width,dye[1],dye[2],dye[1],dye[5],dye[2],dye[1]),x+c,y,r-c,y,r-c-a*.45,y+a,x+c+a*.45,y+a);
        poly(u(x,width,dye[0],dye[4],dye[0],dye[3],dye[6]),x+c,b,r-c,b,r-c-a*.45,b-a,x+c+a*.45,b-a);
        path(.4,tint(LIGHT,168),x,y+c,x+c,y,x+c+width*.115,y);
        path(.34,tint(LIGHT,98),r-c-width*.20,y,r-c,y,r,y+c);
        path(.4,tint(0,155),x+c,b,r-c,b,r,b-c);
    }
    void well(double x,double y,double width,double height,double c,double a,boolean massive) {
        cast(x,y,width,height,c);
        plate(x,y,width,height,c,VOID);
        border(x+.42,y+.45,width-.84,height-1,c-.2,a,GILT);
        double j=a+.45;
        plate(x+j,y+j,width-j*2,height-j*2,c-.57*j,INK);
        if (massive) {
            double t=j+.55;
            plate(x+t,y+t,width-2*t,height-2*t,c-.57*t,
                    v(y+t,height-2*t,0x100907,0x23160f,0x1c110c,0x1c130e,0x2b1c12));
            stroke(cut(x+t,y+t,width-t*2,height-t*2,c-.57*t),.5,tint(BRASS,119));
        } else {
            plate(x+j+.25,y+j+.35,width-2*j-.5,height-2*j-.7,c-.6*j,
                    v(y,height,0x0f0907,0x1b110d,0x1a110e,0x110b08,0x26170f));
        }
    }

    void wood(double x,double y,double width,double height,boolean along) {
        var keep=g.getTransform();
        g.translate(x,y);
        if(!along) {
            g.translate(width,0);
            g.rotate(PI/2);
            double s=width;width=height;height=s;
        }
        cast(.45,.38,width-.9,height-.9,.4);
        plate(0,0,width,height,.6,0x2e170d);
        box(.5,.4,width-1,height-1,v(.4,height,0xe49750,0x7f3a16,0x733512,0x8e4520,0x482312));
        box(.5,.4,width-1,.6,0xe5a469);
        box(.8,1.1,.6,height-2,tint(0xfdb868,120));
        for(int i=0;i<width*height*.32;i++){
            double u=random.nextDouble(.8,width-1),v=random.nextDouble(1.1,height-.8);
            double n=min(width-.8-u,random.nextDouble(1.2,14));
            path(random.nextDouble(.2,.83),tint(random.nextInt(3)==0?0xf6a060:0x251008,random.nextInt(19,90)),
                    u,v,u+n*.5,v-.22,u+n,v+random.nextDouble(-.27,.27));
        }
        for (int i=0;i<width/21;i++) {
            double u=random.nextDouble(4,width-4),v=random.nextDouble(2,height-1.5);
            oval(u,v,2.65,.8,tint(0xf0a057,49));
            oval(u-.4,v-.25,1.93,.59,tint(0x261008,129));
        }
        g.setTransform(keep);
    }

    void beam(double x,double y,double a,double b,double span,int[] dye) {
        var keep=g.getTransform();
        g.translate(x,y); g.rotate(atan2(b-y,a-x));
        double l=hypot(a-x,b-y);
        plate(0,-span*.5+.8,l,span,1,tint(0,141));
        plate(0,-span*.5,l,span,1,v(-span*.5,span,dye));
        box(1,-span*.34,l-2,.4,tint(LIGHT,155));
        g.setTransform(keep);
    }
    void brace(double x,double y,double a,double b,double span) {
        var keep=g.getTransform();
        g.translate(x,y); g.rotate(atan2(b-y,a-x));
        wood(0,-span*.5,hypot(a-x,b-y),span,true);
        g.setTransform(keep);
    }
}
