package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.*;

/** The two folio textures carry no labels or controls. Coordinates use the same units as the book. */
final class PlinthArt {
    static final int INK=0x362018, RED=0x781F20, FADED=0x745039, ROSE=0xFF9690;
    private static final ResourceLocation BOOK=texture("folio"), ATLAS=texture("illuminations");
    private static final int CUP = 15;
    private static final int EMPTY = 34;
    private PlinthArt() {}
    private static ResourceLocation texture(String n) {
        return ResourceLocation.fromNamespaceAndPath("exile_core","textures/gui/plinth/"+n+".png");
    }

    static void book(GuiGraphics g,int x,int y) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(BOOK,x,y,320,236,0,0,320,236,320,236);
        RenderSystem.disableBlend();
    }

    static void emblem(GuiGraphics g,int x,int y,int size,Action action) {
        int i=switch(action) {
            case STORM_SIGHT -> 0;
            case FEATHERFALL -> 1;
            case WINDSTEP -> 2;
            case WOLF_CALL -> 3;
            case SUNBREAK -> 4;
            case RIME_BIND -> 5;
            case TIDE_LUNG -> 6;
            case BLOOM -> 7;
            case RAIN_SONG -> 8;
            case SOUL_STITCH -> 9;
            case CINDER_SKIN -> 10;
            case NIGHT_VEIL -> 11;
            case HEART_WARD -> 12;
            case IRON_OATH -> 13;
            case TEMPEST -> 14;
            case NONE, CANCEL, REFRESH -> CUP;
            case FROST_THORN -> 16;
            case GALE_NAIL -> 17;
            case BELL_BRAND -> 18;
            case OWL_EYE -> 19;
            case DEEP_PICK -> 20;
            case FORKED_SKY -> 21;
            case RED_BRIAR -> 22;
            case HOLLOW_BELL -> 23;
            case RALLY -> 24;
            case WHITE_ASH -> 25;
            case STAR_HASTE -> 26;
            case STAR_SPEED -> 27;
            case STAR_LEAP -> 28;
            case STAR_GUARD -> 29;
            case STAR_MIGHT -> 30;
            case STAR_RENEWAL -> 31;
            case BATTLE -> 32;
            case PEACE -> 33;
        };
        stamp(g,x,y,size,i);
    }

    private static void stamp(GuiGraphics g,int x,int y,int size,int i) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ATLAS,x-size/2,y-size/2,size,size,i%6*16,i/6*16,16,16,96,96);
        RenderSystem.disableBlend();
    }

    static int ink(Action a) {
        if (a.star()) return a.motion.color & 0xffffff;
        return a.sign==null ? 0xB4DAFF : a.sign.color;
    }

    static void stars(GuiGraphics g,int x,int y,Action a,float t,float progress) {
        int tint=ink(a);
        for(int i=0;i<14;i++) {
            double phase=t*.015+i*2.4;
            int r=31+i%5*4;
            int dx=(int)(Math.cos(phase)*r),dy=(int)(Math.sin(phase)*r*.55);
            if(Math.abs(dx)<24) continue;
            diamond(g,x+dx,y+dy,i%5==0 ? 1 : 0,argb(tint,150+(int)(100*Math.sin(t*.09+i))));
        }
        for(int i=0;i<120;i++) {
            double rad=Math.PI*i/60;
            if(progress==0 && i%3!=0) continue;
            int px=x+(int)Math.round(29*Math.sin(rad)), py=y-(int)Math.round(29*Math.cos(rad));
            diamond(g,px,py,0,i<progress*120 ? opaque(tint) : argb(Dusk.GILT,104));
        }
        if(progress>0) {
            double rad=progress*2*Math.PI;
            diamond(g,x+(int)Math.round(29*Math.sin(rad)),y-(int)Math.round(29*Math.cos(rad)),2,opaque(Dusk.GILT_HI));
        }
    }

    static void cup(GuiGraphics g,int x,int y,int scale,boolean full,float t) {
        stamp(g,x,y,16*scale,full ? CUP : EMPTY);
        if (!full) return;
        // A short glint crosses the liquid once every three seconds.
        int step=(int)t%60/2;
        if (step<6) {
            int left=x+(step-3)*scale;
            g.fill(left,y-6*scale,left+scale,y-5*scale,opaque(0xFFF5D9));
        }
    }

    static void ribbon(GuiGraphics g,int x,int y,int w,int h,boolean lit) {
        for(int i=0;i<h;i++) {
            int cut=Math.max(0,3-Math.min(i,h-1-i));
            int color=i==0 ? Dusk.GILT : i==1 ? 0xBC4736 : i>=h-2 ? 0x471228 : lit ? 0x9B2C2D : 0x741C2C;
            g.fill(x+cut,y+i,x+w-cut,y+i+1,opaque(color));
        }
    }
}
