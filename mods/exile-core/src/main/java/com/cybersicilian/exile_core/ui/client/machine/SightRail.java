package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Gauge;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.google.gson.JsonArray;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Pipe clamps, the glass between them and its focus region use the same
 * fitting. A third dial moves the riser below the top pair. */
record SightRail(int side, int index, String source, FaceLayout.Pocket tall, FaceLayout.Pocket shortRun) {
    private static FaceLayout.Pocket opening(int side,int channel,String key,boolean compact) {
        int x=x(side,compact), y=top(compact), length=length(compact);
        var b=new Area(x-24,y+length/4+5,48,length/2-10);
        return new FaceLayout.Pocket(b,FaceLayout.Style.GLASS,"gauge."+channel,key,true,"tank");
    }

    static int x(int side, boolean compact) {
        int inset=compact?74:52;
        return side==1?inset:528-inset;
    }
    static int top(boolean compact) { return compact?227:-23; }
    static int length(boolean compact) { return compact?176:424; }

    static List<SightRail> parse(JsonArray array) {
        var list=new ArrayList<SightRail>();
        var keys=new HashSet<String>();
        for (var element:array) {
            check(element.isJsonObject(),"Expected a sight glass binding");
            var data=element.getAsJsonObject();
            fields(data,"side","gauge","source");
            var edge=string(data,"side");
            check(edge.equals("left") || edge.equals("right"),"Expected a left or right pipe");
            int side=edge.equals("left")?1:-1;
            int index=whole(data.get("gauge"),0,2);
            String key=string(data,"source");
            check(SupplyTap.channel("tank",key),
                    "Use a tank channel for a sight glass");
            check(keys.add(edge) && keys.add("gauge."+index) && keys.add(key),"Repeated sight glass binding");
            list.add(new SightRail(side,index,key,opening(side,index,key,false),opening(side,index,key,true)));
        }
        return List.copyOf(list);
    }

    static int mask(List<Gauge> readings) {
        int bits=0;
        for(int i=0;i<Math.min(readings.size(),3);i++)
            if(PublicVessels.volume(readings.get(i)))bits|=1<<i;
        return bits;
    }

    private boolean visible(Plate plate,int count) {
        return index<count && PublicVessels.volume(plate.gauges().get(index));
    }

    FaceLayout.Pocket pocket(int count) { return count==3?shortRun:tall; }

    static boolean active(int tile,DisplayPlan layout) {
        return tile>0 && !layout.sights().isEmpty() && layout.bay(tile)==DisplayPlan.Bay.GAUGES;
    }

    static void draw(WorldInk ink,Plate plate,PlateMotion motion,int count) {
        boolean compact=count==3;
        for (int side:new int[]{1,-1}) {
            FaceLayout.Pocket p=null;
            for(var rail:motion.sights) if(rail.side==side && rail.visible(plate,count)) {
                p=rail.pocket(count);
                break;
            }
            if(p==null && compact)continue;
            CaseFittings.riser(ink,x(side,compact),top(compact),length(compact),side,p!=null);
            if(p!=null) SupplyFace.glass(ink,p.box(),motion.glass.get(p),
                    plate.gauges().get(p.channel()).share(),motion.millis());
        }
    }

    static InstrumentTag tag(Plate plate,PlateMotion motion,double x,double y) {
        int n=plate.gauges().size();
        for (var rail:motion.sights) if(rail.visible(plate,n)) {
            var p=rail.pocket(n);
            var b=p.box();
            if(x<b.x() || x>=b.end() || y<b.y() || y>=b.bottom())continue;
            var sight=motion.glass.get(p);
            Component medium=sight==null?Component.translatable("exile_core.machine.medium.unknown")
                    :sight.medium().name();
            return new InstrumentTag("sight."+rail.index,"tank",null,medium,false);
        }
        return null;
    }
}
