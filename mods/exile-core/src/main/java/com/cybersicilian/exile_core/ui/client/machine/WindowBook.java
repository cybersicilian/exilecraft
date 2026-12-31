package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Pack-defined service windows. Framing and drawer density can change without moving the
 * title rail, emergency shutoff, navigation strip, native inventory or recovery route. */
record WindowBook(Plan defaults,Map<String,Plan> machines) {
    record Grid(int columns,int rows) {
        static final Grid AUTO=new Grid(0,3);
        Grid patch(JsonObject o) {
            fields(o,"columns","rows");
            return new Grid(o.has("columns")?integer(o,"columns",0,4):columns,
                    o.has("rows")?integer(o,"rows",1,3):rows);
        }
    }
    enum Drawers { ALL, UNASSIGNED }
    record Plan(int left,int right,int split,int drive,List<String> upper,List<String> lower,
                List<String> auxiliary,List<String> end,List<MachinePage> tabs,Grid screen,Grid plate,DisplayPlan displays,FaceLayout front,Drawers drawers) {
        int begin() { return 12+left; }
        int edge() { return 516-right; }
        Area first() { return new Area(12,60,left,split); }
        Area second() { return new Area(12,60+split,left,241-split); }
        Area engine(boolean manual) { return new Area(begin(),60,edge()-begin()-2,manual?split:241); }
        Area feed() { return new Area(begin(),60+split,edge()-begin()-2-drive,241-split); }
        Area stroke() { return new Area(edge()-drive-2,60+split,drive,241-split); }
        Area run(boolean paired) { return new Area(edge(),60,right,paired?split:241); }
        Area stop() { return new Area(edge(),60+split,right,241-split); }
        Grid grid(RackLayout.Bay bay) { return bay.equals(RackLayout.Bay.PLATE)?plate:screen; }
        List<MachinePage> order(List<MachinePage> available) {
            if (tabs.isEmpty()) return List.copyOf(available);
            var out=new LinkedHashSet<MachinePage>();
            out.add(WORK);
            for (var p:tabs) if (available.contains(p)) out.add(p);
            out.addAll(available);
            return List.copyOf(out);
        }
    }

    Plan forRig(String id) { return machines.getOrDefault(id,defaults); }

    private static final Plan STANDARD=new Plan(118,128,120,128,
            List.of("gauge.0","control.feed","control.lock","control.plan","control.vent","control.pace","control.ignition"),
            List.of("control.redstone","control.direction","control.eject","control.press","control.take","gauge.1"),
            List.of("control.eject","control.feed_rate","control.take_size"),List.of("gauge.1"),
            List.of(),Grid.AUTO,Grid.AUTO,DisplayPlan.DEFAULT,FaceLayout.STANDARD,Drawers.ALL);

    static WindowBook parse(JsonObject root,Map<String,JsonObject> assemblies,
                            RackSpec<InstrumentRack.Dial> dials,RackSpec<ControlRack.Switch> switches) {
        var sections=new LinkedHashMap<String,MachinePage>();
        var meters=ServiceTab.keys(dials,InstrumentRack.Dial::id);
        var controls=ServiceTab.keys(switches,ControlRack.Switch::id);
        if (root.has("windows")) ServiceTab.register(sections,object(root,"windows"),meters,controls);
        Plan common=apply(root,STANDARD,dials.defaults(),switches.defaults(),sections);
        var map=new HashMap<String,Plan>();
        assemblies.forEach((id,file)->{
            if (!file.has("windows")) return;
            var local=new LinkedHashMap<>(sections);
            ServiceTab.register(local,object(file,"windows"),meters,controls);
            map.put(id,apply(file,common,dials.forRig(id),switches.forRig(id),local));
        });
        return new WindowBook(common,Map.copyOf(map));
    }

    private static Plan apply(JsonObject file,Plan base,List<InstrumentRack.Dial> dials,List<ControlRack.Switch> switches,
                              Map<String,MachinePage> sections) {
        if (!file.has("windows")) return base;
        var o=object(file,"windows");
        fields(o,"left","right","split","drive","upper","lower","auxiliary","end","tabs","plate","screen","sections","displays","front","drawers");
        int a=o.has("left")?integer(o,"left",98,162):base.left;
        int b=o.has("right")?integer(o,"right",106,158):base.right;
        int y=o.has("split")?integer(o,"split",90,151):base.split;
        int d=o.has("drive")?integer(o,"drive",96,160):base.drive;
        check(502-a-b-d>=96,"The lower service window needs 96 units");
        var tabs=base.tabs;
        if (o.has("tabs")) {
            var unique=new LinkedHashSet<MachinePage>();
            for (var key:array(o,"tabs")) {
                check(key.isJsonPrimitive() && key.getAsJsonPrimitive().isString(),"Expected a tab");
                String name=key.getAsString();
                var tab=sections.getOrDefault(name,MachinePage.stock(name));
                check(tab!=null,"Unknown tab "+name);
                check(unique.add(tab),"Repeated tab "+key);
            }
            tabs=List.copyOf(unique);
        } else if (o.has("sections")) {
            tabs=base.tabs.stream().filter(t->t.service==null || !t.service.shared() ||
                    sections.get(t.service.id()).service.shared())
                    .map(t->t.service==null?t:sections.get(t.service.id())).toList();
        }
        // Binding-gated sections follow the machine's own tasks, retaining an explicit
        // position when specified. Resolve in pack order, even on a custom tab list.
        var shared=new LinkedHashSet<>(tabs);
        for (var tab:sections.values()) if (tab.service.shared()) shared.add(tab);
        check(shared.stream().filter(page->page.service!=null).count()<=8,"At most eight task tabs per assembly");
        tabs=List.copyOf(shared);
        Predicate<String> supported=name->{
            if (name.matches("gauge\\.[0-2]")) return true;
            if (name.startsWith("control.")) return switches.stream().anyMatch(s->name.equals("control."+s.id()));
            return dials.stream().anyMatch(m->name.equals("meter."+m.id()) && m.face()!=InstrumentRack.Face.PORT_FINDER);
        };
        return new Plan(a,b,y,d,choices(o,"upper",base.upper,supported),choices(o,"lower",base.lower,supported),
                choices(o,"auxiliary",base.auxiliary,supported),choices(o,"end",base.end,supported),tabs,
                o.has("screen")?base.screen.patch(object(o,"screen")):base.screen,
                o.has("plate")?base.plate.patch(object(o,"plate")):base.plate,
                o.has("displays")?base.displays.apply(object(o,"displays"),sections,switches):base.displays,
                o.has("front")?FaceLayout.parse(o,switches,dials):base.front,
                o.has("drawers")?value(Drawers.class,string(o,"drawers")):base.drawers);
    }

    private static List<String> choices(JsonObject o,String key,List<String> fallback,Predicate<String> supported) {
        if (!o.has(key)) return fallback;
        var array=array(o,key);
        check(array.size()<=16,"Too many window choices");
        var result=new ArrayList<String>();
        for (var entry:array) {
            check(entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString(),"Expected a window binding");
            String name=entry.getAsString();
            check(supported.test(name) && !Set.of("control.run","control.halt","control.drive").contains(name),
                    "Unknown or reserved window binding "+name);
            check(!result.contains(name),"Repeated window binding "+name);
            result.add(name);
        }
        return List.copyOf(result);
    }
}
