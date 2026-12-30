package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Bay;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Panel;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.Source;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.SourceKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Resolve descriptors against this viewer's current snapshot. Keep original side/slot
 * indices through filtering, pagination and resource changes. A port is never a slot. */
final class ServiceRack {
    record Item(Source source,int index,int span) {}
    private record Sheet(List<Item> items,WindowBook.Grid grid,Bay bay,Panel<Item> panel) {
        static Sheet arrange(List<Item> items,WindowBook.Grid grid,Bay bay,int at) {
            // Fill the last row without stretching the mechanisms or changing their hit geometry.
            var arranged=RackLayout.arrange(items,Item::span,at,bay,grid);
            var mounts=arranged.entries();
            if (grid.columns()==0 && !mounts.isEmpty() && mounts.getLast().tile().end()<517) {
                var fit=new ArrayList<RackLayout.Mount<Item>>(mounts.size());
                int y=mounts.getLast().tile().y();
                int total=mounts.stream().filter(e->e.tile().y()==y).mapToInt(e->e.value().span()).sum();
                int used=0;
                for (var m:mounts) {
                    if (m.tile().y()!=y) { fit.add(m);continue; }
                    int x=11+506*used/total;
                    used+=m.value().span();
                    var box=new Area(x,y,11+506*used/total-x,m.tile().h());
                    fit.add(new RackLayout.Mount<>(m.value(),box));
                }
                arranged=new Panel<>(List.copyOf(fit),arranged.page(),arranged.pages());
            }
            return new Sheet(items,grid,bay,arranged);
        }
    }
    private final Map<MachinePage,Sheet> sheets=new HashMap<>();
    private final Map<String,MediumSurface> surfaces=new HashMap<>();
    private final CabinetInput input;
    private final Bay bay;
    private MachinePanel data;
    private PanelMeters meters;

    ServiceRack(CabinetInput input,Bay bay) {
        this.input=input;
        this.bay=bay;
    }

    boolean has(MachinePage page) { return sheets.containsKey(page); }
    Panel<Item> panel(MachinePage page) { return sheets.get(page).panel(); }
    Bay bay(MachinePage page) { return sheets.get(page).bay(); }

    void arrange(MachinePage page,int index) {
        var sheet=sheets.get(page);
        sheets.put(page,Sheet.arrange(sheet.items(),sheet.grid(),sheet.bay(),index));
    }

    void observe(MachinePanel next,Map<String,MeterMotion> dials,SwitchBoard handles) {
        data=next;
        surfaces.clear();
        meters=null;
        var windows=input.motion.windows;
        boolean wall=bay.equals(Bay.PLATE);
        for (var page:windows.tabs()) {
            var tab=page.service;
            if (tab==null) continue;
            var entries=new LinkedHashMap<String,Item>();
            boolean available=tab.require().isEmpty();
            var matches=new LinkedHashMap<String,Item>();
            for (var source:tab.parts()) {
                matches.clear();
                String key=source.key();
                switch (source.kind()) {
                    case METER -> {
                        var dial=dials.get(key);
                        if (dial!=null) matches.put("d."+key,new Item(source,-1,dial.sample.dial().span()));
                    }
                    case CONTROL -> {
                        var handle=handles.control(key);
                        if (handle!=null) matches.put("c."+key,new Item(source,-1,handle.binding.spec().span()));
                    }
                    case INPUT, OUTPUT -> {
                        var list=source.kind()==SourceKind.INPUT?data.flow().in():data.flow().out();
                        for (int i=0;i<list.size();i++) if (source.matches(i))
                            matches.putIfAbsent(source.kind().name()+i,new Item(source,i,1));
                    }
                    case GAUGE -> {
                        for (int i=0;i<data.gauges().size();i++)
                            if (source.matches(i) || data.gauges().get(i).kind().name().equalsIgnoreCase(key))
                                matches.putIfAbsent("g."+i,new Item(source,i,1));
                    }
                    case PORT -> {
                        for (int i=0;i<data.ports().size();i++) {
                            if (!key.isEmpty() && !data.ports().get(i).link().id().equals(key)) continue;
                            boolean sampled=false;
                            for (var resource:data.signals().contents()) if (resource.port()==i && resource.matches(data.ports().get(i).link())) {
                                matches.putIfAbsent("r."+resource.key(),new Item(
                                        new Source(SourceKind.CHANNEL,resource.key()),i,1));
                                sampled=true;
                            }
                            if (!sampled) matches.putIfAbsent("p."+i,new Item(source,i,1));
                        }
                    }
                    case CHANNEL -> {
                        for (var sample:data.signals().contents()) if (sample.key().equals(key)) {
                            int i=sample.port();
                            if (i<0 || i<data.ports().size() && sample.matches(data.ports().get(i).link()))
                                matches.put("r."+key,new Item(source,i,1));
                        }
                    }
                }
                // A required slot may already be present through a wildcard. Resolve eligibility
                // before deduplication so the order of selectors cannot hide a valid task.
                if (!available && tab.require().contains(source) && !matches.isEmpty()) available=true;
                matches.forEach(entries::putIfAbsent);
            }
            if (!available || entries.isEmpty()) {
                sheets.remove(page);
                continue;
            }
            int index=has(page)?panel(page).page():0;
            var grid=wall?tab.plate():tab.screen();
            if (grid==null) grid=windows.grid(bay);
            var region=bay;
            if (!wall && page.inventory()) {
                int end=min(input.motion.layout.get("inventory").area().y(),min(input.motion.layout.get("ports").area().y(),
                        input.motion.layout.get("upgrades").area().y()));
                region=new Bay(end-32);
                grid=new WindowBook.Grid(grid.columns(),min(2,grid.rows()));
            }
            sheets.put(page,Sheet.arrange(List.copyOf(entries.values()),grid,region,index));
        }
    }

    void draw(InstrumentCanvas ink,MachinePage page,Area area,Item item,List<Hit> hits,Consumer<MachinePanel.Port> locate) {
        int index=item.index();
        switch (item.source().kind()) {
            case INPUT, OUTPUT -> well(ink,area,index,item.source().kind()==SourceKind.INPUT,page,hits);
            case PORT, CHANNEL -> channel(ink,area,item,locate,hits);
            case GAUGE -> {
                if (meters==null) meters=new PanelMeters(data);
                var face=meters.plate(index);
                var travel=PlateMotion.gaugePart(input.motion.layout,index).travel();
                PanelMeters.mounted(ink,area,face,travel,input.motion.gauge(index));
                var label=face.name().copy().append(" · ").append(face.figure());
                hits.add(new Hit(area,cell(area,label,input.motion.notes.gauge(null,data.gauges().get(index)),null),null,-1));
            }
            default -> throw new IllegalArgumentException("Use the existing instrument for "+item.source());
        }
    }

    private void well(InstrumentCanvas ink,Area box,int index,boolean inlet,MachinePage page,List<Hit> hits) {
        var list=inlet?data.flow().in():data.flow().out();
        String side=inlet?MachinePanels.IN:MachinePanels.OUT;
        var well=list.get(index);
        var stack=well.stack();
        var rows=new MachineRows(ink.font,box.w(),data,input.send);
        var action=rows.buffer(well,side,index,box.w());
        ItemStack ghost=rows.sample(side,index,well);
        var badge=tr("side."+side);
        if (list.size()>1) {
            var kind=inlet?SourceKind.INPUT:SourceKind.OUTPUT;
            int n=0;
            for (var item:sheets.get(page).items()) if (item.source().kind()==kind) n++;
            badge=n==1?page.label():badge.copy().append(" "+(index+1));
        }
        var name=stack.isEmpty()?tr("empty"):stack.getHoverName();
        String count=well.quantity();
        if (count.isBlank() && !stack.isEmpty()) count="×"+number(stack.getCount());
        Component amount=count.isEmpty()?name:name.copy().append(" "+count);
        RackPlate.print(ink,box,badge,amount,CREAM);
        Plane.fit(box,1).enter(ink);
        ink.die(InstrumentSprite.TILE,25,5,50,50);
        double rise=inlet?input.motion.seat()*4:0;
        if (!stack.isEmpty()) ink.item(stack,50,30-rise,38+rise,false,false);
        else if (!ghost.isEmpty()) ink.item(ghost,50,30,36,false,true);
        else RackPlate.arrow(ink,50,30,19,inlet?90:-90,MUTE);
        if (well.locked()) ink.die(InstrumentSprite.LOCK,66,35,14,14);
        double fill=clamp(well.fill(),0,1);
        ink.tile(16,7,5,46,0xff251803);
        if (fill>0) ink.tile(17,52-44*fill,3,44*fill,0xff000000|well.tint());
        RackPlate.arrow(ink,85,29,12,inlet?180:0,CREAM);
        ink.pop();
        // Opening the inventory uses the normal block interaction and permission check.
        // Never send a PUT, TAKE or ORDER on the remote world channel.
        if (bay.equals(Bay.PLATE)) action=cell(box,action.name(),tr("surface.open"),null);
        hits.add(new Hit(box,action,null,-1));
    }

    private void channel(InstrumentCanvas ink,Area box,Item item,Consumer<MachinePanel.Port> locate,List<Hit> hits) {
        int index=item.index();
        var port=index<0 || index>=data.ports().size()?null:data.ports().get(index);
        PanelResource resource=null;
        if (item.source().kind()==SourceKind.CHANNEL)
            for (var sample:data.signals().contents()) if (sample.key().equals(item.source().key())) { resource=sample;break; }
        var choice=item.source().key();
        var surface=surfaces.get(choice);
        if (surface==null) {
            String face=resource==null?"port_finder":switch(resource.kind()) {
                case FLUID -> "tank";
                case ENERGY -> "charge";
                case ITEM -> "load";
            };
            var rule=input.motion.book.media().select(data.era(),input.motion.rig.id(),face,choice,choice);
            surface=MediumSurface.resolve(rule,resource,true);
            surfaces.put(choice,surface);
        }
        var title=port==null?surface.name():PortTable.type(port);
        if (port!=null && resource!=null) {
            var direction=tr("mode."+PortTable.mode(port));
            title=title.copy().append(" · ").append(direction).append(" "+(resource.slot()+1));
        }
        var text=surface.name();
        if (resource!=null) {
            String suffix=resource.kind()==PanelResource.Kind.FLUID?" "+tr("unit.mb").getString():"";
            String quantity=number(resource.amount())+(resource.capacity()>0?" / "+number(resource.capacity()):"")+suffix;
            text=text.copy().append(" · ").append(quantity);
        } else if (port!=null) text=PortTable.name(port);
        RackPlate.print(ink,box,title,text,CREAM);
        Plane.fit(box,1).enter(ink);
        if (resource==null || resource.kind()==PanelResource.Kind.ITEM) {
            ink.die(InstrumentSprite.TILE,26,6,48,48);
            if (resource==null && port!=null) ink.item(new ItemStack(MachineKit.icon(port.link())),50,30,35,false,false);
            else if (surface.present()) MediumArt.window(ink,surface,50,30,37,37);
            else ink.text("0",50,30,19,16,MUTE);
        } else if (resource.kind()==PanelResource.Kind.ENERGY) {
            ink.die(RackSprite.SOCKETS,12,9,68,40);
            for (int i=0;i<8;i++) {
                double x=18+i*7.1;
                ink.die(RackSprite.EMPTY_CELL,x,13,6.5,32);
                double level=clamp(surface.fill()*8-i,0,1);
                if (level>0) ink.tint(RackSprite.AMBER_CELL,x,13,6.5,32,surface.colour(0xefbb5f),level);
            }
        } else MediumArt.window(ink,surface,50,30,32,51);
        if (port!=null) RackPlate.arrow(ink,84,30,14,0,CREAM);
        ink.pop();
        var label=title.copy().append(" · ").append(text);
        var help=port==null?null:PortTable.help(port);
        if (port!=null && port.sharedHatch()) help=MachineModel.details(data,port,help);
        var hit=cell(box,label,help,port==null?null:()->locate.accept(port));
        if (port!=null) hit=hit.pointing(port.at());
        if (resource!=null && !resource.item().isEmpty()) hit=hit.withItem(resource.item());
        hits.add(new Hit(box,hit,null,-1));
    }
}
