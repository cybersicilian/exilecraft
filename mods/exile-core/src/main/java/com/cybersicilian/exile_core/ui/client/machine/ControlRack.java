package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.multiblock.panel.PortLimit;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/** A local skin may choose supported gestures. Only the server offers the underlying operation and its range. */
final class ControlRack {
    enum Shape {
        RUN_HOLD, TOGGLE, KNIFE_SWITCH, REVERSER, START, STOP, RESET, JOG, KEY_SWITCH, ROCKER, MODE_BANK, PULL_CORD,
        SELECTOR, FINE_TUNE, VALVE, THUMBWHEELS, THROTTLE, FEED_RATE, LIMITS, MIXTURE, CRANK, PLUNGER, WINDER, SLIDE_GATE;
        String id() { return name().toLowerCase(Locale.ROOT); }
        boolean momentary() {
            return switch(this) {
                case START,STOP,RESET,JOG,PULL_CORD,CRANK,PLUNGER,WINDER -> true;
                default -> false;
            };
        }
        boolean turn() { return this==FINE_TUNE || this==VALVE || this==SELECTOR; }
        boolean binary() {
            return switch(this) {
                case RUN_HOLD,TOGGLE,KNIFE_SWITCH,REVERSER,START,STOP,KEY_SWITCH,ROCKER,PULL_CORD,SLIDE_GATE -> true;
                default -> false;
            };
        }
    }
    /** A short inscription on the physical detent. The full reading always comes from the server. */
    record Legend(String mark,int tint) {
        static List<Legend> read(JsonObject o,Shape shape) {
            if(!o.has("legends"))return List.of();
            check(shape==Shape.SELECTOR || shape==Shape.MODE_BANK,"Only selectors and banks have legends");
            var rows=array(o,"legends");
            check(rows.size()>=2 && rows.size()<=(shape==Shape.SELECTOR?7:6),"Invalid legend count");
            var result=new ArrayList<Legend>();
            var seen=new HashSet<String>();
            for(var item:rows) {
                String mark;
                int tint=-1;
                if(item.isJsonObject()) {
                    var entry=item.getAsJsonObject();
                    fields(entry,"mark","tint");
                    mark=string(entry,"mark");
                    check(shape==Shape.SELECTOR || !entry.has("tint"),"Only selector stops can be coloured");
                    tint=ConsoleSkin.colour(entry,"tint",-1);
                } else {
                    check(item.isJsonPrimitive() && item.getAsJsonPrimitive().isString(),"Expected a legend");
                    mark=item.getAsString();
                }
                check(mark.matches("[\\p{L}\\p{N}+&%<>/=|.-]{1,3}") &&
                        seen.add(mark.toUpperCase(Locale.ROOT)),"Invalid or duplicate legend");
                result.add(new Legend(mark,tint));
            }
            return List.copyOf(result);
        }
    }

    record Switch(String id, Shape shape, List<String> bindings, String title, int span, double scale,
                  int step, int coarse, int target, double resistance, int returnMs, int guardMs,
                  Travel travel, Event event, Clip sound, boolean silent, RotaryDrive rotary,
                  int onIndex,List<Legend> legends) {
        // Never apply partial or shifted captions to a different number of server options.
        Legend legend(int i,int count) {
            return count==legends.size()?legends.get(i):null;
        }
        double togglePosition(double position) {
            return onIndex==0?position:1-position;
        }
        Part part(boolean returning) {
            var t=returning?new Travel(returnMs,travel.reach(),travel.initial(),Easing.SPRING,List.of(),travel.material()):travel;
            return new Part(Kind.BUTTON,id,new Area(0,0,1,1),t);
        }
        Material material(Material base) {
            return Double.isFinite(resistance)?new Material(base.weight(),resistance,base.damping(),base.sounds()):base;
        }
    }

    private ControlRack() {}

    static RackSpec<Switch> parse(JsonObject root, Map<String,JsonObject> assemblies,
                                  Map<String,Material> materials, Predicate<String> soundExists) {
        return RackSpec.parse("controls",root,assemblies,o->parse(o,materials,soundExists),Switch::id,
                (base,edit)->{
                    boolean changed=edit.has("shape") && !string(edit,"shape").equals(string(base,"shape"));
                    if(changed || edit.has("bind") && !edit.get("bind").equals(base.get("bind"))) {
                        base.remove("on_index");
                        base.remove("legends");
                    }
                    if(changed) {
                        base.remove("sweep");
                        base.remove("fine_steps");
                    }
                });
    }

    private static Switch parse(JsonObject o,Map<String,Material> materials,Predicate<String> sounds) {
        fields(o,"id","shape","bind","title","span","scale","step","coarse","target","ms","reach","start",
                "detents","ease","return_ms","resistance","material","guard_ms","event","sound","silent","sweep","fine_steps","on_index","legends");
        Shape shape=value(Shape.class,string(o,"shape"));
        check(!o.has("on_index") || shape==Shape.TOGGLE,"Only toggles have an on index");
        String id=text(o,"id",shape.id());
        check(id.matches("[a-z][a-z0-9_.-]{0,63}"),"Invalid fitting ID");
        var bindings=new ArrayList<String>();
        if (o.has("bind") && o.get("bind").isJsonArray()) {
            for (var entry:array(o,"bind")) {
                check(entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString(),"Expected a setting");
                bindings.add(entry.getAsString());
            }
        } else bindings.add(string(o,"bind"));
        int count=switch(shape) { case LIMITS -> 2; case MIXTURE -> 3; default -> 1; };
        check(bindings.size()==count && new HashSet<>(bindings).size()==count,"Invalid axis count for "+shape);
        for (String bind:bindings) {
            boolean setting=bind.matches("setting\\.[a-z0-9_.-]{1,48}");
            boolean numeric=bind.startsWith("adjust.") && PortLimit.byId(bind.substring(7)).isPresent();
            boolean lock=bind.matches("lock\\.(?:in|out)\\.([0-9]|[12][0-9]|3[01])");
            check(switch(shape) {
                case CRANK,PLUNGER,WINDER -> bind.equals("action.stroke");
                case RESET -> bind.equals("action.reset");
                case FINE_TUNE,VALVE,THUMBWHEELS,THROTTLE,FEED_RATE,LIMITS,MIXTURE -> numeric;
                case JOG -> setting || numeric;
                case KEY_SWITCH,ROCKER,TOGGLE,SLIDE_GATE -> setting || lock;
                default -> setting;
            },"Unsupported "+shape+" binding "+bind);
        }
        if (shape==Shape.LIMITS)
            check(bindings.equals(List.of("adjust.low","adjust.high")),"Limits require paired watermarks");
        String title=text(o,"title","exile_core.machine.switch."+shape.id());
        check(title.matches("[a-z0-9_.-]{1,192}"),"Invalid control title");
        String material=text(o,"material","body");
        check(material.equals("body") || materials.containsKey(material),"Unknown switch material "+material);
        var detents=new ArrayList<Double>();
        if (o.has("detents")) for (var e:array(o,"detents")) {
            double step=decimal(e,0,1);
            check(detents.isEmpty() || step>detents.getLast(),"Unordered control detents");
            detents.add(step);
        }
        check(detents.isEmpty() || detents.size()<=128 && detents.getFirst()==0 && detents.getLast()==1
                && (shape.binary()?detents.size()==2:bindings.size()==1 && !shape.momentary()),"Invalid control detents");
        int target=switch(shape) { case START -> 0; case STOP,PULL_CORD -> 1; default -> -1; };
        if (o.has("target")) {
            check(target!=-1,"This control has no fixed target");
            target=integer(o,"target",0,1);
        }
        int step=o.has("step")?integer(o,"step",1,65537):1;
        var travel=new Travel(o.has("ms")?integer(o,"ms",30,4000):220,number(o,"reach",.05,1.35,1),
                number(o,"start",-.25,.25,0),value(Easing.class,text(o,"ease",shape.binary()?"detent":"spring")),
                List.copyOf(detents),material);
        if(shape.turn())check(travel.initial()>=0 && travel.initial()+travel.reach()<=1.000001,
                "Rotary stops must fit on the graduated face");
        return new Switch(id,shape,List.copyOf(bindings),title,o.has("span")?integer(o,"span",1,2):1,
                number(o,"scale",.55,1,1),step,o.has("coarse")?integer(o,"coarse",step,65537):Math.min(65537,step*10),
                target,number(o,"resistance",.05,.95,Double.NaN),o.has("return_ms")?integer(o,"return_ms",30,3000):180,
                o.has("guard_ms")?integer(o,"guard_ms",750,15000):4200,travel,
                value(Event.class,text(o,"event",shape.binary()?"snap":"click")),RackSpec.clip(o,sounds),flag(o,"silent"),RotaryDrive.parse(o,shape),
                o.has("on_index")?integer(o,"on_index",0,1):0,Legend.read(o,shape));
    }
}
