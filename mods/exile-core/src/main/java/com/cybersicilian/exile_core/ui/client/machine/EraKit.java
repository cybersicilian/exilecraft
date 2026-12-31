package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** A pattern identifies the cut, never an operation. These choices affect the reading's physical
 * expression only. Ranges, bindings, thresholds, command targets and locks belong to the device. */
record EraKit(Map<Era,Pattern> defaults,Map<String,Map<Era,Pattern>> special) {
    record Fitting(String material,double time,double travel,double scale,double friction) {
        Travel adapt(Travel t,double high) {
            double reach=clamp(t.reach()*travel,.05,high);
            return new Travel(clamp((int)round(t.ms()*time),20,5000),reach,t.initial(),t.ease(),t.detents(),material);
        }
    }

    record Pattern(ResourceLocation sheet, Fitting base, Map<String,Fitting> devices,boolean equipped) {
        Fitting of(String id) { return devices.getOrDefault(id,base); }

        InstrumentRack.Dial fit(InstrumentRack.Dial dial) {
            if (!equipped) return dial;
            var f=of(dial.face().id());
            return new InstrumentRack.Dial(dial.id(),dial.face(),dial.source(),dial.page(),dial.title(),
                    dial.accent(),dial.span(),clamp(f.scale*dial.scale(),.58,1),dial.min(),dial.max(),
                    dial.threshold(),dial.speed(),dial.segments(),dial.decimals(),f.adapt(dial.travel(),720),
                    dial.event(),dial.sound(),dial.silent());
        }
        ControlRack.Switch fit(ControlRack.Switch control,Map<String,Material> materials) {
            if (!equipped) return control;
            var f=of(control.shape().id());
            double resistance=control.resistance();
            if (!Double.isFinite(resistance)) resistance=materials.get(f.material).resistance();
            return new ControlRack.Switch(control.id(),control.shape(),control.bindings(),control.title(),control.span(),
                    clamp(f.scale*control.scale(),.58,1),control.step(),control.coarse(),control.target(),
                    clamp(resistance*f.friction,.03,.94),clamp((int)round(control.returnMs()*f.time),35,2500),
                    control.guardMs(),f.adapt(control.travel(),control.shape().turn()?1-control.travel().initial():1.35),control.event(),control.sound(),control.silent(),control.rotary(),
                    control.onIndex(),control.legends());
        }
    }

    Pattern select(Era era,String assembly) {
        return special.getOrDefault(assembly,defaults).get(era);
    }

    static Set<String> devices() {
        var ids=new HashSet<String>();
        for (var face:InstrumentRack.Face.values()) ids.add(face.id());
        for (var shape:ControlRack.Shape.values()) ids.add(shape.id());
        return Set.copyOf(ids);
    }

    private static Fitting fitting(JsonObject o,Fitting prior,Map<String,Material> materials) {
        String material=text(o,"material",prior.material());
        check(materials.containsKey(material),"Unknown workmanship material "+material);
        return new Fitting(material,number(o,"time",.35,2.5,prior.time()),
                number(o,"travel",.5,1.35,prior.travel()),number(o,"scale",.65,1.15,prior.scale()),
                number(o,"friction",.35,1.75,prior.friction()));
    }

    static EraKit parse(JsonObject root,Map<String,JsonObject> plans,Map<String,Material> materials) {
        var defaults=new EnumMap<Era,Pattern>(Era.class);
        for (var era:Era.values()) {
            String material=switch(era) {
                case HEARTH -> "timber";
                case MILL -> "brass";
                case FOUNDRY -> "iron";
                case STAR -> "ceramic";
            };
            defaults.put(era,new Pattern(CabinetInk.FITTINGS,new Fitting(material,1,1,1,1),Map.of(),false));
        }
        var all=read(root,defaults,materials);
        var special=new HashMap<String,Map<Era,Pattern>>();
        for(var plan:plans.entrySet()) if (plan.getValue().has("workmanship"))
            special.put(plan.getKey(),read(plan.getValue(),all,materials));
        return new EraKit(all,Map.copyOf(special));
    }

    private static Map<Era,Pattern> read(JsonObject root,Map<Era,Pattern> base,Map<String,Material> materials) {
        if (!root.has("workmanship")) return Map.copyOf(base);
        var profiles=object(root,"workmanship");
        fields(profiles,"hearth","mill","foundry","star");
        var out=new EnumMap<Era,Pattern>(Era.class);
        var known=devices();
        for (var era:Era.values()) {
            String name=era.name().toLowerCase(Locale.ROOT);
            var prior=base.get(era);
            if (!profiles.has(name)) { out.put(era,prior);continue; }
            var p=object(profiles,name);
            fields(p,"material","sheet","time","travel","scale","friction","devices");
            var sheet=ResourceLocation.parse(identifier(text(p,"sheet",prior.sheet().toString())));
            check(sheet.getPath().startsWith("textures/") && sheet.getPath().endsWith(".png"),"Not a fitting sheet");
            var body=fitting(p,prior.base,materials);
            var faces=new HashMap<>(prior.devices());
            if (p.has("devices")) {
                var f=object(p,"devices");
                for (var id:f.keySet()) {
                    check(known.contains(id),"Unknown fitting "+id);
                    var variant=object(f,id);
                    fields(variant,"material","time","travel","scale","friction");
                    faces.put(id,fitting(variant,faces.getOrDefault(id,body),materials));
                }
            }
            out.put(era,new Pattern(sheet,body,Map.copyOf(faces),true));
        }
        return Map.copyOf(out);
    }
}
