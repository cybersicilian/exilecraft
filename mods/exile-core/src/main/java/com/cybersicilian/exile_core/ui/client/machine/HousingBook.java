package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Mounting dimensions are local to one control block, before the plate's existing scale.
 * Depth is in sixteenths of a block. An inset bench can use a shallower housing than a wall. */
record HousingBook(Map<Era, HousingBook.Shell> defaults, Map<String,Map<Era,HousingBook.Shell>> overrides) {
    static final double UNIT=.0015;
    static final Shell STANDARD=new Shell(1,11,12,1.24,.82,true,true,true);
    record Shell(double depth,double lip,double corner,double projection,double roundness,
                 boolean ears,boolean fasteners,boolean hinges,ConsoleSkin skin) {
        Shell(double depth,double lip,double corner,double projection,double roundness,
              boolean ears,boolean fasteners,boolean hinges) {
            this(depth,lip,corner,projection,roundness,ears,fasteners,hinges,ConsoleSkin.STANDARD);
        }
        double offset() { return depth/16; }
        double drawingDepth() { return offset()/UNIT; }
        double pick() { return offset()+.016*projection; }
    }

    Shell select(Era era,String plan) { return overrides.getOrDefault(plan,defaults).get(era); }

    static HousingBook parse(JsonObject root,Map<String,JsonObject> assemblies) {
        var baseline=new EnumMap<Era,Shell>(Era.class);
        for (var era:Era.values()) baseline.put(era,STANDARD);
        Map<Era,Shell> defaults=apply(root,baseline);
        var all=new HashMap<String,Map<Era,Shell>>();
        assemblies.forEach((key,d)->{
            if (d.has("housing")) all.put(key,apply(d,defaults));
        });
        return new HousingBook(defaults,Map.copyOf(all));
    }
    private static Map<Era,Shell> apply(JsonObject source,Map<Era,Shell> previous) {
        if (!source.has("housing")) return Collections.unmodifiableMap(previous);
        var data=object(source,"housing");
        fields(data,"all","hearth","mill","foundry","star");
        var local=new EnumMap<Era,Shell>(Era.class);
        for (var era:Era.values()) {
            Shell shape=previous.get(era);
            if (data.has("all")) shape=patch(object(data,"all"),shape);
            String id=era.name().toLowerCase(Locale.ROOT);
            local.put(era,data.has(id)?patch(object(data,id),shape):shape);
        }
        return Collections.unmodifiableMap(local);
    }
    private static Shell patch(JsonObject o,Shell prior) {
        fields(o,"depth","lip","corner","projection","roundness","ears","fasteners","hinges","skin");
        return new Shell(number(o,"depth",.35,2,prior.depth()),number(o,"lip",6,18,prior.lip()),
                number(o,"corner",5,22,prior.corner()),number(o,"projection",.75,1.75,prior.projection()),
                number(o,"roundness",0,1,prior.roundness()),flag(o,"ears",prior.ears()),
                flag(o,"fasteners",prior.fasteners()),flag(o,"hinges",prior.hinges()),
                o.has("skin")?prior.skin().patch(object(o,"skin")):prior.skin());
    }
    private static boolean flag(JsonObject o,String name,boolean value) {
        return o.has(name)?InstrumentBook.flag(o,name):value;
    }
}
