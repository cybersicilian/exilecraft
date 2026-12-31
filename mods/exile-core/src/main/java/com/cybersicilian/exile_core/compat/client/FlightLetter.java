package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.spellcraft.FlightProgram;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import static com.cybersicilian.exile_core.compat.client.Gilt.*;

/** The actual portable text, paged without altering the clipboard representation. */
final class FlightLetter {
    boolean latin;
    int index;
    private String seed="";
    private List<String> lines=List.of();
    private int rows=1;
    String text() { return seed; }
    int pages() { return Math.max(1,(lines.size()+rows-1)/rows); }

    void prepare(FlightProgram draft,Font font,int width,int height) {
        String code;
        try { code=draft.inscription(latin); }
        catch (IllegalArgumentException e) { code=""; }
        if (!seed.equals(code)) index=0;
        seed=code;
        rows=Math.max(1,(height-16)/12);
        var out=new ArrayList<String>();
        String rest=seed;
        while (!rest.isEmpty()) {
            var fit=font.plainSubstrByWidth(rest,width-12);
            if (fit.isEmpty()) break;
            if (fit.length()<rest.length()) {
                int split=fit.lastIndexOf(latin?'-':'·');
                if (split>0) fit=fit.substring(0,split+1);
            }
            out.add(fit);
            rest=rest.substring(fit.length());
        }
        lines=List.copyOf(out);
        index=Math.min(index,pages()-1);
    }

    void draw(GuiGraphics g,Font font,int x,int y,int width,int height) {
        cut(g,x-2,y-2,width+4,height+4,0xff987039);
        cut(g,x,y,width,height,0xff211837);
        int start=index*rows, end=Math.min(lines.size(),start+rows);
        for (int n=start;n<end;n++) {
            int top=y+(height-12*(end-start))/2+(n-start)*12;
            g.drawCenteredString(font,lines.get(n),x+width/2,top+2,
                    latin?0xffffdda0:(n%2==0?0xffa3ffec:0xffb3ddff));
        }
        if (lines.isEmpty()) g.drawCenteredString(font,"Spell too long",x+width/2,y+height/2-4,0xffffd0bc);
        gem(g,x+width/2,y-1,TEAL);
        gem(g,x+width/2,y+height,PLUM);
    }
}
