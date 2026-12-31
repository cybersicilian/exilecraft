package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Prepare lettering and the 20 ink samples once per snapshot. Exact amounts are never read back off a needle. */
final class PanelMeters {
    record Faceplate(Component name, Component unit, String figure, String[] legends, boolean energy, double cost) {
        boolean available() { return !figure.equals("—"); }
        // Keep full wording and the calibrated maximum available to focus, but
        // omit the denominator on a single narrow engraved strip.
        String engraving(boolean narrow) {
            String text=figure;
            if(narrow) {
                int cut=text.indexOf(" / ");
                if(cut>0)text=text.substring(0,cut)+" "+unit.getString();
            }
            if(unit.getContents() instanceof TranslatableContents u && u.getKey().endsWith(".mb_minute")
                    && text.endsWith(unit.getString()))
                text=text.substring(0,text.length()-unit.getString().length())+tr("unit.mb").getString()+"/min";
            return text.strip();
        }
    }
    private final List<Faceplate> scales = new ArrayList<>();
    private final List<Integer> history;
    private final int peak;
    private final long total;
    private final Component output, sum, high;

    PanelMeters(MachinePanel p) {
        history=p.record();
        peak=history.stream().mapToInt(Integer::intValue).max().orElse(0);
        total=history.stream().mapToLong(Integer::longValue).sum();
        output=tr("hardware.history",history.size());
        sum=tr("hardware.total",number(total)); high=tr("hardware.peak",number(peak));
        for(var gauge:p.gauges()) {
            long cap=capacity(gauge.figure());
            double requirement=0;
            if (cap>0 && p.recipe().batch()!=null) for(var q:p.recipe().batch().costs()) {
                if (q.icon().isEmpty() || !q.icon().is(gauge.icon())) continue;
                if (q.amount()>0) requirement=InstrumentResponse.bounded(q.amount()/(double)cap);
            }
            scales.add(faceplate(gauge,requirement));
        }
    }

    static Faceplate faceplate(MachinePanel.Gauge gauge,double requirement) {
        var name=switch(gauge.label()) {
            case "exile_core.machine.reading.power" -> tr("hardware.power");
            case "exile_core.machine.reading.argon" -> tr("hardware.argon");
            default -> Component.translatable(gauge.label());
        };
        long cap=capacity(gauge.figure());
        String first=gauge.figure().split("/",2)[0].trim();
        long amount=numeric(first)?Long.parseLong(first):0;
        var scale=MachineUnits.scale(gauge.unit(),max(amount,cap));
        var unit=scale!=null?Component.literal(scale.symbol()):
                gauge.unit().isEmpty()?Component.empty():Component.translatable(gauge.unit());
        String figure=quantity(gauge.figure());
        if (scale!=null && numeric(first)) {
            figure=scale.number(amount);
            if (gauge.figure().contains("/")) figure+=" / "+scale.number(cap);
        }
        if (!unit.getString().isBlank() && !figure.endsWith(unit.getString())) figure+=" "+unit.getString();
        String[] labels=new String[5];
        for(int i=0;i<=4;i++) {
            long value=(cap/4)*i;
            labels[i]=cap>=4 && cap%4==0 ? scale==null?number(value):scale.number(value) : (25*i)+"%";
        }
        return new Faceplate(name,unit,figure,labels,gauge.unit().endsWith(".fe") || gauge.unit().endsWith(".op"),requirement);
    }

    private static boolean numeric(String s) {
        return !s.isEmpty() && (s.length()<19 || s.length()==19 && s.compareTo(Long.toString(Long.MAX_VALUE))<=0)
                && s.chars().allMatch(c -> c>='0' && c<='9');
    }
    private static long capacity(String s) {
        int split=s.indexOf('/');
        if (split<0) return 0;
        String suffix=s.substring(split+1).trim();
        return numeric(suffix)?Long.parseLong(suffix):0;
    }

    Faceplate plate(int i) { return scales.get(i); }
    int count() { return scales.size(); }
    Component chartName() { return output; }
    Component sample(int i) {
        return i==history.size()-1 ? tr("hardware.recent",number(history.get(i)))
                : tr("hardware.sample",history.size()-i-1,number(history.get(i)));
    }
    Component summary() { return sum.copy().append(" · ").append(high); }

    void dial(InstrumentCanvas ink,InstrumentMotion motion,Part part,int index,Area area,boolean pocket) {
        draw(ink,plate(index),part.travel(),motion.value(part),area,pocket);
    }

    /** Shared by the working face and the public readings. Only the operator knows batch requirements. */
    static int diameter(Area box) { return min(127,min(box.w()-14,box.h()-14)); }

    static void mounted(InstrumentCanvas ink,Area box,Faceplate scale,Travel travel,double amount) {
        ServiceCasting.seat(ink,box);
        int w=ink.shared?diameter(box):min(box.w()-14,box.h()-14);
        // Give the name its own engraved rail when the socket has the headroom.
        // Keep the gauge centre fixed on the incoming pipe wherever possible.
        int rail=(int)ceil(CabinetType.rail(box));
        boolean titled=ink.shared && box.h()-w>=rail+6;
        int top=max(titled?rail+1:0,(box.h()-w)/2);
        if(titled) CabinetType.badge(ink,box,true,scale.name(),CREAM);
        var face=new Area(box.x()+(box.w()-w)/2,box.y()+top,w,w);
        draw(ink,scale,travel,amount,face,true,titled);
    }

    static void console(WorldInk ink,Area face,Faceplate scale,Travel travel,double amount) {
        ink.plane(4.3);
        draw(ink,scale,travel,amount,face,true);
    }

    /** Three textured pieces per remote reading. Omit lettering, illuminated divisions and glass. */
    static void distant(InstrumentCanvas ink,Area box,Travel travel,double amount) {
        if (ink instanceof WorldInk world) world.plane(2);
        ink.push(box.x(),box.y(),box.w()/106.,box.h()/106.);
        ink.die(DIAL,0,0,106,106);
        hand(ink,travel,amount,false);
        ink.pop();
    }

    private static void draw(InstrumentCanvas ink,Faceplate scale,Travel travel,double amount,Area area,boolean pocket) {
        draw(ink,scale,travel,amount,area,pocket,false);
    }

    private static void draw(InstrumentCanvas ink,Faceplate scale,Travel travel,double amount,Area area,boolean pocket,boolean titled) {
        double scaleX=area.w()/106.,scaleY=area.h()/110.;
        ink.push(area.x(),area.y(),scaleX,scaleY);
        ink.die(DIAL,0,0,106,106);
        double dial=ink instanceof WorldInk world?world.depth():0;
        // For small wall projections share the lower, unswept sector between
        // the name and the number. The spindle and seat keep their coordinates.
        double em=pocket?(ink instanceof WorldInk world?world.em(15.6,21):15.6):8;
        double extra=max(0,em-15.6);
        int glowing=scale.energy()?0xffdb8126:0xff27bcb0;
        if (scale.available() && (!(ink instanceof WorldInk world) || world.close)) ink.managed(() -> {
            for(int i=0;i<40;i++) {
                double d=(i+.5)/40;
                int c=d<scale.cost() ? 0xffc53617 : d<=amount ? glowing : 0;
                if (c==0) continue;
                double theta=travel.initial()+travel.reach()*d;
                ink.pivot(53,52.3,theta);
                ink.tile(94.8,50.55,2.8,3.54,c);
                ink.tile(95.3,50.8,.48,2.85,0x58fffcca);
                ink.pop();
            }
        });
        if (scale.available() && scale.cost()>=.03) {
            ink.pivot(53,52.3,travel.initial()+travel.reach()*scale.cost()+90);
            ink.die(SCALE_TICK,50,12.8);
            ink.pop();
        }
        String[] labels=scale.legends();
        if (!pocket) {
            ink.text(labels[0],24.5,70.5,17,7.4,CREAM);
            ink.text(labels[1],29,41.7,27,6.7,CREAM);
            ink.text(labels[2],53,20.6,39,7.3,CREAM);
            ink.text(labels[3],77,41.7,27,6.7,CREAM);
            ink.text(labels[4],82.5,70.5,25,6.9,CREAM);
            ink.text(scale.name(),53,scale.unit().getString().isBlank()?71:66.5,42,8.6,CREAM);
            ink.text(scale.unit(),53,76,29,7.35,CREAM);
        } else {
            // Use a graduation at the halfway point. The only number on this small
            // face is the live value in the window below the needle.
            ink.pivot(53,52.3,travel.initial()+travel.reach()*.5);
            ink.tile(89.5,51.4,6.5,1.8,0xffffebbe);
            ink.pop();
            if(!titled) ink.text(scale.name(),53,74-1.2*extra,60+extra,12.2+extra,CREAM);
        }
        if(scale.available())hand(ink,travel,amount,amount<scale.cost());
        else {
            // Broken contact is distinct from an empty store. Do not sweep through
            // plausible readings or light any divisions while telemetry is absent.
            ink.rule(34,52.3,45,52.3,2.4,0xffdaac6f);
            ink.rule(61,52.3,72,52.3,2.4,0xffdaac6f);
            ink.rule(45,52.3,60,41,2.8,0xffffd697);
            ink.tile(43,50.3,4,4,0xffdaac6f);
            ink.tile(59,50.3,4,4,0xffdaac6f);
        }
        double h=pocket?23+extra:16,w=93.2+2*extra;
        double x=53-w*.5,y=pocket?110-h:92.4;
        if (ink instanceof WorldInk world) {
            // The counter crosses the bezel at the foot of the dial. Keep the
            // glass inside the rim and the number window above its crest.
            double crest=dial+world.bezelRise(53);
            world.scaleGlass(dial,53,53,53,x,y,w,h);
            if (world.depth()<crest) world.plane(crest);
        }
        ink.die(SCALE,x,y,w,h);
        ink.text(scale.engraving(pocket && scale.figure().length()>13),53,pocket?99.8-extra*.5:100,w-14.5,em,CREAM);
        ink.pop();
    }

    private static void hand(InstrumentCanvas ink,Travel travel,double amount,boolean shortfall) {
        double position=travel.initial()+travel.reach()*amount;
        ink.pivot(53,52.3,position-180);
        if (shortfall) ink.shade(POINTER,8,49.3,50,7,0xff634f,1);
        else ink.die(POINTER,8,49.3);
        ink.pop();
        ink.die(HUB,46,45.3);
    }

    void chart(CabinetInk ink,InstrumentMotion motion,Area a) {
        ink.push(a.x(),a.y(),a.w()/186.,a.h()/68.);
        ink.die(PAPER,1.8,0,182.4,68);
        ink.text(output,92.5,7.8,135,8.4,CREAM);
        ink.text(sum,51,58.65,68,7.6,CREAM);
        ink.text(high,132,58.65,63,7.6,CREAM);
        double offset=motion.paperOffset();
        double top=13.6,bottom=51.4,left=21,right=171;
        long stride=1;
        while (peak>8*stride) stride*=2;
        int steps=(int)clamp(ceilDiv((long)peak,stride),4L,8L);
        long max=stride*steps;
        for(int i=0;i<=steps;i++) {
            double y=bottom-(bottom-top)*i/steps;
            ink.text(number(max*i/steps),14.8,y,10.6,steps==4?5.45:4.5,CREAM);
        }
        if (!history.isEmpty()) {
            double dx=(right-left)/history.size();
            ink.g.drawManaged(() -> {
                double lastY=bottom-(bottom-top)*min(1,motion.previousCount()/(double)max);
                if (offset>0) trace(ink,left,lastY,left+offset*dx,lastY);
                for(int i=0;i<history.size();i++) {
                    double start=left+(i+offset)*dx;
                    double y=bottom-(bottom-top)*(history.get(i)/(double)max);
                    if (i>0 || offset>0) trace(ink,start,lastY,start,y);
                    trace(ink,start,y,min(right,start+dx+.17),y);
                    lastY=y;
                }
            });
            double tip=bottom-(bottom-top)*InstrumentResponse.bounded(motion.value(motion.layout.get("record")))*peak/max;
            ink.die(PEN,right-.5,tip-3.3,11,6.6);
            ink.die(HALO,right-5,bottom-(bottom-top)*history.getLast()/max-5,10,10);
        }
        ink.die(DRUM,-.6,.15,11.4,67.24);
        ink.die(DRUM,175.3,.15,11.4,67.24);
        ink.pop();
    }

    private static void trace(CabinetInk ink,double x,double y,double a,double b) {
        if(abs(a-x)+abs(b-y)<.01) return;
        double u=min(x,a),v=min(y,b),w=abs(a-x),h=abs(b-y);
        ink.tile(u-1.52,v-1.52,w+3.04,h+3.04,0x1ff77100);
        ink.tile(u-.84,v-.84,w+1.68,h+1.68,0x54ff7500);
        ink.tile(u-.39,v-.39,w+.78,h+.78,0xffffa52b);
        ink.tile(u-.165,v-.24,w+.33,h+.48,0xffffec91);
    }

    void dial(CabinetInk ink,InstrumentMotion motion,Part part,int index,Area area,boolean pocket) {
        dial((InstrumentCanvas)ink,motion,part,index,area,pocket);
    }
}
