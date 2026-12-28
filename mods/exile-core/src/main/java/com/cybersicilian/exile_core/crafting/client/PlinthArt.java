package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.*;

/** The two folio textures carry no labels or controls. Coordinates use the same units as the book. */
final class PlinthArt {
    static final int INK=0x362018, RED=0x781F20, FADED=0x745039, ROSE=0xFF9690;
    private static final ResourceLocation BOOK=texture("folio"), ATLAS=texture("illuminations");
    private PlinthArt() {}
    private static ResourceLocation texture(String n) {
        return ResourceLocation.fromNamespaceAndPath("exile_core","textures/gui/plinth/"+n+".png");
    }

    static void book(GuiGraphics g,int x,int y) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(BOOK,x,y,320,236,0,0,1536,1024,1536,1024);
        RenderSystem.disableBlend();
    }

    static void emblem(GuiGraphics g,int x,int y,int size,Action action) {
        var symbol=switch(action) {
            case STAR_HASTE -> Items.IRON_INGOT;
            case STAR_SPEED -> Items.SUGAR;
            case STAR_LEAP -> Items.FEATHER;
            case STAR_GUARD -> Items.COPPER_INGOT;
            case STAR_MIGHT -> Items.BLAZE_POWDER;
            case STAR_RENEWAL -> Items.HONEYCOMB;
            case FROST_THORN -> Items.SNOWBALL;
            case GALE_NAIL -> Items.FEATHER;
            case BELL_BRAND -> Items.BELL;
            case OWL_EYE -> Items.GOLDEN_CARROT;
            case DEEP_PICK -> Items.DEEPSLATE_TILES;
            case FORKED_SKY -> Items.LIGHTNING_ROD;
            case RED_BRIAR -> Items.SWEET_BERRIES;
            case HOLLOW_BELL -> Items.ECHO_SHARD;
            case RALLY -> Items.GOLD_BLOCK;
            case WHITE_ASH -> Items.WHITE_TULIP;
            default -> null;
        };
        if (symbol!=null) {
            int radius=size/2;
            for(int n=0;n<8;n++) {
                double a=n*Math.PI/4;
                diamond(g,x+(int)(radius*Math.cos(a)),y+(int)(radius*Math.sin(a)),size/26,opaque(n%2==0 ? Dusk.GILT : ink(action)));
            }
            float scale=size/22f;
            g.pose().pushPose();
            g.pose().translate(x,y,0);
            g.pose().scale(scale,scale,1);
            g.renderItem(new ItemStack(symbol),-8,-8);
            g.pose().popPose();
            return;
        }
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
            default -> 15;
        };
        int u=i%4*314, v=i/4*314;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ATLAS,x-size/2,y-size/2,size,size,u+3,v+3,307,307,1254,1254);
        RenderSystem.disableBlend();
    }

    static int ink(Action a) {
        if (a.star()) return a.motion.color & 0xffffff;
        return switch(a) {
            case WINDSTEP, BLOOM, OWL_EYE, GALE_NAIL -> 0xB3DE93;
            case SOUL_STITCH, TIDE_LUNG, RAIN_SONG -> 0x83EAD7;
            case NIGHT_VEIL, HOLLOW_BELL -> 0xDAAEFF;
            case CINDER_SKIN, SUNBREAK, IRON_OATH, DEEP_PICK, RALLY, BELL_BRAND -> 0xFFCB72;
            case HEART_WARD, RED_BRIAR -> ROSE;
            default -> 0xB4DAFF;
        };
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

    static void cup(GuiGraphics g,int x,int y,boolean full,float t) {
        int gold=opaque(Dusk.GILT);
        g.fill(x,y,x+1,y+6,gold);
        g.fill(x-3,y+5,x+4,y+6,gold);
        for(int i=0;i<6;i++) {
            int w=5-i*i/5;
            g.fill(x-w,y-5+i,x+w+1,y-4+i,gold);
            if(i>0 && w>0) g.fill(x-w+1,y-5+i,x+w,y-4+i,opaque(full ? i==1 ? ROSE : Dusk.HEALTH : Dusk.SLOT));
        }
        if(full) diamond(g,x-3+(int)(t/4)%7,y-4,0,opaque(Dusk.TEXT));
    }

    static void ribbon(GuiGraphics g,int x,int y,int w,int h,boolean lit) {
        for(int i=0;i<h;i++) {
            int cut=Math.max(0,4-Math.min(i,h-1-i));
            int color=i==0 || i==h-1 ? Dusk.GILT : lit ? 0x9B2C2D : 0x681921;
            g.fill(x+cut,y+i,x+w-cut,y+i+1,opaque(color));
        }
    }
}
