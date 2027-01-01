package com.cybersicilian.exile_core.compat.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** Use the Ledger's mana drop for visible prices and the full unit for speech and hints. */
record ForgeVision(int circle, int match, int bolt, int seal, int fee, int echoes, String spell,
                   long peak, long total, boolean quoted, boolean night) {
    private static final ResourceLocation MANA = ResourceLocation.fromNamespaceAndPath("exile_core","ledger/stat/mana");
    private static final String ASSUMPTIONS =
            "Open sky. Full rain pearl, two wounds. Base costs before modifiers.";

    String cost() { return (quoted ? "" : "~") + total; }
    String describe() {
        return "Divination. Circle "+circle+". "+(match<0 ? "No match. Bolt alone." :
                "Strand "+(match+1)+". "+spell+" ×"+echoes+". Seal "+seal+" Resonance. Weave "+fee+" Resonance each.")
                +" Bolt "+bolt+" Resonance. "+(quoted?"":"Estimate ")+total+" Resonance this cast. Peak "+peak+" Resonance. "+(night?"Night. ":"Day. ")+ASSUMPTIONS;
    }

    String hint(int y) {
        if (y>=34 && y<48) return "Bolt · "+bolt+" Resonance";
        if (y>=48 && y<62) return match<0 ? "No seal applies." : "Seal · "+seal+" Resonance per echo";
        if (y>=62 && y<77) return match<0 ? "No weave applies." : "Weave · +"+fee+" Resonance per echo";
        if (y>=119 && y<134) return "Peak · "+peak+" Resonance across all strands";
        return "";
    }

    void draw(GuiGraphics g, Font font, int x, int y, int w) {
        g.drawString(font,"Divination",x,y+4,PLUM,false);
        g.drawString(font,"Circle "+circle+(match<0?" · No Match":" · Strand "+(match+1)),x,y+21,TEAL,false);
        row(g,font,x,w,y+39,"Bolt",""+bolt,"",INK);
        row(g,font,x,w,y+53,"Seal",match<0?null:""+seal,"",INK);
        row(g,font,x,w,y+67,"Weave",match<0?null:"+"+fee," each",PLUM);
        String outcome=match<0?"Bolt alone":spell+" ×"+echoes;
        g.drawString(font,font.plainSubstrByWidth(outcome,w),x,y+111,TEAL,false);
        row(g,font,x,w,y+124,"Peak",""+peak,"",PLUM);
        g.drawWordWrap(font,Component.literal((night?"Night. ":"Day. ")+ASSUMPTIONS),x,y+138,w,INK);
    }

    private static void row(GuiGraphics g, Font font, int x, int w, int y, String label, String value, String suffix, int color) {
        g.drawString(font,label,x,y,color,false);
        if (value==null) g.drawString(font,"—",x+42,y,color,false);
        else amount(g,font,x+42,y,w-42,value,suffix,color);
    }

    static void amount(GuiGraphics g, Font font, int x, int y, int width, String value, String suffix, int color) {
        int unit=font.width(value)+2;
        int span=unit+13+font.width(suffix);
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        if (span>width) g.pose().scale((float)width/span,1,1);
        g.drawString(font,value,0,0,color,false);
        g.blitSprite(MANA,unit,-3,13,13);
        if (!suffix.isEmpty()) g.drawString(font,suffix,unit+13,0,color,false);
        g.pose().popPose();
    }
}
