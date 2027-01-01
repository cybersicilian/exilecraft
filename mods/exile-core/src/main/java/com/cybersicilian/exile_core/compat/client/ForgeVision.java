package com.cybersicilian.exile_core.compat.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import static com.cybersicilian.exile_core.compat.client.ForgeIcon.*;
import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** One divination result drives the ledger, pointer descriptions and screen reader. */
record ForgeVision(int circle, int match, int bolt, int seal, int fee, int echoes, String spell,
                   long peak, long total, boolean quoted, boolean night) {
    private static final String ASSUMPTIONS =
            "Open sky. Full rain pearl, two wounds. Base costs before modifiers.";
    String cost() { return (quoted ? "" : "~") + total + " R"; }
    String describe() {
        return "Divination. Circle "+circle+". "+(match<0 ? "No match. Bolt alone." :
                "Strand "+(match+1)+". "+spell+" ×"+echoes+". Seal "+seal+" R. Weave "+fee+" R each.")
                +" Bolt "+bolt+" R. "+cost()+" this cast. Peak "+peak+" R. "+ASSUMPTIONS;
    }

    /** Labels are also available over empty space beside each value. */
    String hint(int y) {
        if (y < 21) return describe();
        if (y < 39) return "Bolt · "+bolt+" R";
        if (y < 57) return match < 0 ? "No seal applies." : "Seal · "+seal+" R per echo";
        if (y < 76) return match < 0 ? "No weave applies." : "Weave · +"+fee+" R per echo";
        if (y < 106) return "";
        if (y < 131) return match < 0 ? "No match. Bolt alone." : spell+" ×"+echoes+" · "+cost()+" this cast";
        if (y < 151) return "Peak · "+peak+" R across all strands";
        return (night ? "Night. " : "Day. ")+ASSUMPTIONS;
    }

    void draw(GuiGraphics g, Font font, int x, int y, int w) {
        int end=x+w;
        EYE.draw(g,x+10,y+10,20);
        CIRCLE.draw(g,x+w/3,y+10,16);
        number(g,font,x+w/3+11,y+10,""+circle,PLUM);
        STRAND.draw(g,end-36,y+10,16);
        if (match>=0) number(g,font,end-24,y+10,""+(match+1),TEAL);
        (match<0 ? CLOSE : CHECK).draw(g,end-7,y+10,13);
        rule(g,x,y+21,w);
        row(g,font,x,y+31,w,BOLT,""+bolt,INK);
        row(g,font,x,y+49,w,SEAL,match<0 ? "—" : ""+seal,INK);
        row(g,font,x,y+67,w,WEAVE,match<0 ? "—" : "+"+fee,PLUM);
        rule(g,x,y+78,w);
        cut(g,x,y+108,w,22,match<0 ? 0xfff4e4ca : 0xffd8eee1);
        BOLT.draw(g,x+10,y+119,16);
        if (match>=0) {
            ECHO.draw(g,x+28,y+119,14);
            number(g,font,x+37,y+119,"×"+echoes,TEAL);
        }
        value(g,font,end-3,y+119,cost(),TEAL);
        row(g,font,x,y+141,w,PEAK,""+peak,PLUM);
        rule(g,x,y+152,w);
        (night ? NIGHT : SKY).draw(g,x+12,y+165,16);
        PEARL.draw(g,x+w/2-15,y+165,16);
        number(g,font,x+w/2-5,y+165,"×3",BLUE);
        WOUNDED.draw(g,end-28,y+165,16);
        number(g,font,end-18,y+165,"×2",RUST);
    }

    static void rule(GuiGraphics g,int x,int y,int w) {
        g.fill(x+2,y,x+w-2,y+1,0xffdfb565);
        g.fill(x+w/2-2,y-1,x+w/2+2,y+2,GOLD);
    }
    private static void row(GuiGraphics g,Font font,int x,int y,int w,ForgeIcon icon,String amount,int color) {
        icon.draw(g,x+10,y,16);
        String label=amount.equals("—") ? amount : amount+" R";
        int edge=x+w-21-font.width(label);
        for(int i=x+26;i<edge-5;i+=5) g.fill(i,y,i+2,y+1,0xffd5a862);
        value(g,font,x+w-3,y,label,color);
    }
    private static void value(GuiGraphics g,Font font,int right,int y,String label,int color) {
        number(g,font,right-18-font.width(label),y,label,color);
        RUNE.draw(g,right-7,y,14);
    }
    private static void number(GuiGraphics g,Font font,int x,int y,String text,int color) {
        g.drawString(font,text,x,y-4,color,false);
    }
}
