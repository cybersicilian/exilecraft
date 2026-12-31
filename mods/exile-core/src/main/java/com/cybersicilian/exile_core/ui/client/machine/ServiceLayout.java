package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Mount;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Panel;
import com.cybersicilian.exile_core.ui.client.machine.ServiceRack.Item;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.Source;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Position the fixtures on a shared casting. Pagination, inventory indices and the
 * activation order are independent of their positions. Optional bindings can disappear. */
record ServiceLayout(Joint coupling,int mechanism,int split,List<Source> lead,List<List<Source>> lanes,Terminals terminals) {
    enum Terminals { DETAIL, STRIP, LINK }
    enum Joint { WIRE, PIPE, CHUTE, SHAFT, BELT, RAIL }
    static final ServiceLayout PLAIN=new ServiceLayout(Joint.RAIL,0,55,List.of(),List.of(),Terminals.DETAIL);
    record Drawing(Panel<Item> panel,Area window,Joint coupling,List<Integer> columns,int joint) {}

    ServiceLayout apply(JsonObject spec,List<Source> parts) {
        fields(spec,"coupling","mechanism","split","lead","lanes","terminals");
        var link=spec.has("coupling")?value(Joint.class,string(spec,"coupling")):coupling;
        int width=spec.has("mechanism")?integer(spec,"mechanism",0,248):mechanism;
        check(width==0 || width>=116,"A mechanism needs a clear window at least 116 units wide");
        int ratio=spec.has("split")?integer(spec,"split",38,66):split;
        var main=spec.has("lead")?select(array(spec,"lead"),parts):lead;
        check(main.size()<=2,"At most two lead fittings");
        var banks=lanes;
        if (spec.has("lanes")) {
            var rows=new ArrayList<List<Source>>();
            var seen=new java.util.HashSet<Source>();
            for (var row:array(spec,"lanes")) {
                check(row.isJsonArray(),"A lane contains a list of bindings");
                var group=select(row.getAsJsonArray(),parts);
                for(var source:group) check(seen.add(source),"Fitting listed in multiple lanes");
                rows.add(group);
            }
            check(rows.size()>=2 && rows.size()<=4 && seen.size()==parts.size(),"Lanes must partition the tab");
            banks=List.copyOf(rows);
        }
        check(banks.isEmpty() || width==0 && main.isEmpty(),"Lanes and a central mechanism need separate bays");
        check(width>0 || main.isEmpty(),"Lead fittings need a mechanism");
        var ports=spec.has("terminals")?value(Terminals.class,string(spec,"terminals")):terminals;
        return new ServiceLayout(link,width,ratio,main,banks,ports);
    }

    private static List<Source> select(com.google.gson.JsonArray keys,List<Source> parts) {
        var chosen=new ArrayList<Source>();
        for (var key:keys) {
            check(key.isJsonPrimitive() && key.getAsJsonPrimitive().isString(),"Expected a mounted binding");
            String name=key.getAsString();
            var source=parts.stream().filter(s->name.equals(s.kind().name().toLowerCase(Locale.ROOT)
                    +(s.key().isEmpty()?"":"."+s.key()))).findFirst();
            check(source.isPresent() && !chosen.contains(source.get()),"Unknown or repeated fitting "+name);
            chosen.add(source.get());
        }
        check(!chosen.isEmpty(),"Empty fitting group");
        return List.copyOf(chosen);
    }

    Drawing place(Panel<Item> page,WindowBook.Grid grid,RackLayout.Bay bay) {
        var original=page.entries();
        var fallback=new Drawing(page,null,coupling,List.of(),0);
        if (original.isEmpty() || grid.columns()>0) return fallback;
        var area=new Area(18,33,492,bay.height()-(page.pages()>1?18:0)-12);
        var items=original.stream().map(Mount::value).toList();
        int count=items.size();
        var seats=new LinkedHashMap<Item,Area>();
        var dividers=new ArrayList<Integer>();
        Area window=null;
        int joint=0;
        if (!lanes.isEmpty()) {
            var columns=lanes.stream().map(lane->lane.stream().flatMap(s->items.stream().filter(i->i.binding().equals(s)))
                    .toList()).filter(g->!g.isEmpty()).toList();
            if (columns.size()>1 && columns.stream().allMatch(g->area.h()/g.size()>=70 && g.stream().allMatch(i->i.span()==1))) {
                int x=area.x();
                for(int col=0;col<columns.size();col++) {
                    var group=columns.get(col);
                    int end=area.x()+area.w()*(col+1)/columns.size();
                    if(col>0) dividers.add(x);
                    for(int j=0;j<group.size();j++) {
                        int y=area.y()+area.h()*j/group.size();
                        int bottom=area.y()+area.h()*(j+1)/group.size();
                        seats.put(group.get(j),new Area(x+2,y,end-x-4,bottom-y));
                    }
                    x=end;
                }
            }
        }
        if (mechanism!=0 && count<=6 && area.h()>=140 && (count<=2 || grid.rows()>1)) {
            var rest=new ArrayList<>(items);
            var pair=new ArrayList<Item>();
            for(var s:lead) for(var item:items) if(item.binding().equals(s)) {
                pair.add(item);rest.remove(item);break;
            }
            while(pair.size()<2 && !rest.isEmpty()) pair.add(rest.removeFirst());
            int h=rest.isEmpty()?area.h():clamp(area.h()*split/100,70,area.h()-70);
            int width=min(mechanism,area.w()-(pair.size()==1?146:246));
            if(pair.size()==1) width=max(width,area.w()/2);
            int first=(area.w()-width)/pair.size();
            int start=area.x()+first;
            seats.put(pair.getFirst(),new Area(area.x(),area.y(),first,h));
            if(pair.size()==2) seats.put(pair.getLast(),new Area(start+width,area.y(),area.end()-start-width,h));
            window=new Area(start+4,area.y()+1,width-8,h-2);
            if (!rest.isEmpty()) {
                joint=area.y()+h;
                row(seats,rest,new Area(area.x(),joint,area.w(),area.bottom()-joint));
            }
        }
        if (seats.isEmpty()) {
            var rows=new LinkedHashMap<Integer,List<Item>>();
            for(var mount:original) rows.computeIfAbsent(mount.tile().y(),key->new ArrayList<>()).add(mount.value());
            int i=0;
            for(var values:rows.values()) {
                int y=area.y()+area.h()*i/rows.size();
                int bottom=area.y()+area.h()*++i/rows.size();
                row(seats,values,new Area(area.x(),y,area.w(),bottom-y));
            }
        }
        if (seats.size()!=count || seats.values().stream().anyMatch(a->a.w()<94 || a.h()<67)) return fallback;
        var ordered=items.stream().map(i->new Mount<>(i,seats.get(i))).toList();
        return new Drawing(new Panel<>(ordered,page.page(),page.pages()),window,coupling,List.copyOf(dividers),joint);
    }

    private static void row(LinkedHashMap<Item,Area> seats,List<Item> items,Area band) {
        // A wide scale gets more room than a pushbutton. Reserve room for each exact reading first.
        int total=items.stream().mapToInt(ServiceLayout::weight).sum(),used=0;
        int free=band.w()-96*items.size();
        int i=0,x=band.x();
        for(var item:items) {
            used+=weight(item);
            int end=band.x()+96*++i+free*used/total;
            seats.put(item,new Area(x,band.y(),end-x,band.h()));
            x=end;
        }
    }

    private static int weight(Item item) {
        return item.span()*switch(item.source().kind()) {
            case CONTROL -> 3;
            case PORT, CHANNEL, INPUT, OUTPUT -> 5;
            case GAUGE -> 4;
            case METER -> 6;
        };
    }
}
