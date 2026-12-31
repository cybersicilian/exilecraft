package com.cybersicilian.exile_command.client;

import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;

/** A resident keeps the same small emblem across the field, roster and posting review.
 * The cap and scarf are identity cues, not a prediction of the resident's appearance or trade. */
final class ResidentPortrait {
    private ResidentPortrait() {}
    private static final int[] SCARF = {0xFFF1A769,0xFF8ECBCE,0xFFB7CF8A,0xFFF3CE7A,0xFFB8ACD8,0xFFE79781};
    private static final int[] CAP = {0xFF805037,0xFF4E626A,0xFF4F392D,0xFF9C653C,0xFF74614F,0xFF5A4D3B};
    private static final int INK=0xFF171812;

    private static int palette(UUID id) {
        long bits=id.getLeastSignificantBits()^Long.rotateLeft(id.getMostSignificantBits(),23);
        return (int)((bits^(bits>>>32))*0x9E3779B9L);
    }

    /** Seven pixels in a crowd. The interactive region stays full size. */
    static void mark(GuiGraphics g,UUID id,int x,int y,boolean tracked) {
        int n=palette(id);
        if (tracked) g.fill(x-4,y-5,x+5,y+5,TownDesk.GOLD);
        g.fill(x-3,y-4,x+4,y+4,INK);
        g.fill(x-2,y-3,x+3,y-1,CAP[(n>>>9)%CAP.length]);
        g.fill(x-2,y-1,x+3,y+2,0xFFFFCD91);
        g.fill(x-1,y-1,x,y+1,INK);
        g.fill(x+1,y-1,x+2,y+1,INK);
        g.fill(x-2,y+2,x+3,y+3,SCARF[Math.floorMod(n,SCARF.length)]);
        g.fill(x,y+4,x+1,y+5,tracked?TownDesk.GOLD:INK);
    }

    static void draw(GuiGraphics g, UUID id, int x, int y, boolean selected) {
        int n=palette(id);
        int scarf=SCARF[Math.floorMod(n,SCARF.length)], cap=CAP[(n>>>9)%CAP.length];
        int light=selected?TownDesk.GOLD:INK;
        g.fill(x-5,y-6,x+5,y+5,light);
        g.fill(x-4,y-5,x+4,y+4,INK);
        g.fill(x-4,y-2,x+4,y+3,0xFFDB9864);
        g.fill(x-4,y-2,x+3,y+2,0xFFFFCD91);
        g.fill(x-4,y-5,x+4,y-2,cap);
        int notch=(n>>>7)%3;
        if (notch!=1) g.fill(x+(notch==0?-4:2),y-2,x+(notch==0?-2:4),y-1,cap);
        if (notch==1) g.fill(x-5,y-3,x+5,y-2,scarf);
        g.fill(x-3,y-5,x,y-4,0x55FFFFFF);
        g.fill(x-2,y-1,x-1,y+1,INK);
        g.fill(x+1,y-1,x+2,y+1,INK);
        g.fill(x-4,y+3,x+4,y+6,light);
        g.fill(x-3,y+4,x+3,y+5,scarf);
        if (selected) g.renderOutline(x-6,y-7,12,14,TownDesk.GOLD);
    }
}
