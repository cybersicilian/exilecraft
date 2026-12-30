package com.cybersicilian.exile_core.ui.client.machine;

import com.mojang.blaze3d.systems.RenderSystem;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.DETAIL;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.SIZE;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.GhostIcons;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Cabinet coordinates are independent of GUI scale. Use the game's font, stack renderer and tooltip route. */
final class CabinetInk {
    static final int CREAM = 0xffebc0, LETTER = 0xf6d592, GOLD = Dusk.GILT, LIT = 0xffbf3f, MUTE = 0xb09776;
    private static final ResourceLocation SHEET = texture("hardware"), BASE = texture("cabinet"), FITTINGS = texture("fittings");
    final GuiGraphics g;
    final Font font;

    CabinetInk(GuiGraphics g, Font font) {
        this.g=g;
        this.font=font;
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"textures/instruments/" + name + ".png");
    }

    // GuiGraphics 1.21.1 clips in absolute GUI coordinates even under a scaled PoseStack.
    // Both clipping planes are established before any local rotation.
    void clip(Area a) {
        var m=g.pose().last().pose();
        g.enableScissor((int)floor(m.m30()+m.m00()*a.x()),(int)floor(m.m31()+m.m11()*a.y()),
                (int)ceil(m.m30()+m.m00()*a.end()),(int)ceil(m.m31()+m.m11()*a.bottom()));
    }

    // Text, filled quads and item rendering can turn blending off between hardware layers.
    private void blend() {
        if (RenderSystem.isOnRenderThread()) RenderSystem.enableBlend();
    }

    void ground() {
        int w=InstrumentBook.WIDTH,h=InstrumentBook.HEIGHT;
        g.blit(BASE,0,0,w,h,0f,0f,w*DETAIL,h*DETAIL,w*DETAIL,h*DETAIL);
    }

    void push(double x,double y,double sx,double sy) {
        var p=g.pose();
        p.pushPose();
        p.translate(x,y,0);
        p.scale((float)sx,(float)sy,1);
    }
    void pop() { g.pose().popPose(); }

    void pivot(double x,double y,double degrees) {
        var p=g.pose();
        p.pushPose();
        p.translate(x,y,0);
        p.mulPose(Axis.ZP.rotationDegrees((float)degrees));
        p.translate(-x,-y,0);
    }

    void die(InstrumentSprite s,Area box) { die(s,box.x(),box.y(),box.w(),box.h()); }
    void die(InstrumentSprite s,double x,double y) { die(s,x,y,s.width,s.height); }
    void die(InstrumentSprite s,double x,double y,double width,double height) {
        if (width<=0 || height<=0) return;
        blend();
        push(x,y,width/s.width,height/s.height);
        g.blit(SHEET,0,0,s.width,s.height,(float)s.u,(float)s.v,s.width*DETAIL,s.height*DETAIL,SIZE,SIZE);
        pop();
    }
    void die(RackSprite s,double x,double y) { die(s,x,y,s.width,s.height); }
    void die(RackSprite s,double x,double y,double width,double height) {
        if (width<=0 || height<=0) return;
        blend();
        push(x,y,width/s.width,height/s.height);
        g.blit(FITTINGS,0,0,s.width,s.height,(float)s.u,(float)s.v,s.width*DETAIL,s.height*DETAIL,SIZE,RackSprite.HEIGHT);
        pop();
    }
    void tint(RackSprite s,double x,double y,double w,double h,int color,double intensity) {
        g.setColor((color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f,(float)InstrumentResponse.bounded(intensity));
        die(s,x,y,w,h);
        g.setColor(1,1,1,1);
    }
    void layer(InstrumentBook.Layer piece,double x,double y,double w,double h) {
        if (piece.sprite()!=null) die(piece.sprite(),x,y,w,h);
        else {
            blend();
            push(x,y,w,h);
            g.blit(ResourceLocation.parse(piece.art()),0,0,1,1,0f,0f,1,1,1,1);
            pop();
        }
    }
    void shade(InstrumentSprite s,double x,double y,double w,double h,int rgb,double alpha) {
        g.setColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,(float)InstrumentResponse.bounded(alpha));
        die(s,x,y,w,h);
        g.setColor(1,1,1,1);
    }

    void tile(double x,double y,double width,double height,int argb) {
        if (width<=0 || height<=0) return;
        push(x,y,width,height);
        g.fill(0,0,1,1,argb);
        pop();
    }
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

    void item(ItemStack item,double cx,double cy,double size,boolean decorated,boolean ghost) {
        if (item.isEmpty()) return;
        push(cx-size*.5,cy-size*.5,size/16.,size/16.);
        if (ghost) GhostIcons.drawSample(g,item,0,0);
        else if (decorated) DuskSlots.contents(g,font,0,0,item);
        else g.renderItem(item,0,0);
        pop();
    }

    void stock(ItemStack stack,double cx,double cy,double size) {
        push(cx-size*.5,cy-size*.5,size/16.,size/16.);
        DuskSlots.contents(g,font,0,0,stack,"");
        pop();
    }

    /** Stretch the inset, preserve the original bevels and corner cuts at any table height. */
    void frame(InstrumentSprite s,int x,int y,int w,int h) {
        blend();
        int[] a={0,6,s.width-6,s.width}, b={0,6,s.height-6,s.height};
        int[] left={x,x+6,x+w-6,x+w}, top={y,y+6,y+h-6,y+h};
        for(int i=0;i<3;i++) for(int j=0;j<3;j++)
            g.blit(SHEET,left[i],top[j],left[i+1]-left[i],top[j+1]-top[j],
                    (float)(s.u+a[i]*DETAIL),(float)(s.v+b[j]*DETAIL),
                    (a[i+1]-a[i])*DETAIL,(b[j+1]-b[j])*DETAIL,SIZE,SIZE);
    }

    void text(String value,double cx,double cy,double width,double height,int rgb) {
        lettering(Component.literal(value),cx,cy,width,height,rgb,true);
    }
    void text(Component value,double cx,double cy,double width,double height,int rgb) {
        lettering(value,cx,cy,width,height,rgb,true);
    }
    void lettering(Component value,double cx,double cy,double width,double height,int rgb,boolean shadow) {
        if (width<1 || height<1) return;
        int length=font.width(value);
        if (length==0) return;
        double scale=min(height/8,width/length);
        if (scale<.65 && width>15) {
            value=MachineRows.fit(font,value,(int)(width/.65));
            length=font.width(value);
            if (length==0) return;
            scale=min(height/8,width/length);
        }
        push(cx-length*scale*.5,cy-3.7*scale,scale,scale);
        g.drawString(font,value,0,0,rgb|0xff000000,shadow);
        pop();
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

    static String number(long n) { return n < 1000 ? Long.toString(n) : String.format(Locale.ROOT,"%,d",n); }
    static String quantity(String reading) {
        int split=reading.indexOf('/');
        if (split<0) return grouped(reading);
        return grouped(reading.substring(0,split).trim())+" / "+grouped(reading.substring(split+1).trim());
    }
    private static String grouped(String s) {
        if (s.length()<4 || s.length()>18 || !s.chars().allMatch(c -> c>='0' && c<='9')) return s;
        return number(Long.parseLong(s));
    }
}
