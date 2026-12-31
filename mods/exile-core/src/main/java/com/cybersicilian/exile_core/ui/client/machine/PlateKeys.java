package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

/** Cut the key rail from measured names. A key never jumps under a finger on selection.
 * Short captions are optional. Every glyph still has a full name in the inspection strip. */
record PlateKeys(MachinePage tab,Area hit,Component caption,boolean symbol) {
    private static final int X=14, END=429, HEIGHT=41, MIN=29;

    static List<PlateKeys> cut(Font font,List<MachinePage> tabs) {
        int count=tabs.size();
        if (count==0) return List.of();
        var names=new Component[count];
        var weights=new int[count];
        int total=0;
        for(int i=0;i<count;i++) {
            MachinePage tab=tabs.get(i);
            var name=tab.compact();
            boolean mark=count>=8 && (tab==METERS || tab==CHECKS || tab==TUNE);
            names[i]=mark?null:name;
            int natural=mark?MIN:clamp((int)ceil(font.width(name)*1.38)+16,MIN+9,100);
            weights[i]=natural-MIN;
            total+=weights[i];
        }
        int space=END-X-MIN*count;
        int at=X,weight=0;
        var out=new ArrayList<PlateKeys>();
        for(int i=0;i<count;i++) {
            var name=names[i];
            weight+=weights[i];
            int end=X+MIN*(i+1)+(total==0?space*(i+1)/count:space*weight/total);
            int width=end-at;
            if (name!=null && font.width(name)>width-11 && font.width(name)>(width-10)*1.16) name=null;
            if (name!=null && width>=88 && font.width(tabs.get(i).label())*1.3<width-31) name=tabs.get(i).label();
            out.add(new PlateKeys(tabs.get(i),new Area(at,11,width,HEIGHT),name,name==null || width>=88));
            at=end;
        }
        return List.copyOf(out);
    }

    void draw(WorldInk ink,boolean active) {
        int x=hit.x(),w=hit.w();
        double z=active?10.25:12;
        if (ink.close) {
            int trim=CabinetSeam.alloy(ink);
            ink.mould.shoe(x+.6,11.5,w-1.2,40,4,7.1,ink.stock.rim(),trim);
            ink.mould.shoe(x+1.7,12.5,w-3.4,38,7.1,z,active?0x281d13:ink.stock.face(),trim);
            if (active) ink.solid(x+w*.24,47,w*.52,1.8,z+.83,
                    ink.finish.light()|0xff000000,LightTexture.FULL_BRIGHT);
        } else ink.slab(x+1,13,w-2,37,4,z,ink.stock.rim(),active?0x281d13:ink.stock.face());
        ink.plane(z+.45);
        ink.die(active?InstrumentSprite.DOWN:InstrumentSprite.TAB,x+1,12,w-2,39);
        int colour=active?CabinetInk.CREAM:0x321d10;
        double y=active?30.45:31.7;
        if (symbol) {
            double centre=caption==null?hit.cx():x+15;
            PlateFrame.glyph(ink,centre,y,caption==null?3.05:2.8,colour,tab.mark.rows(),z+1);
        }
        if (caption!=null) ink.lettering(caption,hit.cx()+(symbol?9:0),y,
                w-(symbol?31:11),12.8,colour,false);
    }
}
