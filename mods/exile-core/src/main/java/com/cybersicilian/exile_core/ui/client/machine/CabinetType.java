package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.client.gui.GuiGraphics;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** Local letterpress metrics. Include the extra pixel of the game shadow in a measured line.
 * A gauge and its input region use the same two reserved rails, even on a short drawer. */
final class CabinetType {
    private CabinetType() {}

    record Ink(double left,double top,double scale,double width,double height) {}
    record Lines(Component first,Component second) {}

    static double rail(Area box) { return clamp(5+box.h()*.165,18.5,23.5); }

    static Ink fit(int advance,double cx,double cy,double width,double height,boolean shadow) {
        double extra=shadow?1:0;
        double w=max(1,advance)+extra+1,h=8+extra;
        double scale=max(0,min(width/w,height/h));
        return new Ink(cx-(advance+extra)*scale*.5,cy-(4+extra*.5)*scale,scale,w*scale,h*scale);
    }

    /** Break between words nearest the measured midpoint. Keep every digit and sign. Only the
     * written spacing of a ratio may be tightened. The original also remains in the full tooltip. */
    static Lines balance(Font font,Component value,double width,double height) {
        String raw=value.getString();
        int explicit=raw.indexOf('\n');
        if (explicit<0 && (font.width(value)+2)*height/14.8<=width) return new Lines(value,null);
        int split=explicit;
        if (split<0) {
            int target=font.width(value)/2;
            int at=font.plainSubstrByWidth(raw,target).length();
            int before=raw.lastIndexOf(' ',at),after=raw.indexOf(' ',at);
            int best=Integer.MAX_VALUE;
            for (int i:new int[]{before,after}) {
                if (i<=0 || i>=raw.length()-1) continue;
                String a=raw.substring(0,i).strip(),b=raw.substring(i+1).strip();
                if (a.isEmpty() || b.isEmpty() || b.startsWith("/") || a.endsWith("/")) continue;
                int d=abs(font.width(a)-font.width(b));
                if (d<best) { split=i;best=d; }
            }
        }
        if (split<0) return new Lines(value,null);
        return new Lines(Component.literal(raw.substring(0,split).strip()),
                Component.literal(raw.substring(split+1).replace('\n',' ').strip()));
    }

    static void pair(InstrumentCanvas ink,Component value,double cx,double cy,double w,double h,int colour) {
        var lines=balance(ink.font,value,w,h);
        if (lines.second==null) ink.text(value,cx,cy,w,h*.66,colour);
        else {
            ink.text(lines.first,cx,cy-h*.25,w,h*.455,colour);
            ink.text(lines.second,cx,cy+h*.25,w,h*.455,colour);
        }
    }

    private static double sharedHeight(Area box,boolean label,CabinetInk compact) {
        double height=clamp(box.h()*.081,9.25,11.5);
        return compact==null?height:compact.em(height,rail(box)-4.5-(label?.35:2.3));
    }

    /** Left edge of actual engraved letters. A wrapped title owns the entire rail. */
    static double titleLeft(InstrumentCanvas ink,Area box,Component text) {
        var panel=ink instanceof CabinetInk gui && gui.compact()?gui:null;
        double width=box.w()-(panel==null?14:8);
        double height=sharedHeight(box,true,panel);
        int length=ink.font.width(text);
        if(length*height/8>width*1.37) return box.cx()-width*.5;
        return fit(length,box.cx(),0,width,height,false).left();
    }

    static void badge(InstrumentCanvas ink,Area box,boolean label,Component full,int colour) {
        double h=rail(box)-4.5;
        double y=label?box.y()+3.85+h*.5:box.bottom()-3.85-h*.5;
        double em=min(h-4.1,clamp(box.h()*.094,8.7,11.6));
        var panel=ink instanceof CabinetInk screen && screen.compact()?screen:null;
        double available=box.w()-(ink.shared?(panel==null?14:8):24);
        if (panel!=null) em=panel.em(em,h-2.6);
        if (ink.shared) {
            double height=sharedHeight(box,label,panel);
            if (ink instanceof WorldInk world) world.plane(6.8);
            if (label) {
                double span=ink.font.width(full)*height/8;
                if (span>available*1.37) pair(ink,full,box.cx(),y,available,h+1.2,CabinetInk.LETTER);
                else ink.lettering(full,box.cx(),y,available,height,CabinetInk.LETTER,false);
                if (ink instanceof WorldInk world) world.plane(3.6);
                return;
            }
            em=height;
        }
        Component value=full;
        double length=ink.font.width(full)+2;
        if (!label && length*(panel==null?.92:em/8)>available-11 && full.getString().contains(" / ")) {
            value=Component.literal(full.getString().replace(" / ","/"));
            length=ink.font.width(value)+2;
        }
        double w=min(available,max(53,length*em/8+13));
        ink.beginBadge(box.cx()-w*.5,y-h*.5,w,h);
        ink.die(label?RackSprite.LABEL:RackSprite.NUMBER,box.cx()-w*.5,y-h*.5,w,h);
        // Retain a clear stamped margin and two fastener pockets.
        if (length*.69>w-11.5 && h>=17.5 && value.getString().indexOf(' ')>0)
            pair(ink,value,box.cx(),y,w-11.5,h-3.3,colour);
        else ink.lettering(value,box.cx(),y,w-11.5,em,colour,false);
        ink.endBadge();
        if (ink.shared && ink instanceof WorldInk world) world.plane(3.6);
    }

    /** The footer sits below the glass and above the travelling completion rule. Reserve a
     * second line for a fault, stock requirement or skill annotation whenever it is needed. */
    static void footer(InstrumentCanvas ink,Component title,Component detail) {
        double cx=288,w=414;
        boolean split=detail.getString().indexOf('\n')>=0 || ink.font.width(detail)*1.44>w;
        if (!split) {
            ink.text(title,cx,319.25,w,16.6,CabinetInk.CREAM);
            ink.text(detail,cx,340.5,w,14,CabinetInk.LETTER);
            return;
        }
        var lines=balance(ink.font,detail,w,25.4);
        ink.text(title,cx,316.5,w,13.6,CabinetInk.CREAM);
        if (lines.second==null) ink.text(lines.first,cx,338,w,13.4,CabinetInk.LETTER);
        else {
            ink.text(lines.first,cx,330.9,w,12.3,CabinetInk.LETTER);
            ink.text(lines.second,cx,344.2,w,11.9,CabinetInk.LIT);
        }
    }

    /** A digit is painted on a rotating drum. Its height contracts at the tangent. Both
     * adjacent figures stay inside the 16-unit aperture throughout the change of gear. */
    static void reel(InstrumentCanvas ink,String digit,double x,double y,double w,double h,double turn,int colour) {
        double angle=clamp(turn,-1,1)*PI*.5;
        double height=cos(angle);
        if (height<.055) return;
        double radius=sqrt(max(0,7.9*7.9-h*h*.25));
        ink.push(x,y+sin(angle)*radius,1,height);
        ink.text(digit,0,0,w,h,colour);
        ink.pop();
    }

    static void column(GuiGraphics g,Font font,Component value,int x,int y,int w,int colour) {
        if (w<1) return;
        if (font.width(value)<=w) {
            g.drawString(font,value,x,y+5,colour,false);
            return;
        }
        var lines=balance(font,value,w,16);
        if (lines.second==null) inline(g,font,value,x,y+5,w,colour,false);
        else {
            inline(g,font,lines.first,x,y,w,colour,false);
            inline(g,font,lines.second,x,y+9,w,colour,false);
        }
    }

    /** Tabular readings, locations and quantities are indivisible. Never ellipsize a sign,
     * a unit or the least significant digits to fit the column. */
    static void inline(GuiGraphics g,Font font,Component value,int x,int y,int w,int colour,boolean right) {
        if (w<1) return;
        int length=font.width(value);
        if (length==0) return;
        if (length<=w) {
            g.drawString(font,value,right?x+w-length:x,y,colour,false);
            return;
        }
        float k=(float)w/(length+1);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+(right?k:0),y+4*(1-k),0);
        pose.scale(k,k,1);
        g.drawString(font,value,0,0,colour,false);
        pose.popPose();
    }
}
