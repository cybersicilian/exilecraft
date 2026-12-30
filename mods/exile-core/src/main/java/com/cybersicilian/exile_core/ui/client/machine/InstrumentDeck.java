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
import java.util.EnumMap;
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
    private final RackLayout.Bay bay;
    private final Map<String,MeterMotion> dials=new HashMap<>();
    private final Map<String,Integer> offsets=new HashMap<>();
    private final Map<MachinePage,Panel<MeterMotion>> panels=new EnumMap<>(MachinePage.class);
    private final Map<MachinePage,List<MeterMotion>> entries=new EnumMap<>(MachinePage.class);
    private final LongSupplier clock;
    private long previous;
    private Area finder;
    private MachinePanel snapshot;

    InstrumentDeck(CabinetInput input,LongSupplier clock,MachinePanel panel) {
        this(input,clock,panel,RackLayout.Bay.SCREEN);
    }
    InstrumentDeck(CabinetInput input,LongSupplier clock,MachinePanel panel,RackLayout.Bay bay) {
        this.bay=bay;
        this.motion=input.motion;
        switches=new SwitchBoard(motion,clock,input.send,bay);
        this.clock=clock;
        previous=clock.getAsLong();
        observe(panel,WORK);
    }

    void observe(MachinePanel p,MachinePage visible) {
        long now=clock.getAsLong();
        snapshot=p;
        switches.observe(p,visible==TUNE);
        var readings=new HashMap<String,MeterMotion>();
        entries.put(METERS,new ArrayList<>());
        entries.put(CHECKS,new ArrayList<>());
        for(var dial:motion.gauges) {
            var s=MeterSample.get(dial,p);
            if (s==null) continue;
            var part=dials.get(dial.id());
            MachinePage tab=dial.page()==Page.METERS?METERS:CHECKS;
            if (part==null) part=new MeterMotion(motion,s,now);
            else part.accept(s,now,visible==tab && shown(part,tab));
            readings.put(dial.id(),part);
            entries.get(tab).add(part);
        }
        dials.clear();
        dials.putAll(readings);
        for (var tab:entries.keySet()) arrange(tab,index(tab));
    }

    private boolean shown(MeterMotion m,MachinePage tab) {
        if (panels.get(tab)!=null) for(var mount:panels.get(tab).entries()) if(mount.value()==m) return true;
        return false;
    }
    private void arrange(MachinePage tab,int page) {
        if (tab==TUNE) switches.arrange(page);
        else panels.put(tab,RackLayout.arrange(entries.get(tab),m->m.sample.dial().span(),page,bay));
        finder=null;
    }
    private int index(MachinePage tab) {
        if (tab==TUNE) return switches.page();
        return panels.get(tab)==null?0:panels.get(tab).page();
    }
    private int count(MachinePage tab) { return tab==TUNE?switches.pages():panels.get(tab).pages(); }
    boolean has(MachinePage tab) { return tab==TUNE?switches.exists():!entries.get(tab).isEmpty(); }
    boolean scroll(MachinePage tab,int by) {
        int i=index(tab);
        int target=clamp(i+by,0,count(tab)-1);
        if (target==i) return false;
        switches.leave();
        arrange(tab,target);
        return true;
    }
    void advance(long now) {
        double dt=clamp(now-previous,0L,125L)*.001;
        previous=now;
        switches.advance(dt,now);
        for (var d:dials.values()) d.advance(dt,now);
    }
    void leave() { switches.leave();finder=null; }
    boolean onModel(double x,double y) { return finder!=null && finder.has(x,y); }

    void draw(InstrumentCanvas ink,MachinePage page,List<Hit> hits,MachineModel model,
              Consumer<MachinePanel.Port> locate,Runnable controller,double x,double y,Consumer<Integer> slide) {
        finder=null;
        if (page==TUNE) switches.draw(ink,hits,clock.getAsLong());
        else for(var mount:panels.get(page).entries()) {
            var part=mount.value();
            var s=part.sample;
            var plane=Plane.fit(mount.tile(),s.dial().scale());
            Face face=s.dial().face();
            if (face==Face.PORT_FINDER) {
                model(ink,plane,model,hits,s,locate,controller,x,y);
                continue;
            }
            int n=CheckArt.count(s);
            int offset=3*floorMod(offsets.getOrDefault(s.dial().id(),0),max(1,ceilDiv(n,3)));
            var caption=s.caption();
            if(n>3) caption=tr("dial.subpage",caption,1+offset/3,ceilDiv(n,3));
            RackPlate.print(ink,mount.tile(),s.title(),caption,s.warning()?0xffae66:CabinetInk.CREAM);
            RackPlate.annotation(ink,mount.tile(),motion.notes.forDevice(face.id()));
            plane.enter(ink);
            if (face.measurement()) MeterArt.draw(ink,part);
            else CheckArt.draw(ink,part,offset);
            ink.pop();
            ink.glass(mount.tile(),face);
            if (face==Face.HISTORY) samples(hits,s,plane);
            Component name=s.title().copy().append(" · ").append(s.caption());
            var hint=motion.notes.with(CheckArt.describe(s,offset),face.id());
            Runnable next=n>3?()->cycle(s,1):null;
            Runnable previous=n>3?()->cycle(s,-1):null;
            var c=new Cell(mount.tile().w(),name,hint,next,previous,null,CabinetInput.PRINTED);
            hits.add(new Hit(mount.tile(),c,null,-1));
        }
        if (count(page)>1) {
            var a=new Area(220,bay.footer(),88,18);
            ink.die(InstrumentSprite.TAG,a);
            ink.text(tr("dial.page",index(page)+1,count(page)),a.cx(),a.cy(),69,8.2,CabinetInk.CREAM);
            for(int dir:new int[]{-1,1}) if (index(page)+dir>=0 && index(page)+dir<count(page)) {
                var area=new Area(244+dir*67,bay.footer(),40,18);
                ink.die(InstrumentSprite.TAB,area);
                RackPlate.arrow(ink,area.cx(),area.cy()-.9,10,dir<0?180:0,0x391c0c);
                hits.add(new Hit(area,cell(area,tr(dir<0?"dial.earlier":"dial.later"),null,()->slide.accept(dir)),null,-1));
            }
        }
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

    private void model(InstrumentCanvas ink,Plane plane,MachineModel model,List<Hit> hits,MeterSample s,
                       Consumer<MachinePanel.Port> locate,Runnable controller,double x,double y) {
        finder=plane.box(9,1,82,58);
        model.add(finder,snapshot,hits,x,y,locate,controller);
        var port=model.port(snapshot);
        var type=PortTable.type(port);
        var name=port.face()==null?type:tr("face."+port.face().getSerializedName());
        var caption=tr("dial.connection",name,tr("mode."+PortTable.mode(port)));
        RackPlate.print(ink,plane.tile(),s.title(),caption,CabinetInk.CREAM);
        RackPlate.annotation(ink,plane.tile(),motion.notes.forDevice("port_finder"));
        if (ink instanceof CabinetInk gui) model.draw(gui,finder,motion,snapshot,port.at());
        else model.diagram(ink,finder,snapshot,port.at());
        var c=new Cell(plane.tile().w(),PortTable.name(port),motion.notes.with(tr("dial.help.port_finder"),"port_finder"),
                ()->model.cycle(snapshot,1),()->model.cycle(snapshot,-1),null,CabinetInput.PRINTED);
        hits.add(new Hit(plane.tile(),c,null,-1));
    }
}
