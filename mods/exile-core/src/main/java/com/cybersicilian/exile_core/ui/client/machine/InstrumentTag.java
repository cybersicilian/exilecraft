package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware.*;
import static com.cybersicilian.exile_core.ui.client.machine.FittingNames.join;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.DisplayKeys;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import com.cybersicilian.exile_core.multiblock.panel.DisplayView;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import net.minecraft.network.chat.Component;

/** One object under the pointer. It contains no source address, handler,
 * inventory or server action. A failed skill check can only remove its gloss. */
record InstrumentTag(String id,String device,Component purpose,Component value,boolean warning) {
    record Label(Component name,Component line,boolean warning,Component narration) {}

    Label read(StudyBook studies,Era era,String plan,PanelKnowledge who) {
        var part=FittingNames.lookup(studies,device,era,plan,who);
        var title=join(purpose,part);
        if(title==null) return null;
        // The scale already has its own engraved quantity and medium. Name
        // the piece on sight, keep the full reading available to narration.
        if(id.startsWith("gauge.") || device.equals("cycle") || device.equals("graduation"))
            return new Label(part,null,warning,join(title,value));
        if(device.equals("bus")) return new Label(part,null,warning,join(title,value));
        return new Label(title,value,warning,join(title,value));
    }

    private static Component tr(String id,Object... args) {
        return Component.translatable("exile_core.display."+id,args);
    }

    private static InstrumentTag gauge(Plate plate,PlateMotion m,int i) {
        var gauge=plate.gauges().get(i);
        var dial=m.scale(i,gauge);
        return new InstrumentTag("gauge."+i,FittingNames.type(gauge),dial.name(),Component.literal(dial.figure()),false);
    }

    private static InstrumentTag contact(boolean input,boolean known,int stock) {
        String id=input?"contact_in":"contact_out";
        boolean present=(stock&(input?IN:OUT))!=0;
        return new InstrumentTag(id,id,tr(input?"input":"output"),
                tr(!known?"unreported":present?"present":"absent"),false);
    }

    private static InstrumentTag status(DisplayReading.Operating state) {
        return new InstrumentTag("pilot","pilot",tr("state."+state.id()),null,state.alert());
    }

    private static InstrumentTag scale(double fraction,int ticks,boolean rail) {
        String id=rail?"graduation":"cycle";
        Component amount=Component.literal(round(100*clamp(fraction,0,1))+"%");
        if(ticks>0) amount=join(amount,tr("duration.seconds",java.math.BigDecimal.valueOf(ticks*5L,2)
                .stripTrailingZeros().toPlainString()));
        return new InstrumentTag(id,id,tr("cycle"),amount,false);
    }

    /** Use the exact local switch footprints before considering anything behind them. */
    static InstrumentTag receiver(DisplayMotion d,DisplayKeys.Point point) {
        double x=point.x(),y=point.y();
        var v=d.view;
        var link=v.link();
        var r=link.reading();
        for(var key:d.wires) if(key.hits(x,y)) {
            var select=tr("channel."+key.value().id());
            return new InstrumentTag("wire."+key.value().id(),"wire_key",tr("bus"),
                    v.tuning().channel()==key.value()?select:tr("tune",select),false);
        }
        for(var key:d.pages) if(key.hits(x,y)) {
            var page=key.value();
            var title=page.index()<0?tr("page."+page.id()):d.motion.scale(page.index(),
                    d.plate.gauges().get(page.index())).name();
            boolean current=v.tuning().page()==page;
            return new InstrumentTag("key."+page.id(),"page_key",
                    page==Page.AUTO?tr("return"):current?title:tr("choose",title),
                    current && page!=Page.AUTO?tr("pinned"):null,false);
        }
        var part=DisplayKeys.part(v,point,!d.pages.isEmpty());
        if(v.face()==DisplayView.Face.OFF) {
            var code=r==null?link.status().id():"missing";
            return new InstrumentTag(code,"link",tr(code),tr("help."+code),true);
        }
        switch(part) {
            case INPUT,OUTPUT -> { return contact(part==DisplayKeys.Part.INPUT,true,r.stock()); }
            case CLOCK,SCALE -> { return scale(d.stroke(),r.drive().period(),part==DisplayKeys.Part.SCALE); }
            case STATE -> { return status(r.operation()); }
            case DIAL -> { return gauge(d.plate,d.motion,v.page().index()); }
            case TAP -> {
                int i=v.page().index();
                Component title=i>=0?d.motion.scale(i,d.plate.gauges().get(i)).name():tr("page."+v.page().id());
                return new InstrumentTag("tap","signal",title,tr("signal_strength",v.analog()),false);
            }
            case NONE -> {}
        }
        boolean compact=!d.pages.isEmpty();
        if (y<0 && y>=-62 && v.leader())
            return new InstrumentTag("terminal","link",tr("connect",tr("channel."+link.tuned().id())),tr("help.channel"),false);
        if (y< -68 || y>445 || x<0 || x>528 || min(x,528-x)<112 || y>=294 && compact)
            return new InstrumentTag("bus","bus",null,tr("connect",tr("channel."+link.tuned().id())),false);
        return new InstrumentTag("page","link",tr("page."+v.page().id()),tr("help.page"),false);
    }

    /** A follower on a modular cabinet does not turn into an operator when inspected. */
    static InstrumentTag passive(Plate plate,PlateMotion m,DisplayKeys.Point point) {
        var bay=m.book.windows().forRig(m.rig.id()).displays().bay(m.tileIndex);
        double x=point.x(), y=point.y();
        int n=plate.gauges().size();
        switch(bay) {
            case DRIVE -> {
                if(y>=370) return scale(m.progress(),0,true);
                var skin=m.book.housing().select(plate.era(),m.rig.id()).skin();
                var box=ConsoleFace.driveBox(skin);
                if(box.has(x,y)) {
                    String key=DriveInspection.of(m,plate,skin).through(box,true,Double.NaN,x,y);
                    return new InstrumentTag(key,key,null,null,false);
                }
            }
            case GAUGES -> {
                var sight=SightRail.tag(plate,m,x,y);
                if(sight!=null)return sight;
                for(int i=0;i<n;i++) {
                    var box=ConsoleFace.dialBox(n,i);
                    if(x>=box.x()-10 && x<=box.end()+10 && y>=box.y()-5 && y<=box.bottom()+5)
                        return gauge(plate,m,i);
                }
                if(n==0) return status(DisplayReading.from("",plate).operation());
            }
            case STOCK -> {
                if(y<325 && x>=40 && x<490) {
                    int flag=x<264?IN:OUT;
                    var g=plate.glance();
                    return contact(flag==IN,(g.hardware().readings()&flag)!=0||(g.load()&flag)!=0,g.load());
                }
            }
            case CYCLE -> { return scale(m.progress(),0,false); }
            case STATE -> { return status(DisplayReading.from("",plate).operation()); }
            case VENT -> { return null; }
        }
        return null;
    }
}
