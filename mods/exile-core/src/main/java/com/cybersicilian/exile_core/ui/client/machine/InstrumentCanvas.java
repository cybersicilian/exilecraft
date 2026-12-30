package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.resources.ResourceLocation;
import static java.lang.Math.*;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A local coordinate system for an instrument. A drawing knows neither the GUI nor the world.
 * Clipping is local, including when applied to a spinning or translated part. */
abstract class InstrumentCanvas {
    final Font font;
    private ResourceLocation fittings=CabinetInk.FITTINGS;

    void style(EraKit.Pattern stamp) { fittings=stamp.sheet(); }
    ResourceLocation fittings() { return fittings; }

    InstrumentCanvas(Font font) { this.font = font; }

    abstract void push(double x, double y, double sx, double sy);
    abstract void pop();
    abstract void pivot(double x, double y, double degrees);
    abstract void clip(Area box);
    abstract void unclip();
    abstract void managed(Runnable lines);
    abstract void die(InstrumentSprite cut, double x, double y, double w, double h);
    abstract void die(RackSprite cut, double x, double y, double w, double h);
    abstract void layer(InstrumentBook.Layer piece, double x, double y, double w, double h);
    abstract void tint(RackSprite cut, double x, double y, double w, double h, int rgb, double alpha);
    abstract void shade(InstrumentSprite cut, double x, double y, double w, double h, int rgb, double alpha);
    abstract void tile(double x, double y, double width, double height, int argb);
    abstract void item(ItemStack stack, double cx, double cy, double size, boolean count, boolean ghost);
    abstract void lettering(Component text, double cx, double cy, double w, double h, int rgb, boolean shadow);

    /** Independent depth and optional lens for a fitted instrument. Flat canvases need neither. */
    void recess(Area box) {}
    void glass(Area box, InstrumentRack.Face face) {}

    /** Elevations above this control's base, at the top and bottom of a rigid fitting. */
    void mounted(RackSprite die,double x,double y,double w,double h,double top,double bottom) {
        if (w<=0 || h<=0) return;
        double lift=(top+bottom)*.5;
        if (lift>2) tint(die,x+.05*lift,y+.1*lift,w,h,0x110a07,.46);
        die(die,x,y,w,h);
    }
    void mounted(RackSprite die,double x,double y,double w,double h,double height) {
        mounted(die,x,y,w,h,height,height);
    }
    void elevation(double height) {}

    void die(InstrumentSprite s,Area box) { die(s,box.x(),box.y(),box.w(),box.h()); }
    void die(InstrumentSprite s,double x,double y) { die(s,x,y,s.width,s.height); }
    void die(RackSprite s,double x,double y) { die(s,x,y,s.width,s.height); }

    void rule(double x,double y,double x1,double y1,double weight,int argb) {
        double span=hypot(y1-y,x1-x);
        if (span<.01) return;
        pivot(x,y,toDegrees(atan2(y1-y,x1-x)));
        tile(x,y-weight*.5,span,weight,argb);
        pop();
    }
    void box(double x,double y,double w,double h,double thick,int argb) {
        tile(x,y,w,thick,argb);
        tile(x,y+h-thick,w,thick,argb);
        tile(x,y+thick,thick,h-2*thick,argb);
        tile(x+w-thick,y+thick,thick,h-2*thick,argb);
    }
    void focus(Area a) {
        int x=a.x(),y=a.y(),w=a.w(),h=a.h();
        double l=min(6,min(w,h)*.27);
        for(int dx : new int[]{0,1}) for(int dy : new int[]{0,1}) {
            tile(x+dx*(w-l),y+dy*(h-1),l,1,0xffffd55b);
            tile(x+dx*(w-1),y+dy*(h-l),1,l,0xffffd55b);
        }
    }

    void text(String value,double cx,double cy,double width,double height,int rgb) {
        lettering(Component.literal(value),cx,cy,width,height,rgb,true);
    }
    void text(Component value,double cx,double cy,double width,double height,int rgb) {
        lettering(value,cx,cy,width,height,rgb,true);
    }
    /** Prefer two real lines to squeezing a long material name across a single narrow well. */
    void pair(Component name,double x,double y,double width,double height,int ink) {
        if (font.width(name)*height/16 <= width) {
            text(name,x,y,width,height*.62,ink);
            return;
        }
        String t=name.getString();
        int closest=-1;
        for (int i=1;i<t.length()-1;i++) if (Character.isSpaceChar(t.charAt(i))
                && (closest<0 || abs(i-t.length()/2)<abs(closest-t.length()/2))) closest=i;
        if (closest<0) text(name,x,y,width,height*.7,ink);
        else {
            text(t.substring(0,closest),x,y-height*.25,width,height*.465,ink);
            text(t.substring(closest+1),x,y+height*.25,width,height*.465,ink);
        }
    }
}
