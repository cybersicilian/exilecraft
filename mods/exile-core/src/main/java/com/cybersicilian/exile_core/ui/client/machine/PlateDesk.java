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
        meters=new PanelMeters(initial);
        data=initial;
    }

    MachinePanel data() { return data; }
    MachinePage page() { return page; }
    InstrumentBook book() { return input.motion.book; }
    boolean gripped() { return deck.switches.gripped(); }
    void cancel() { deck.leave();input.cancel();hits.clear();tabs.clear();selected=null; }

    void observe(MachinePanel next) {
        if (!data.at().equals(next.at())) return;
        input.motion.accept(next,clock.getAsLong(),false);
        // The work bay contains a subset of the very same physical controls.
        deck.observe(next,page==WORK?TUNE:page);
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
        int at=14;
        for(var tab:TABS) {
            if (tab!=WORK && !deck.has(tab)) continue;
            Area box=new Area(at,11,100,41);
            boolean current=page==tab;
            double depth=current?7:12;
            ink.slab(at,13,98,37,4,depth,ink.stock.rim(),current?0x281d13:ink.stock.face());
            ink.plane(depth+.4);
            ink.die(current?InstrumentSprite.DOWN:InstrumentSprite.TAB,at,12,98,39);
            int colour=current?CREAM:0x321d10;
            glyph(ink,at+17,32,3.2,colour,tab.mark.rows(),depth+1);
            ink.text(tab.label(),at+60,32,65,14.5,colour);
            tabs.add(new Hit(box,cell(box,tab.label(),tab.description(data),()->change(tab)),null,-1));
            at+=100;
        }
        // The unclaimed copper badge is the original empty-hand use route into the full panel.
        ink.plane(7);
        ink.die(InstrumentSprite.TAG,419,13,93,37);
        ink.text(tr("surface.open"),465.5,32,77,14,CREAM);
    }

    private void meter(WorldInk ink,int index,Area box) {
        if (index>=meters.count()) return;
        ink.recess(box);
        ink.die(RackSprite.FASCIA,box.x(),box.y(),box.w(),box.h());
        var face=new Area(box.x()+5,box.y()+3,box.w()-10,box.h()-7);
        meters.dial(ink,input.motion,input.motion.layout.get("gauge."+index),index,face,true);
        ink.pane(face.x()+10,face.y()+11,face.w()-20,face.h()-24,ink.depth()+.77);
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
    private boolean control(WorldInk ink,Area box,long now,String... names) {
        for(var key:names) if (control(ink,key,box,now)) return true;
        return false;
    }

    private void work(WorldInk ink,long now) {
        var motion=input.motion;
        var switches=deck.switches;
        switches.beginFront();
        var glance=data.flow();
        boolean drive=switches.control("drive")!=null;
        boolean two=switches.control("halt")!=null;
        boolean canRun=switches.control("run")!=null;
        var motor=drive?new Area(130,60,256,120):ENGINE;
        engine(ink,motion.rig,motor,motion.phase(),motion.moving(),stocked(glance.in()),stocked(glance.out()),
                InstrumentMotion.fault(data));
        if (meters.count()>0) meter(ink,0,UPPER);
        else if (!control(ink,UPPER,now,"feed","lock","plan","vent","pace","ignition")) stamp(ink,UPPER);
        if (!control(ink,LOWER,now,"redstone","direction","eject","press","take")) {
            if (meters.count()>1) meter(ink,1,LOWER);
            else stamp(ink,LOWER);
        }
        if (drive) {
            if (!control(ink,new Area(130,180,128,121),now,"eject","feed_rate","take_size")) stamp(ink,new Area(130,180,128,121));
            control(ink,"drive",STROKE,now);
        }
        if (two) {
            control(ink,"run",new Area(388,60,128,120),now);
            control(ink,"halt",new Area(388,180,128,121),now);
        } else if (canRun) control(ink,"run",HANDLE,now);
        else if (meters.count()>1 && switches.control("direction")!=null) meter(ink,1,new Area(388,118,128,128));
        else stamp(ink,HANDLE);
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
        ink.plane(16);
        var sentences=line.getString();
        int split=sentences.lastIndexOf('\n');
        if (split>0) {
            ink.text(label,288,314,434,14.1,CREAM);
            ink.text(sentences.substring(0,split).replace('\n',' '),288,330,432,12.7,LETTER);
            ink.text(sentences.substring(split+1),288,346,432,12.9,LIT);
        } else {
            ink.text(label,288,320,434,16.8,CREAM);
            ink.text(line,288,341,432,14.5,LETTER);
        }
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
