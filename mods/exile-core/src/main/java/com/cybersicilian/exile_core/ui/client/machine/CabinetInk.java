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
final class CabinetInk extends InstrumentCanvas {
    static final int CREAM = 0xffebc0, LETTER = 0xf6d592, GOLD = Dusk.GILT, LIT = 0xffbf3f, MUTE = 0xb09776;
    static final ResourceLocation SHEET = texture("hardware"), BASE = texture("cabinet"), FITTINGS = texture("fittings");
    final GuiGraphics g;

    private final double zoom;

    CabinetInk(GuiGraphics g, Font font) { this(g,font,1); }
    CabinetInk(GuiGraphics g, Font font,double zoom) {
        super(font);
        this.g=g;
        this.zoom=zoom;
    }

    boolean compact() { return zoom<.93; }

    /** Aim for a native line in the space actually reserved by this stamp. */
    double em(double regular,double room) {
        return compact()?min(room,max(regular,8/zoom)):regular;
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

    @Override void unclip() { g.disableScissor(); }
    @Override void managed(Runnable lines) { g.drawManaged(lines); }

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

    void die(InstrumentSprite s,double x,double y,double width,double height) {
        if (width<=0 || height<=0) return;
        blend();
        push(x,y,width/s.width,height/s.height);
        g.blit(SHEET,0,0,s.width,s.height,(float)s.u,(float)s.v,s.width*DETAIL,s.height*DETAIL,SIZE,SIZE);
        pop();
    }
    void die(RackSprite s,double x,double y,double width,double height) {
        if (width<=0 || height<=0) return;
        blend();
        push(x,y,width/s.width,height/s.height);
        g.blit(fittings(),0,0,s.width,s.height,(float)s.u,(float)s.v,s.width*DETAIL,s.height*DETAIL,SIZE,RackSprite.HEIGHT);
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

    void lettering(Component value,double cx,double cy,double width,double height,int rgb,boolean shadow) {
        if (width<1 || height<1) return;
        int length=font.width(value);
        if (length==0) return;
        var line=CabinetType.fit(length,cx,cy,width,height,shadow);
        push(line.left(),line.top(),line.scale(),line.scale());
        g.drawString(font,value,0,0,rgb|0xff000000,shadow);
        pop();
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

    @Override void sample(MediumSurface.Tile tile,double x,double y,double w,double h,
                          double a,double b,double width,double height,int colour,int brightness) {
        if (w<=0 || h<=0) return;
        blend();
        push(x,y,w,h);
        g.setColor((colour>>16&255)/255f,(colour>>8&255)/255f,(colour&255)/255f,(colour>>>24)/255f);
        try {
            // Subpixel normalized UVs, including the current frame of an animated atlas sprite.
            int size=32768;
            g.blit(tile.atlas(),0,0,1,1,(float)((tile.u()+a*tile.width())*size),(float)((tile.v()+b*tile.height())*size),
                    max(1,(int)round(width*tile.width()*size)),max(1,(int)round(height*tile.height()*size)),size,size);
        } finally {
            g.setColor(1,1,1,1);
            pop();
        }
    }
}
