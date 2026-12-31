package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;

/** Choose a starting page for an island. This is a preference, never a grant. A
 * missing channel or a restricted operation is filtered by the normal instrument deck. */
record DisplayPlan(boolean solo,List<String> order,Map<Direction,List<String>> faces,Map<Role,String> beside,
                   List<Bay> bays,List<String> station,boolean controlsFirst,List<SightRail> sights) {
    enum Bay { DRIVE, GAUGES, STOCK, CYCLE, STATE, VENT }
    Bay bay(int index) {
        if(index<=0) throw new IllegalArgumentException("Station has no passive bay");
        return index<=bays.size()?bays.get(index-1):Bay.VENT;
    }
    static final DisplayPlan DEFAULT=new DisplayPlan(false,List.of("work","checks","meters","tune"),Map.of(),Map.of(),
            List.of(Bay.DRIVE,Bay.GAUGES,Bay.STOCK,Bay.CYCLE,Bay.STATE),
            List.of("drive","run","halt","redstone","direction"),true,List.of());

    DisplayPlan apply(JsonObject patch,Map<String,MachinePage> sections,List<ControlRack.Switch> fittings) {
        fields(patch,"solo","order","faces","beside","bays","station","controls_first","sights");
        var sides=new EnumMap<Direction,List<String>>(Direction.class);
        sides.putAll(faces);
        if (patch.has("faces")) {
            var overrides=object(patch,"faces");
            for(var key:overrides.keySet()) {
                var face=value(Direction.class,key);
                check(face.getStepY()==0,"Displays require a horizontal face");
                sides.put(face,read(array(overrides,key),sections));
            }
        }
        var ports=new EnumMap<Role,String>(Role.class);
        ports.putAll(beside);
        if (patch.has("beside")) {
            var overrides=object(patch,"beside");
            for(var key:overrides.keySet()) {
                var role=value(Role.class,key);
                check(role!=Role.PANEL && role!=Role.FRAME,"Expected a fitted resource port, meter or relay");
                ports.put(role,validate(string(overrides,key),sections));
            }
        }
        var passive=bays;
        var front=station;
        if (patch.has("bays")) {
            var ids=new ArrayList<Bay>();
            var list=array(patch,"bays");
            check(!list.isEmpty() && list.size()<=16,"Expected one to sixteen cabinet bays");
            for(var elem:list) {
                check(elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isString(),"Expected a cabinet bay");
                ids.add(value(Bay.class,elem.getAsString()));
            }
            check(ids.contains(Bay.DRIVE),"Keep a process window on the console");
            passive=List.copyOf(ids);
        }
        if (patch.has("station")) {
            var ids=new ArrayList<String>();
            var list=array(patch,"station");
            check(!list.isEmpty() && list.size()<=12,"Expected station controls");
            for(var elem:list) {
                check(elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isString(),"Expected a control");
                String id=elem.getAsString();
                check(!ids.contains(id) && fittings.stream().anyMatch(f->f.id().equals(id)),
                        "Unknown or repeated station control "+id);
                ids.add(id);
            }
            front=List.copyOf(ids);
        }
        return new DisplayPlan(patch.has("solo")?flag(patch,"solo"):solo,
                patch.has("order")?read(array(patch,"order"),sections):order,Map.copyOf(sides),Map.copyOf(ports),
                passive,front,patch.has("controls_first")?flag(patch,"controls_first"):controlsFirst,
                patch.has("sights")?SightRail.parse(array(patch,"sights")):sights);
    }

    private static List<String> read(JsonArray list,Map<String,MachinePage> sections) {
        check(!list.isEmpty() && list.size()<=12,"Expected one to twelve display assignments");
        var keys=new ArrayList<String>();
        for(var entry:list) {
            check(entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString(),"Expected a window name");
            keys.add(validate(entry.getAsString(),sections));
        }
        return List.copyOf(keys);
    }

    private static String validate(String id,Map<String,MachinePage> sections) {
        var builtin=MachinePage.stock(id);
        check(builtin==WORK || builtin==METERS || builtin==CHECKS || builtin==TUNE || sections.containsKey(id),
                "Unknown or screen-only display assignment "+id);
        return id;
    }

    MachinePage first(PanelShape shape,List<MachinePage> available) {
        if (shape==null || shape.count()==1 && !solo) return WORK;
        if(shape.joined() && controlsFirst && shape.primary()) return WORK;
        var neighbour=match(beside.get(shape.nearest()),available);
        if(neighbour!=null) return neighbour;
        var side=faces.get(shape.reference());
        if(side!=null && shape.onFace()<side.size()) {
            var preferred=match(side.get(shape.onFace()),available);
            if(preferred!=null) return preferred;
        }
        int n=0;
        for(var id:order) if(match(id,available)!=null) n++;
        if(n>0) {
            int at=shape.island()%n;
            for(var id:order) {
                var choice=match(id,available);
                if(choice!=null && at--==0) return choice;
            }
        }
        return WORK;
    }

    private static MachinePage match(String key,List<MachinePage> available) {
        if(key==null) return null;
        for(var page:available) if(key.equalsIgnoreCase(page.name())) return page;
        return null;
    }
}
