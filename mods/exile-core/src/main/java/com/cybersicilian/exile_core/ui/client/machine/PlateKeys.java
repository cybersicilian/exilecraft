package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import java.util.function.ToIntFunction;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

/** Cut the key rail from measured names. A key never jumps under a finger on selection.
 * Short captions are optional. Every glyph still has a full name in the inspection strip. */
record PlateKeys(MachinePage tab,Area hit,Component label,Component caption,HudGlyph mark,boolean active) {
    static final int SUB_HEIGHT=34;

    static List<PlateKeys> cut(ToIntFunction<Component> width,List<MachinePage> order,MachinePage page,Map<PlateGroup,MachinePage> last) {
        var out=new ArrayList<PlateKeys>();
        var current=PlateGroup.of(page);
        var groups=new ArrayList<PlateGroup>();
        for (var group:PlateGroup.values()) if (!group.members(order).isEmpty()) groups.add(group);
        for (int i=0;i<groups.size();i++) {
            var group=groups.get(i);
            var target=last.get(group);
            if (target==null || !order.contains(target)) target=group.members(order).getFirst();
            var box=key(i,groups.size(),false);
            var label=group.label();
            out.add(new PlateKeys(target,box,label,label,group.mark,current==group));
        }
        if (page!=MachinePage.WORK) {
            var members=current.members(order);
            for (int i=0;i<members.size();i++) {
                var tab=members.get(i);
                var box=key(i,members.size(),true);
                var name=tab.compact();
                if (width.applyAsInt(name)>(box.w()-10)*1.16) name=null;
                out.add(new PlateKeys(tab,box,tab.label(),name,tab.mark,page==tab));
            }
        }
        return List.copyOf(out);
    }

    static Area key(int i,int count,boolean sub) {
        // Leave more room for the three longer group names while keeping Work stationary.
        if (!sub && count==4) {
            if (i==0) return new Area(14,11,76,41);
            return new Area(90+113*(i-1),11,113,41);
        }
        int span=sub?498:415;
        int start=span*i/count;
        return new Area(14+start,sub?55:11,span*(i+1)/count-start,sub?SUB_HEIGHT-2:41);
    }

    void draw(WorldInk ink) {
        boolean symbol=caption==null || ink.font.width(caption)*1.28+33<=hit.w();
        double scale=hit.h()/41.;
        ink.push(0,hit.y()-11*scale,1,scale);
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
            PlateFrame.glyph(ink,centre,y,caption==null?3.05:2.8,colour,mark.rows(),z+1);
        }
        if (caption!=null) ink.lettering(caption,hit.cx()+(symbol?9:0),y,
                w-(symbol?31:11),12.8,colour,false);
        ink.pop();
    }
}
