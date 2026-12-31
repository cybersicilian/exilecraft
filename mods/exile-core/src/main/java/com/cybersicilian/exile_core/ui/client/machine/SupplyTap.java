package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.google.gson.JsonObject;
import java.util.LinkedHashSet;
import java.util.List;

/** Identify one reading and its actual contents independently of the housing,
 * window position or viewing mode. A second glass shares the same measurement. */
record SupplyTap(int index,String source) {
    static SupplyTap parse(JsonObject obj) {
        fields(obj,"gauge","source");
        int n=whole(obj.get("gauge"),0,2);
        String key=string(obj,"source");
        check(channel("tank",key),"Expected a tank channel in the mechanism");
        return new SupplyTap(n,key);
    }

    static SupplyTap of(FaceLayout.Pocket p) {
        return switch(p.style()) {
            case GLASS,CELLS -> new SupplyTap(p.channel(),p.content());
            default -> null;
        };
    }

    String family() { return source.startsWith("charge")?"charge":"tank"; }

    boolean accepts(String key,PanelResource value) {
        var name=family();
        if(name.equals("tank")!=(value.kind()==PanelResource.Kind.FLUID))return false;
        return key.equals(name) || key.equals(value.key()) && key.equals(name+"."+value.port()+"."+value.slot());
    }

    /** The large public wall only observes fittings present on this module. */
    static List<SupplyTap> installed(Rig rig,WindowBook.Plan plan,int tile) {
        var taps=new LinkedHashSet<SupplyTap>();
        var displays=plan.displays();
        if(tile<=0)for(var p:plan.front().pockets()) {
            var tap=of(p);
            if(tap!=null)taps.add(tap);
        }
        if(tile<=0 || SightRail.active(tile,displays))
            for(var rail:displays.sights())taps.add(new SupplyTap(rail.index(),rail.source()));
        if(tile<=0 || displays.bay(tile)==DisplayPlan.Bay.DRIVE)
            for(var l:rig.layers())if(l.vessel()!=null)taps.add(l.vessel());
        return List.copyOf(taps);
    }

    static boolean channel(String name,String key) {
        if(name.equals(key))return true;
        if(!PanelResource.validKey(key) || !key.startsWith(name+"."))return false;
        // Bounds mirror PanelResource. Reject aliases such as tank.01.0 that can
        // never be emitted by a real port and would bypass duplicate detection.
        String[] s=key.split("\\.",-1);
        if(s.length!=3 || !s[1].matches("0|[1-9][0-9]{0,4}") || !s[2].matches("0|[1-9][0-9]{0,4}"))return false;
        return Integer.parseInt(s[1])<PanelResource.MAX_PORTS && Integer.parseInt(s[2])<=65535;
    }
}
