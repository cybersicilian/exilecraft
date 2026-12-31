package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.network.chat.Component;

/** A non-modal view of the actual cabinet. Coordinates of all controls come from the same rack
 * layout and SwitchGesture objects as the screen. The two views share no retained UI state. */
final class PlateDesk {
    private static final int BANK_TOP=30;
    private static final List<MachinePage> TABS=List.of(WORK,METERS,CHECKS,TUNE);
    private final LongSupplier clock;
    private final MachineModel model;
    private final CabinetInput input;
    private final InstrumentDeck deck;
    private final List<Hit> hits=new ArrayList<>();
    private final List<Hit> tabs=new ArrayList<>();
    private final java.util.Set<String> fitted=new java.util.HashSet<>();
    private List<MachinePage> order;
    private MachinePage page=WORK;
    private MachinePanel data;
    private PanelMeters meters;
    private Hit selected;
    private double x,y;
    private long lastRender;

    PlateDesk(MachinePanel initial,InstrumentMotion motion,MachineModel model,
              LongSupplier clock,Consumer<MachinePanels.Act> send) {
        this.model=model;
        this.clock=clock;
        input=new CabinetInput(motion,send);
        deck=new InstrumentDeck(input,clock,initial,RackLayout.Bay.PLATE);
        order=deck.order(TABS);
        meters=new PanelMeters(initial);
        data=initial;
    }

    MachinePanel data() { return data; }
    MachinePage page() { return page; }
    InstrumentBook book() { return input.motion.book; }
    HousingBook.Shell shell() { return book().housing().select(data.era(),input.motion.rig.id()); }
    boolean gripped() { return deck.switches.gripped(); }
    void cancel() { deck.leave();input.cancel();hits.clear();tabs.clear();selected=null; }

    void observe(MachinePanel next) {
        if (!data.at().equals(next.at())) return;
        input.motion.accept(next,clock.getAsLong(),false);
        // The work bay contains a subset of the very same physical controls.
        deck.observe(next,page==WORK?TUNE:page);
        order=deck.order(TABS);
        input.sync(next);
        meters=new PanelMeters(next);
        data=next;
        if (page!=WORK && !deck.has(page)) change(WORK);
    }

    private void change(MachinePage next) {
        if (next==page || next!=WORK && !deck.has(next)) return;
        cancel();
        page=next;
        input.motion.sound(InstrumentBook.Event.CLICK,clock.getAsLong());
    }

    private void drawer(int by) {
        if (deck.scroll(page,by)) {
            hits.clear();
            selected=null;
            input.motion.sound(InstrumentBook.Event.CLICK,clock.getAsLong());
        }
    }

    private void head(WorldInk ink) {
        int count=(int)order.stream().filter(t->t==WORK || deck.has(t)).count();
        int index=0;
        for(var tab:order) {
            if (tab!=WORK && !deck.has(tab)) continue;
            int at=14+400*index/count;
            int width=14+400*++index/count-at;
            Area box=new Area(at,11,width,41);
            boolean current=page==tab;
            // Leave an uninterrupted sightline over adjacent buttons at grazing angles.
            double depth=current?(width>=88?7:10.45):12;
            ink.slab(at,13,width-2,37,4,depth,ink.stock.rim(),current?0x281d13:ink.stock.face());
            ink.plane(depth+.4);
            ink.die(current?InstrumentSprite.DOWN:InstrumentSprite.TAB,at,12,width-2,39);
            int colour=current?CREAM:0x321d10;
            Component label=width>=88?tab.label():tab.compact();
            int letters=ink.font.width(label);
            if (width>=88) {
                glyph(ink,at+15,32,2.9,colour,tab.mark.rows(),depth+1);
                ink.text(label,box.cx()+9,32,width-31,14.5,colour);
            } else if (letters<=width-11 || current) {
                CabinetType.pair(ink,label,box.cx()-1,32,width-9,19,colour);
            } else glyph(ink,box.cx()-1,32,3.3,colour,tab.mark.rows(),depth+1);
            tabs.add(new Hit(box,cell(box,tab.label(),tab.description(data),()->change(tab)),null,-1));
        }
        // The unclaimed copper badge is the original empty-hand use route into the full panel.
        ink.plane(7);
        ink.die(InstrumentSprite.TAG,419,13,93,37);
        ink.text(tr("surface.open"),465.5,32,77,14,CREAM);
    }

    private void meter(WorldInk ink,int index,Area box) {
        if (index>=meters.count()) return;
        var part=PlateMotion.gaugePart(input.motion.layout,index);
        PanelMeters.mounted(ink,box,meters.plate(index),part.travel(),input.motion.gauge(index));
        var name=Component.translatable(data.gauges().get(index).label()).append(" · ").append(meters.plate(index).figure());
        Runnable more=deck.has(METERS)?()->change(METERS):null;
        hits.add(new Hit(box,cell(box,name,input.motion.notes.gauge(null,data.gauges().get(index)),more),null,-1));
    }

    private boolean control(WorldInk ink,String name,Area box,long now) {
        var part=deck.switches.control(name);
        if (part==null) return false;
        deck.switches.show(ink,hits,now,part,box);
        return true;
    }
    private void window(WorldInk ink,Area box,List<String> sources,long now) {
        for (String source:sources) {
            if (fitted.contains(source)) continue;
            if (source.startsWith("meter.")) {
                if (!deck.front(ink,box,source.substring(6),hits,this::change)) continue;
            } else if (source.startsWith("control.")) {
                if (!control(ink,source.substring(8),box,now)) continue;
            } else {
                int index=source.charAt(6)-'0';
                if (index>=meters.count()) continue;
                meter(ink,index,box);
            }
            fitted.add(source);
            return;
        }
        stamp(ink,box);
    }

    private void work(WorldInk ink,long now) {
        var motion=input.motion;
        var plan=motion.windows;
        var switches=deck.switches;
        deck.beginFront();
        fitted.clear();
        var glance=data.flow();
        boolean drive=switches.control("drive")!=null;
        boolean two=switches.control("halt")!=null;
        engine(ink,motion.rig,plan.engine(drive),motion.phase(),motion.moving(),stocked(glance.in()),stocked(glance.out()),
                InstrumentMotion.fault(data));
        window(ink,plan.first(),plan.upper(),now);
        window(ink,plan.second(),plan.lower(),now);
        if (drive) {
            window(ink,plan.feed(),plan.auxiliary(),now);
            control(ink,"drive",plan.stroke(),now);
        }
        if (!control(ink,"run",plan.run(two),now)) window(ink,plan.run(two),plan.end(),now);
        if (two) control(ink,"halt",plan.stop(),now);
    }

    private static boolean stocked(List<MachinePanel.Buffer> items) {
        for (var v:items) if (!v.stack().isEmpty() || v.fill()>0) return true;
        return false;
    }

    private void stamp(WorldInk ink,Area box) {
        ink.recess(box);
        ink.die(RackSprite.FASCIA,box.x(),box.y(),box.w(),box.h());
        var state=data.state();
        lamp(ink,box.cx(),box.cy()-14,state.kind(),1.25);
        ink.plane(15);
        ink.text(InstrumentMotion.status(data),box.cx(),box.cy()+25,box.w()-10,14,CREAM);
    }

    void draw(WorldInk ink,double px,double py) {
        var motion=input.motion;
        long now=clock.getAsLong();
        lastRender=now;
        ink.mount(shell());
        ink.style(motion.style);
        motion.notes.observe(data);
        motion.advance(now);
        deck.advance(now);
        tabs.clear();
        hits.clear();
        cabinet(ink,data.era(),data.state().kind(),motion.progress(),true);
        head(ink);
        if (page==WORK) work(ink,now);
        else {
            ink.push(0,BANK_TOP,1,1);
            deck.draw(ink,page,hits,model,port->WorksBeam.showPart(port.at()),()->WorksBeam.showPart(data.at()),
                    px,py-BANK_TOP,this::drawer);
            ink.pop();
        }
        point(px,py);
        if (selected!=null) {
            ink.plane(31);
            ink.push(0,shift(),1,1);
            ink.focus(selected.area());
            ink.pop();
        }
        var why=data.state().why();
        var label=selected!=null ? selected.cell().name() : data.name();
        Component line=selected!=null ? selected.cell().hint() : why.getString().isBlank()?null:why;
        if (page==WORK && selected==null && !InstrumentMotion.fault(data)) {
            var study=motion.notes.forDevice("work");
            if (study!=null) line=study;
        }
        if (line==null || line.getString().isBlank()) line=tr("surface.help");
        ink.plane(9.55);
        CabinetType.footer(ink,label,line);
    }

    private int shift() { return page==WORK || tabs.contains(selected)?0:BANK_TOP; }

    /** Project again at press and release so a stale hover target can never receive the next click. */
    private void point(double px,double py) {
        selected=null;
        x=px;
        y=py;
        for (var tab:tabs) if (tab.over(px,py)) { selected=tab;return; }
        y-=page==WORK?0:BANK_TOP;
        for(var hit:hits) if (hit.over(x,y)) { selected=hit;return; }
    }

    boolean press(double u,double v) {
        if (clock.getAsLong()-lastRender>350) return false;
        point(u,v);
        if (selected==null) return false;
        if (deck.switches.press(selected,0,x,y)) return true;
        var click=selected.cell().click();
        if (click==null) return false;
        click.run();
        return true;
    }
    void drag(double u,double v,boolean end,boolean coarse) {
        if (!gripped()) return;
        if (end) deck.switches.release(0,u,v-(page==WORK?0:BANK_TOP),coarse);
        else deck.switches.drag(0,u,v-(page==WORK?0:BANK_TOP),coarse);
    }
    boolean wheel(double u,double v,int by,boolean coarse) {
        point(u,v);
        if (selected==null || gripped()) return false;
        if (deck.switches.wheel(selected,by,coarse)) return true;
        if (by<0 && selected.cell().right()!=null) {
            selected.cell().right().run();
            return true;
        }
        return false;
    }
}
