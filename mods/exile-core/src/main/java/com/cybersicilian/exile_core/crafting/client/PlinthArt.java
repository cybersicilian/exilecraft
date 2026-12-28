package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.gui.GuiGraphics;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.*;

/** Thin gilt inlay. All motion is cosmetic. Notches, cup levels and well marks stand on their own. */
final class PlinthArt {
    static final int ROSE=0xFF9891;
    private PlinthArt() {}

    static int ink(Action a) {
        return switch (a) {
            case STORM_SIGHT, TIDE_LUNG -> Dusk.RARE;
            case FEATHERFALL, RIME_BIND -> 0xAADEDB;
            case WINDSTEP, BLOOM -> Dusk.UNCOMMON;
            case CINDER_SKIN -> Dusk.LEGENDARY;
            case NIGHT_VEIL -> Dusk.EPIC;
            case HEART_WARD -> ROSE;
            default -> Dusk.GILT;
        };
    }

    // Nine different engraved seals survive monochrome rendering.
    static void seal(GuiGraphics g,int x,int y,Action a,int ink) {
        String glyph = switch (a) {
            case STORM_SIGHT -> "001000011/000100110/001111100/010011010/100111001/010110010/001111100/011001000/110000100";
            case FEATHERFALL -> "000011110/000110101/001101011/011010110/010101100/011011000/011100000/010000000/100000000";
            case WINDSTEP -> "000001100/000000010/011111100/000000000/111111110/000000001/001110010/000001000/000110000";
            case RIME_BIND -> "000010000/010111010/001010100/010111010/111101111/010111010/001010100/010111010/000010000";
            case TIDE_LUNG -> "000010000/000010000/000101000/001000100/010010010/010100010/010011010/001000100/000111000";
            case BLOOM -> "000010000/000101000/010101010/101010101/100010001/010010010/001111100/000010000/000111000";
            case CINDER_SKIN -> "000010000/000011000/000101010/010100110/011010010/010101001/100101001/010000010/001111100";
            case NIGHT_VEIL -> "000111000/001010010/010100111/100100010/100010000/100001101/010000010/001000100/000111000";
            default -> "011000110/100101001/100010001/101010101/100111001/010010010/001000100/000101000/000010000";
        };
        for(int i=0;i<glyph.length();i++) if(glyph.charAt(i)=='1') dot(g,x+i%10-4,y+i/10-4,opaque(ink));
    }

    private static void dot(GuiGraphics g,int x,int y,int c) { g.fill(x,y,x+1,y+1,c); }
    private static int dx(double a,int r) { return (int)Math.round(Math.sin(a)*r); }
    private static int dy(double a,int r) { return -(int)Math.round(Math.cos(a)*r); }

    static void dial(GuiGraphics g,int x,int y,int ink,float t,float progress,int mask) {
        for (int i=-46;i<=46;i++) {
            int w=(int)Math.sqrt(46*46-i*i);
            g.fill(x-w,y+i,x+w+1,y+i+1,opaque(Dusk.SLOT));
        }
        for (int i=0;i<360;i++) {
            double a=i*Math.PI/180;
            int c=i<progress*360 ? ink : Dusk.MARK;
            dot(g,x+dx(a,47),y+dy(a,47),opaque(c));
            if (i%30<19) dot(g,x+dx(a,41),y+dy(a,41),opaque(Dusk.SLOT_EDGE));
            if (i%6==0) {
                int r= i%30==0 ? 42 : 45;
                for (;r<47;r++) dot(g,x+dx(a,r),y+dy(a,r),opaque(i%30==0 ? Dusk.GILT : c));
            }
        }
        for (int i=0;i<4;i++) {
            int sx=i%2==0 ? -1 : 1, sy=i<2 ? -1 : 1;
            boolean full=(mask & 1<<i)!=0;
            for(int k=0;k<=18;k++) {
                int l=x+sx*(43+k), top=y+sy*(19+Math.min(6,k));
                dot(g,l,top,opaque(full ? Dusk.HEALTH : Dusk.MARK));
                if(full && k==18-(int)(t*.55+i*5)%19) diamond(g,l,top,1,opaque(ROSE));
            }
            double a=t*.019+i*Math.PI/2;
            diamond(g,x+dx(a,44),y+dy(a,44),1,opaque(ink));
            diamond(g,x+sx*39,y+sy*30,2,opaque(Dusk.GILT_DIM));
        }
        for(int sign : new int[]{-1,1}) {
            diamond(g,x,y+sign*47,3,opaque(Dusk.GILT));
            diamond(g,x,y+sign*47,1,opaque(Dusk.SLOT));
        }
        if(progress>0) {
            double a=progress*2*Math.PI;
            diamond(g,x+dx(a,47),y+dy(a,47),2,opaque(Dusk.GILT_HI));
        }
    }

    static void chalice(GuiGraphics g,int x,int y,boolean full,float t) {
        int gold=opaque(Dusk.GILT), dark=opaque(Dusk.GILT_DIM);
        g.fill(x-1,y+1,x+2,y+8,dark);
        g.fill(x-4,y+7,x+5,y+8,gold);
        g.fill(x-5,y+8,x+6,y+9,dark);
        diamond(g,x,y+4,1,opaque(Dusk.GILT_HI));
        for(int i=0;i<8;i++) {
            int w=7-i*i/9;
            g.fill(x-w,y-6+i,x+w+1,y-5+i,dark);
            g.fill(x-w+1,y-6+i,x+w,y-5+i,opaque(i==7 ? Dusk.GILT : Dusk.SLOT));
            dot(g,x-w,y-6+i,gold);
            if(full && i>=2 && i<7) g.fill(x-w+1,y-6+i,x+w,y-5+i,opaque(i==2 ? ROSE : Dusk.HEALTH));
        }
        g.fill(x-8,y-7,x+9,y-6,gold);
        if(full) dot(g,x-4+(int)(t*.25)%9,y-4,opaque(Dusk.TEXT));
    }
}
