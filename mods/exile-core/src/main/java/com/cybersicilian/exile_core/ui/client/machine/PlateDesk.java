package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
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
import com.cybersicilian.exile_core.multiblock.panel.PanelPages.Bank;
import com.cybersicilian.exile_core.multiblock.panel.PanelPages.View;
import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.network.chat.Component;

/** A non-modal view of the actual cabinet. Coordinates of all controls come from the same rack
 * layout and SwitchGesture objects as the screen. The two views share no retained UI state. */
final class PlateDesk {
    private static final int BANK_TOP=30+PlateKeys.SUB_HEIGHT;
    private static final List<MachinePage> TABS=List.of(WORK,METERS,CHECKS,TUNE);
    private final LongSupplier clock;
    private final MachineModel model;
    private final CabinetInput input;
    private final InstrumentDeck deck;
    private final List<Hit> hits=new ArrayList<>();
    private final List<Hit> tabs=new ArrayList<>();
    private FaceLayout workFace;
    private List<MachinePage> order=List.of();
    private List<PlateKeys> keys=List.of();
    private final EnumMap<PlateGroup,MachinePage> last=new EnumMap<>(PlateGroup.class);
    private MachinePage renderedPage;
    private MachinePage page=WORK;
    private MachinePanel data;
    private PanelMeters meters;
    private final FaceGlass glass;
    private Hit selected;
    private boolean linked;
    private double x,y;
    private long lastRender;
    final GripPlane contacts=new GripPlane();

    private final int extra,bankTop;

    PlateDesk(MachinePanel initial,InstrumentMotion motion,MachineModel model,
              LongSupplier clock,Consumer<MachinePanels.Act> send) {
        this(initial,motion,model,clock,send,null);
    }

    PlateDesk(MachinePanel initial,InstrumentMotion motion,MachineModel model,
              LongSupplier clock,Consumer<MachinePanels.Act> send,PanelShape placement) {
        extra=height(placement)-H;
        bankTop=BANK_TOP+(extra>0?BatchReadout.HEIGHT:0);
        this.model=model;
        this.clock=clock;
        input=new CabinetInput(motion,send);
        glass=motion.glass;
        deck=new InstrumentDeck(input,clock,initial,extra==0?RackLayout.Bay.PLATE:RackLayout.Bay.TALL);
        navigation();
        meters=new PanelMeters(initial);
        data=initial;
        fitWork();
    }

    /** A new sightline can start at the local task without playing a click or sending an action.
     * A refresh on the same controller always leaves the user's current tab alone. */
    void approach(PanelShape shape) {
        if (shape!=null && shape.joined()) return;
        var chosen=input.motion.windows.displays().first(shape,order);
        if (chosen!=WORK && deck.has(chosen)) {
            deck.leave();
            page=chosen;
        }
    }

    private Consumer<View> remember = ignored -> {};

    List<Bank> banks() {
        var banks=new ArrayList<Bank>();
        banks.add(new Bank(WORK.name(),1));
        if (order.contains(TUNE) && deck.has(TUNE)) banks.add(new Bank(TUNE.name(),max(1,deck.count(TUNE))));
        for (var tab:order) if (tab!=WORK && tab!=TUNE && deck.has(tab))
            banks.add(new Bank(tab.name(),max(1,deck.count(tab))));
        return List.copyOf(banks);
    }

    void open(View view,Consumer<View> onChoice) {
        remember=onChoice;
        for (var tab:order) if (tab.name().equals(view.id()) && (tab==WORK || deck.has(tab))) {
            page=tab;
            if (tab!=WORK && deck.index(tab)!=view.drawer()) deck.scroll(tab,view.drawer()-deck.index(tab));
            return;
        }
    }

    private void keep() { remember.accept(new View(page.name(),page==WORK ? 0 : deck.index(page))); }

    MachinePanel data() { return data; }
    MachinePage page() { return page; }
    InstrumentBook book() { return input.motion.book; }
    HousingBook.Shell shell() { return book().housing().select(data.era(),input.motion.rig.id()); }
    boolean gripped() { return deck.switches.gripped(); }
    void cancel() { contacts.clear();deck.leave();input.cancel();hits.clear();tabs.clear();selected=null; }

    void observe(MachinePanel next) {
        if (!data.at().equals(next.at())) return;
        input.motion.accept(next,clock.getAsLong(),false);
        // The work bay contains a subset of the very same physical controls.
        deck.observe(next,page==WORK?TUNE:page);
        navigation();
        input.sync(next);
        meters=new PanelMeters(next);
        data=next;
        fitWork();
        if (page!=WORK && !deck.has(page)) {
            cancel();
            page=WORK;
        }
    }

    private void change(MachinePage next) {
        if (next==page || next!=WORK && !deck.has(next)) return;
        cancel();
        page=next;
        keep();
        input.motion.sound(InstrumentBook.Event.CLICK,clock.getAsLong());
    }

    private void drawer(int by) {
        if (deck.scroll(page,by)) {
            keep();
            hits.clear();
            selected=null;
            input.motion.sound(InstrumentBook.Event.CLICK,clock.getAsLong());
        }
    }

    private void navigation() {
        var next=deck.order(TABS).stream().filter(t->t==WORK || deck.has(t)).toList();
        if (!next.equals(order)) {
            order=next;
            keys=List.of();
        }
    }

    private void head(WorldInk ink) {
        if (keys.isEmpty() || renderedPage!=page) {
            renderedPage=page;
            last.put(PlateGroup.of(page),page);
            keys=PlateKeys.cut(ink.font::width,order,page,last);
        }
        for(var key:keys) {
            key.draw(ink);
            var tab=key.tab();
            var hit=key.hit();
            tabs.add(new Hit(hit,cell(hit,key.label(),tab.description(data),()->change(tab)),null,-1));
        }
        // The unclaimed copper badge is the original empty-hand use route into the full panel.
        ink.plane(7);
        ink.die(InstrumentSprite.TAG,434,13,78,37);
        ink.lettering(tr("surface.open"),473,31.5,62,12.8,CREAM,false);
    }

    private void fitWork() {
        var next=WorkFace.resolve(input.motion.windows,meters.count(),
                key->deck.switches.control(key)!=null,deck::mountable,SightRail.mask(data.gauges())).expand(extra);
        if(workFace!=null && !workFace.equals(next) && page==WORK)cancel();
        if(!next.equals(workFace))workFace=next;
    }

    private void meterHit(FaceLayout.Pocket p) {
        int index=p.channel();
        Area box=p.box();
        var dial=meters.plate(index);
        var type=p.style()==FaceLayout.Style.REGISTER?"output":FittingNames.type(data.gauges().get(index));
        var name=FittingNames.join(input.motion.notes.name(type,dial.name()),
                Component.literal(dial.figure()));
        var sight=glass.get(p);
        if(sight!=null && input.motion.notes.name(type,null)!=null)
            name=FittingNames.join(name,sight.medium().name());
        Runnable more=deck.inspect(p.inspect(),index,this::change);
        hits.add(new Hit(box,cell(box,name,input.motion.notes.gauge(null,data.gauges().get(index)),more),null,-1));
    }

    private boolean station(WorldInk ink,long now) {
        var handles=deck.switches;
        var spec=input.motion.windows.displays();
        var controls=ConsoleStation.pick(spec,handles::control);
        if(controls.isEmpty()) return false;
        linked=ink.close && StationLink.paired(controls);
        deck.beginFront();
        ConsoleStation.draw(ink,data.era(),controls,(h,plane)->{
            contacts.track(ink,h,plane);
            handles.station(ink,hits,h,plane,now);
        });
        return true;
    }

    private void operate(WorldInk ink,FaceLayout face,long now,double px,double py) {
        var motion=input.motion;
        var handles=deck.switches;
        ink.shared=true;
        FaceInstruments.bed(ink,face,data.era(),motion.rig,handles.control("drive"));
        for(var p:face.pockets()) {
            var box=p.box();
            if(p.style()==FaceLayout.Style.APERTURE) {
                var flow=data.flow();
                engine(ink,motion.rig,box,motion.phase(),motion.moving(),MachineDrive.stocked(flow.in()),
                        MachineDrive.stocked(flow.out()),InstrumentMotion.fault(data),motion.heating(),glass);
                inspection(box,p.inspect(),px,py);
            } else if(p.style()==FaceLayout.Style.METER) {
                if(!deck.front(ink,box,p.source().substring(6),hits,this::change))FaceInstruments.blank(ink,box);
            } else if(p.style()==FaceLayout.Style.CONTROL) {
                var h=handles.control(p.id());
                if(h==null) { FaceInstruments.blank(ink,box); continue; }
                var plane=FaceInstruments.seat(ink,h,box);
                contacts.track(ink,h,plane);
                handles.station(ink,hits,h,plane,now);
            } else if (p.channel()<0) {
                var in=data.flow().in();
                if(!InstrumentMotion.crank(data) || in.isEmpty()) { FaceInstruments.blank(ink,box); continue; }
                var bed=in.getFirst();
                FaceInstruments.meter(ink,p,null,null,bed.fill(),null,now);
                hits.add(new Hit(box,cell(box,motion.notes.name("load",tr("dial.load")),bed.hover(),deck.inspect(p.inspect(),-1,this::change)),null,-1));
            } else {
                int i=p.channel();
                if(i>=meters.count()) { FaceInstruments.blank(ink,box); continue; }
                FaceInstruments.meter(ink,p,meters.plate(i),PlateMotion.gaugePart(motion.layout,i).travel(),
                        motion.gauge(i),glass,now);
                meterHit(p);
            }
        }
        ink.shared=false;
    }

    private void inspection(Area box,String inspect,double px,double py) {
        var notes=input.motion.notes;
        var state=InstrumentMotion.status(data);
        var part=box.has(px,py)?DriveInspection.of(input.motion,data).through(box,true,Double.NaN,px,py):"work";
        var title=notes.name(part,state);
        var help=InstrumentMotion.fault(data)?data.state().why():notes.forDevice("work");
        Runnable more=InstrumentMotion.fault(data)?null:deck.inspect(inspect,-1,this::change);
        if(more==null && deck.has(CHECKS))more=()->change(CHECKS);
        hits.add(new Hit(box,cell(box,title,help,more),null,-1));
    }

    private void work(WorldInk ink,long now,double px,double py) {
        deck.beginFront();
        operate(ink,workFace,now,px,py);
    }

    void draw(WorldInk ink,double px,double py) {
        var motion=input.motion;
        long now=clock.getAsLong();
        contacts.clear();
        lastRender=now;
        linked=false;
        ink.mount(shell());
        ink.style(motion.style);
        motion.notes.observe(data);
        motion.advance(now);
        deck.advance(now);
        tabs.clear();
        hits.clear();
        ink.energized=InstrumentMotion.running(data);
        if (ink.shape!=null && ink.shape.joined()) {
            deck.beginFront();
            ConsoleFace.operate(ink,data,motion,deck.switches,hits,now,contacts);
            point(px,py);
            if (selected!=null) {
                ink.plane(31);
                ink.focus(selected.area());
            }
            return;
        }
        cabinet(ink,data.era(),data.state().kind(),motion.progress(),true);
        head(ink);
        if (extra>0) BatchReadout.draw(ink,55+(page==WORK?0:PlateKeys.SUB_HEIGHT),data,motion.progress());
        if (page==WORK) {
            if(!ink.console() || !station(ink,now))work(ink,now,px,py);
        }
        else {
            ink.push(0,bankTop,1,1);
            deck.draw(ink,page,hits,model,port->WorksBeam.showPart(port.at()),()->WorksBeam.showPart(data.at()),
                    px,py-bankTop,this::drawer);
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
        // The product has its own permanent line. Leave the inspection strip for context.
        if (extra>0 && InstrumentMotion.running(data) && (data.recipe().batch()==null ||
                why.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t &&
                        t.getKey().equals(MachineRows.KEY+"reading.making"))) why=InstrumentMotion.status(data);
        var label=selected!=null ? selected.cell().name() : data.name();
        Component line=selected!=null ? selected.cell().hint() : why.getString().isBlank()?null:why;
        if (page==WORK && selected==null && !InstrumentMotion.fault(data)) {
            var part=linked?StationLink.inspect(px,py):null;
            var name=part==null?null:motion.notes.name(part,null);
            if(name!=null)label=name;
            else {
                var study=motion.notes.forDevice("work");
                if (study!=null) line=study;
            }
        }
        if (line==null || line.getString().isBlank()) line=tr("surface.help");
        ink.plane(9.55);
        int footer=ink.console()?ConsoleFace.FOOT:extra==0?0:extra+7;
        if (footer!=0) ink.push(0,footer,1,1);
        CabinetType.footer(ink,label,line);
        if (footer!=0) ink.pop();
    }

    private int shift() { return page==WORK || tabs.contains(selected)?0:bankTop; }

    /** Project again at press and release so a stale hover target can never receive the next click. */
    private void point(double px,double py) {
        selected=null;
        x=px;
        y=py;
        for (var tab:tabs) if (tab.over(px,py)) { selected=tab;return; }
        y-=page==WORK?0:bankTop;
        for(var hit:hits) if (hit.over(x,y)) { selected=model.pointed(hit,x,y);return; }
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
        if (end) deck.switches.release(0,u,v-(page==WORK?0:bankTop),coarse);
        else deck.switches.drag(0,u,v-(page==WORK?0:bankTop),coarse);
    }
    boolean wheel(double u,double v,int by,boolean coarse) {
        if (clock.getAsLong()-lastRender>350) return false;
        point(u,v);
        if (selected==null || gripped()) return false;
        if (deck.switches.wheel(selected,by,coarse)) return true;
        if (page!=WORK && !tabs.contains(selected) && deck.onModel(x,y) && model.cycle(data,-by)) {
            input.motion.sound(InstrumentBook.Event.CLICK,clock.getAsLong());
            return true;
        }
        if (by<0 && selected.cell().right()!=null) {
            selected.cell().right().run();
            return true;
        }
        return false;
    }
}
