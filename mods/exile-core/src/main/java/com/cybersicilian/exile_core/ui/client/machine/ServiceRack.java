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
    record Item(Source source,int index,int span,Source binding) {
        Item(Source source,int index,int span) { this(source,index,span,source); }
    }
    private record Sheet(List<Item> items,WindowBook.Grid grid,Bay bay,ServiceLayout.Drawing drawing) {
        static Sheet arrange(List<Item> items,WindowBook.Grid grid,Bay bay,int at,ServiceLayout layout) {
            var pages=RackLayout.arrange(items,Item::span,at,bay,grid);
            return new Sheet(items,grid,bay,layout.place(pages,grid,bay));
        }
    }

    private final Map<MachinePage,Sheet> sheets=new HashMap<>();
    private final Map<Source,MachinePage> assigned=new HashMap<>();
    private final Map<Integer,MachinePage> gaugePages=new HashMap<>();
    private final Map<String,MediumSurface> surfaces=new HashMap<>();
    private final CabinetInput input;
    private final Bay bay;
    private MachinePanel data;
    private PanelMeters meters;
    private Map<String,MeterMotion> metersById=Map.of();

    ServiceRack(CabinetInput input,Bay bay) {
        this.input=input;
        this.bay=bay;
    }

    boolean has(MachinePage page) { return sheets.containsKey(page); }
    Panel<Item> panel(MachinePage page) { return drawing(page).panel(); }
    ServiceLayout.Drawing drawing(MachinePage page) { return sheets.get(page).drawing(); }
    Bay bay(MachinePage page) { return sheets.get(page).bay(); }

    void arrange(MachinePage page,int index) {
        var sheet=sheets.get(page);
        sheets.put(page,Sheet.arrange(sheet.items(),sheet.grid(),sheet.bay(),index,page.service.layout()));
    }

    void observe(MachinePanel next,Map<String,MeterMotion> dials,SwitchBoard handles) {
        data=next;
        metersById=dials;
        surfaces.clear();
        meters=null;
        var windows=input.motion.windows;
        assigned.clear();
        gaugePages.clear();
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
                                        new Source(SourceKind.CHANNEL,resource.key()),i,1,source));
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
            if(!wall && tab.inventory() && tab.layout().terminals()==ServiceLayout.Terminals.STRIP)
                foldPorts(entries,tab);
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
            sheets.put(page,Sheet.arrange(List.copyOf(entries.values()),grid,region,index,page.service.layout()));
            // Only a currently available task can take over an instrument. Index all
            // pages in the task, not just the group visible on the first sheet.
            for(var item:entries.values()) {
                var source=item.source();
                if(source.kind()==SourceKind.METER || source.kind()==SourceKind.CONTROL)
                    assigned.putIfAbsent(source,page);
                if(source.kind()==SourceKind.GAUGE)gaugePages.putIfAbsent(item.index(),page);
            }
        }
    }

    boolean placed(SourceKind kind,String id) {
        return input.motion.windows.drawers()==WindowBook.Drawers.UNASSIGNED &&
                assigned.containsKey(new Source(kind,id));
    }

    /** Front-face inspections land on the actual mounted reading, even on a later leaf. */
    boolean reveal(String id,Consumer<MachinePage> open) {
        var target=new Source(SourceKind.METER,id);
        return reveal(assigned.get(target),item->item.source().equals(target),open);
    }

    Runnable inspectGauge(int index,Consumer<MachinePage> open) {
        if(!gaugePages.containsKey(index))return null;
        return ()->reveal(gaugePages.get(index),item->item.source().kind()==SourceKind.GAUGE &&
                item.index()==index,open);
    }

    private boolean reveal(MachinePage page,java.util.function.Predicate<Item> match,Consumer<MachinePage> open) {
        if(page==null)return false;
        var sheet=sheets.get(page);
        int count=sheet.drawing().panel().pages();
        for(int at=0;at<count;at++) {
            var next=at==sheet.drawing().panel().page()?sheet:Sheet.arrange(
                    sheet.items(),sheet.grid(),sheet.bay(),at,page.service.layout());
            for(var entry:next.drawing().panel().entries())if(match.test(entry.value())) {
                sheets.put(page,next);
                open.accept(page);
                return true;
            }
        }
        return false;
    }

    /** Inventory tabs already have a local locator and status strip. Only fold a
     * port when the strip contains its key and its entire set of readings fits.
     * A port need never be equated with a flow slot, even for matching stacks. */
    private void foldPorts(Map<String,Item> entries,ServiceTab tab) {
        var box=input.motion.layout.get("ports").area();
        var strip=MachineModel.strip(box,data.ports().size(),0);
        if(strip.keys().isEmpty() || strip.earlier()==null && strip.keys().size()<data.ports().size())return;
        if(entries.values().stream().noneMatch(i->i.binding().kind()!=SourceKind.PORT))return;
        entries.values().removeIf(item->{
            if(item.binding().kind()!=SourceKind.PORT || item.index()<0 ||
                    tab.parts().contains(item.source()) && item.source().kind()==SourceKind.CHANNEL)return false;
            var port=data.ports().get(item.index());
            if(port.sharedHatch() || port.access()!=MachinePanel.Access.DIRECT)return false;
            int n=0;
            for(var sample:data.signals().contents()) if(sample.port()==item.index() && sample.matches(port.link())) {
                // A second tank, another slot or a fluid window still gets
                // a separate view, even if the two stacks happen to be equal.
                if(++n>1 || sample.kind()!=PanelResource.Kind.ITEM)return false;
            }
            return true;
        });
    }

    void draw(InstrumentCanvas ink,MachinePage page,Area area,Item item,List<Hit> hits,Consumer<MachinePanel.Port> locate) {
        int index=item.index();
        switch (item.source().kind()) {
            case INPUT, OUTPUT -> well(ink,area,index,item.source().kind()==SourceKind.INPUT,page,hits);
            case PORT, CHANNEL -> channel(ink,area,item,page,locate,hits);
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
        new Plane(box,min(1.28,Plane.fit(box,1).scale())).enter(ink);
        ink.die(InstrumentSprite.SOCKET,22,2,56,56);
        double rise=inlet?input.motion.seat()*4:0;
        if (!stack.isEmpty()) ink.item(stack,50,30-rise,38+rise,false,false);
        else if (!ghost.isEmpty()) ink.item(ghost,50,30,36,false,true);
        else RackPlate.arrow(ink,50,30,19,inlet?90:-90,MUTE);
        if (well.locked()) ink.die(InstrumentSprite.LOCK,66,35,14,14);
        double fill=clamp(well.fill(),0,1);
        ink.tile(16,7,5,46,0xff251803);
        if (fill>0) ink.tile(17,52-44*fill,3,44*fill,0xff000000|well.tint());
        var window=drawing(page).window();
        if (window==null || box.y()>=window.bottom()) RackPlate.arrow(ink,86,29,10,inlet?180:0,CREAM);
        ink.pop();
        // Opening the inventory uses the normal block interaction and permission check.
        // Never send a PUT, TAKE or ORDER on the remote world channel.
        if (bay.equals(Bay.PLATE)) action=cell(box,action.name(),tr("surface.open"),null);
        hits.add(new Hit(box,action,null,-1));
    }

    /** A terminal can borrow the scale of a visible device, never a key on another
     * page or a second store with equal contents. A named channel opts out. */
    boolean linked(MachinePage page,Item item,PanelResource resource) {
        if (page.service.layout().terminals()!=ServiceLayout.Terminals.LINK || resource==null ||
                item.binding().kind()!=SourceKind.PORT || resource.port()!=item.index() ||
                item.index()<0 || item.index()>=data.ports().size() || page.service.parts().contains(item.source()))
            return false;
        var port=data.ports().get(item.index());
        if (port.access()!=MachinePanel.Access.DIRECT || !resource.matches(port.link())) return false;
        return resource.kind()!=PanelResource.Kind.ITEM && displayed(page,resource);
    }

    /** The witness is part of the handle in every other view. Suppress only the
     * painted sample when an entire matching instrument is on this same leaf. */
    MediumSurface witness(MachinePage page,MediumSurface face) {
        if(!ControlMark.visible(face) || page.service.layout().terminals()==ServiceLayout.Terminals.DETAIL)
            return face;
        return displayed(page,face.sample())?null:face;
    }

    private boolean displayed(MachinePage page,PanelResource resource) {
        var needed=switch(resource.kind()) {
            case FLUID -> InstrumentRack.Face.TANK;
            case ENERGY -> InstrumentRack.Face.CHARGE;
            case ITEM -> InstrumentRack.Face.LOAD;
        };
        for (var mount:panel(page).entries()) {
            var source=mount.value().source();
            if(source.kind()!=SourceKind.METER)continue;
            var device=metersById.get(source.key());
            if(device==null || device.sample.dial().face()!=needed)continue;
            var point=device.sample.point();
            var actual=device.medium.sample();
            if(point!=null && actual!=null && actual.sameChannel(resource) && actual.amount()==resource.amount() &&
                    point.value()==resource.amount() && point.capacity()==resource.capacity() &&
                    data.signals().content(point.key())==resource) return true;
        }
        return false;
    }

    private void channel(InstrumentCanvas ink,Area box,Item item,MachinePage page,Consumer<MachinePanel.Port> locate,List<Hit> hits) {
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
            text=text.copy().append(" · ").append(MachineUnits.contents(resource));
        } else if (port!=null) text=PortTable.name(port);
        boolean linked=port!=null && linked(page,item,resource);
        var stamp=linked?(resource.kind()==PanelResource.Kind.ENERGY?tr("hardware.locate"):surface.name()):text;
        RackPlate.print(ink,box,title,stamp,CREAM);
        Plane.fit(box,1).enter(ink);
        if (linked) {
            PortPlate.jack(ink,data,port);
        } else if (resource==null || resource.kind()==PanelResource.Kind.ITEM) {
            ink.die(InstrumentSprite.TILE,26,6,48,48);
            if (resource==null && port!=null) ink.item(new ItemStack(MachineKit.icon(port.link())),50,30,35,false,false);
            else if (surface.present()) MediumArt.window(ink,surface,50,30,37,37);
            else ink.text("0",50,30,19,16,MUTE);
        } else if (resource.kind()==PanelResource.Kind.ENERGY) {
            // The charge display already shows the cells. This jack identifies the
            // actual connection, independent of the current stored quantity.
            ink.die(InstrumentSprite.WIRE,0,22,33,16);
            ink.die(InstrumentSprite.KEY_BASE,23,4,52,52);
            ink.die(InstrumentSprite.LOCATOR,30,11,38,38);
            double fill=clamp(surface.fill(),0,1);
            ink.die(surface.present()?InstrumentSprite.SIGNAL:InstrumentSprite.DARK,42,23,14,14);
            ink.tile(80,10,6,40,0xff170f0a);
            ink.tile(81,11,4,38,0xff60421c);
            if (fill>0) ink.tile(81,49-38*fill,4,38*fill,0xff000000|surface.colour(0xefbb5f));
        } else MediumArt.window(ink,surface,50,30,32,51);
        if (!linked && port!=null && (resource==null || resource.kind()!=PanelResource.Kind.ENERGY))
            RackPlate.arrow(ink,84,30,14,0,CREAM);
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
