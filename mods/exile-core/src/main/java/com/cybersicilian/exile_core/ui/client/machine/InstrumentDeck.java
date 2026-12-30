package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentRack.Face;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentRack.Page;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Panel;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.network.chat.Component;

/** Reconcile by stable resource ID, retaining inertia, recorder positions and the player's place on refresh. */
final class InstrumentDeck {
    final SwitchBoard switches;
    private final InstrumentMotion motion;
    private final ServiceRack service;
    private final RackLayout.Bay bay;
    private final Map<String,MeterMotion> dials=new HashMap<>();
    private final Map<String,Integer> offsets=new HashMap<>();
    private final Map<MachinePage,Panel<MeterMotion>> panels=new HashMap<>();
    private final Map<MachinePage,List<MeterMotion>> entries=new HashMap<>();
    private final LongSupplier clock;
    private long previous;
    private Area finder;
    private final java.util.Set<MeterMotion> front=new java.util.HashSet<>();
    private MachinePanel snapshot;

    InstrumentDeck(CabinetInput input,LongSupplier clock,MachinePanel panel) {
        this(input,clock,panel,RackLayout.Bay.SCREEN);
    }
    InstrumentDeck(CabinetInput input,LongSupplier clock,MachinePanel panel,RackLayout.Bay bay) {
        this.bay=bay;
        this.motion=input.motion;
        this.service=new ServiceRack(input,bay);
        switches=new SwitchBoard(motion,clock,input.send,bay);
        this.clock=clock;
        previous=clock.getAsLong();
        observe(panel,WORK);
    }

    void observe(MachinePanel p,MachinePage visible) {
        long now=clock.getAsLong();
        snapshot=p;
        switches.observe(p,visible.controls());
        var readings=new HashMap<String,MeterMotion>();
        entries.put(METERS,new ArrayList<>());
        entries.put(CHECKS,new ArrayList<>());
        for(var dial:motion.gauges) {
            var s=MeterSample.get(dial,p);
            if (s==null) continue;
            var part=dials.get(dial.id());
            MachinePage tab=dial.page()==Page.METERS?METERS:CHECKS;
            if (part==null) part=new MeterMotion(motion,s,now);
            else part.accept(s,now,visible==tab && shown(part,tab) || front.contains(part));
            readings.put(dial.id(),part);
            entries.get(tab).add(part);
        }
        dials.clear();
        dials.putAll(readings);
        service.observe(p,dials,switches);
        for (var tab:entries.keySet()) arrange(tab,index(tab));
    }

    private boolean shown(MeterMotion m,MachinePage tab) {
        if (panels.get(tab)!=null) for(var mount:panels.get(tab).entries()) if(mount.value()==m) return true;
        return false;
    }
    private void arrange(MachinePage tab,int page) {
        if (tab==TUNE) switches.arrange(page);
        else if (tab.service!=null) service.arrange(tab,page);
        else panels.put(tab,RackLayout.arrange(entries.get(tab),m->m.sample.dial().span(),page,bay,motion.windows.grid(bay)));
        finder=null;
    }
    private int index(MachinePage tab) {
        if (tab==TUNE) return switches.page();
        if (tab.service!=null) return service.panel(tab).page();
        return panels.get(tab)==null?0:panels.get(tab).page();
    }
    private int count(MachinePage tab) { return tab==TUNE?switches.pages():tab.service!=null?service.panel(tab).pages():panels.get(tab).pages(); }
    boolean has(MachinePage tab) { return tab==TUNE?switches.exists():tab.service!=null?service.has(tab):!entries.get(tab).isEmpty(); }
    boolean scroll(MachinePage tab,int by) {
        int i=index(tab);
        int target=clamp(i+by,0,count(tab)-1);
        if (target==i) return false;
        leave();
        arrange(tab,target);
        return true;
    }
    void advance(long now) {
        double dt=clamp(now-previous,0L,125L)*.001;
        previous=now;
        switches.advance(dt,now);
        for (var d:dials.values()) d.advance(dt,now);
    }
    void beginFront() { front.clear(); switches.beginFront(); }
    void leave() { front.clear();switches.leave();finder=null; }
    boolean onModel(double x,double y) { return finder!=null && finder.has(x,y); }

    void draw(InstrumentCanvas ink,MachinePage page,List<Hit> hits,MachineModel model,
              Consumer<MachinePanel.Port> locate,Runnable controller,double x,double y,Consumer<Integer> slide) {
        finder=null;
        var region=bay;
        if (page==TUNE) switches.draw(ink,hits,clock.getAsLong());
        else if (page.service!=null) {
            beginFront();
            region=service.bay(page);
            for (var mount:service.panel(page).entries()) {
                var item=mount.value();
                var source=item.source();
                switch(source.kind()) {
                    case METER -> {
                        var part=dials.get(source.key());
                        front.add(part);
                        drawMeter(ink,mount.tile(),part,hits,model,locate,controller,x,y);
                    }
                    case CONTROL -> switches.show(ink,hits,clock.getAsLong(),switches.control(source.key()),mount.tile());
                    default -> service.draw(ink,page,mount.tile(),item,hits,locate);
                }
            }
        } else for (var mount:panels.get(page).entries())
            drawMeter(ink,mount.tile(),mount.value(),hits,model,locate,controller,x,y);
        if (count(page)>1) {
            var a=new Area(220,region.footer(),88,18);
            ink.die(InstrumentSprite.TAG,a);
            ink.text(tr("dial.page",index(page)+1,count(page)),a.cx(),a.cy(),69,8.2,CabinetInk.CREAM);
            for(int dir:new int[]{-1,1}) if (index(page)+dir>=0 && index(page)+dir<count(page)) {
                var area=new Area(244+dir*67,region.footer(),40,18);
                ink.die(InstrumentSprite.TAB,area);
                RackPlate.arrow(ink,area.cx(),area.cy()-.9,10,dir<0?180:0,0x391c0c);
                hits.add(new Hit(area,cell(area,tr(dir<0?"dial.earlier":"dial.later"),null,()->slide.accept(dir)),null,-1));
            }
        }
    }

    private void drawMeter(InstrumentCanvas ink,Area tile,MeterMotion part,List<Hit> hits,MachineModel model,
                           Consumer<MachinePanel.Port> locate,Runnable controller,double x,double y) {
        var s=part.sample;
        var plane=Plane.fit(tile,s.dial().scale());
        Face face=s.dial().face();
        if (face==Face.PORT_FINDER) {
            model(ink,plane,model,hits,part,locate,controller,x,y);
            return;
        }
        int n=CheckArt.count(s);
        int offset=3*floorMod(offsets.getOrDefault(s.dial().id(),0),max(1,ceilDiv(n,3)));
        var caption=s.caption();
        if(n>3) caption=tr("dial.subpage",caption,1+offset/3,ceilDiv(n,3));
        RackPlate.print(ink,tile,s.title(),caption,s.warning()?0xffae66:CabinetInk.CREAM);
        RackPlate.annotation(ink,tile,motion.notes.forDevice(face.id()));
        plane.enter(ink);
        if (face.measurement()) MeterArt.draw(ink,part);
        else CheckArt.draw(ink,part,offset);
        ink.pop();
        ink.glass(tile,face);
        if (face==Face.HISTORY) samples(hits,s,plane);
        Component name=s.title().copy().append(" · ").append(s.caption());
        if (part.medium.known() || face==Face.TANK)
            name=name.copy().append(" · ").append(part.medium.name());
        var hint=motion.notes.with(CheckArt.describe(s,offset),face.id());
        Runnable next=n>3?()->cycle(s,1):null;
        Runnable previous=n>3?()->cycle(s,-1):null;
        var c=new Cell(tile.w(),name,hint,next,previous,null,CabinetInput.PRINTED);
        hits.add(new Hit(tile,c,null,-1));
    }

    private void cycle(MeterSample sample,int order) {
        int pages=ceilDiv(CheckArt.count(sample),3);
        offsets.compute(sample.dial().id(),(k,v)->floorMod((v==null?0:v)+order,max(1,pages)));
        motion.sound(sample.dial(),clock.getAsLong());
    }

    private void samples(List<Hit> hits,MeterSample s,Plane plane) {
        var chart=new PanelMeters(snapshot);
        int n=snapshot.record().size();
        for(int i=0;i<n;i++) {
            var box=plane.box(10+79.*i/n,10,79./n,40);
            hits.add(new Hit(box,cell(box,chart.sample(i),motion.notes.with(s.help(),"history"),null),null,-1));
        }
    }

    private void model(InstrumentCanvas ink,Plane plane,MachineModel model,List<Hit> hits,MeterMotion meter,
                       Consumer<MachinePanel.Port> locate,Runnable controller,double x,double y) {
        var s=meter.sample;
        boolean hasResources=s.panel().signals().contents().stream().anyMatch(c->c.port()>=0);
        finder=hasResources?plane.box(1,1,72,58):plane.box(9,1,82,58);
        model.add(finder,snapshot,hits,x,y,locate,controller);
        var port=model.port(snapshot);
        var type=PortTable.type(port);
        var name=port.face()==null?type:tr("face."+port.face().getSerializedName());
        var caption=tr("dial.connection",name,tr("mode."+PortTable.mode(port)));
        RackPlate.print(ink,plane.tile(),s.title(),caption,CabinetInk.CREAM);
        RackPlate.annotation(ink,plane.tile(),motion.notes.forDevice("port_finder"));
        if (ink instanceof CabinetInk gui) model.draw(gui,finder,motion,snapshot,port.at());
        else model.diagram(ink,finder,snapshot,port.at());
        if (hasResources) {
            int index=snapshot.ports().indexOf(port);
            int count=0;
            plane.enter(ink);
            for (var channel:snapshot.signals().contents()) {
                if (channel.port()!=index || !channel.matches(port.link()) || count>=3) continue;
                double cy=11+19*count;
                ink.die(RackSprite.NUMBER,77.5,cy-9,21.2,18);
                var glass=meter.glass(channel.key());
                if (channel.empty()) ink.text("0",88,cy,12,8,CabinetInk.LETTER);
                else MediumArt.window(ink,glass,88,cy,13,13);
                count++;
            }
            ink.pop();
        }
        var c=new Cell(plane.tile().w(),PortTable.name(port),
                motion.notes.with(MachineModel.details(snapshot,port,tr("dial.help.port_finder")),"port_finder"),
                ()->model.cycle(snapshot,1),()->model.cycle(snapshot,-1),null,CabinetInput.PRINTED);
        hits.add(new Hit(plane.tile(),c,null,-1));
    }

    List<MachinePage> order(List<MachinePage> available) {
        var all=new ArrayList<>(available);
        for (var page:motion.windows.tabs()) if (page.service!=null && service.has(page)) all.add(page);
        return motion.windows.order(all);
    }

    /** The work window borrows the active reading and spring from its drawer. */
    boolean front(InstrumentCanvas ink,Area tile,String key,List<Hit> hits,Consumer<MachinePage> open) {
        var meter=dials.get(key);
        if (meter==null) return false;
        var s=meter.sample;
        var face=s.dial().face();
        if (face==Face.PORT_FINDER) return false;
        front.add(meter);
        var tab=s.dial().page()==Page.METERS?METERS:CHECKS;
        RackPlate.print(ink,tile,s.title(),s.caption(),s.warning()?0xffae66:CabinetInk.CREAM);
        RackPlate.annotation(ink,tile,motion.notes.forDevice(face.id()));
        Plane.fit(tile,s.dial().scale()).enter(ink);
        if (face.measurement()) MeterArt.draw(ink,meter);
        else CheckArt.draw(ink,meter,0);
        ink.pop();
        ink.glass(tile,face);
        var name=s.title().copy().append(" · ").append(s.caption());
        if (meter.medium.known() || face==Face.TANK) name.append(" · ").append(meter.medium.name());
        var details=motion.notes.with(CheckArt.describe(s,0),face.id());
        hits.add(new Hit(tile,cell(tile,name,details,()->{
            open.accept(tab);
            for (int i=0;i<count(tab) && !shown(meter,tab);i++) arrange(tab,i);
        }),null,-1));
        return true;
    }
}
