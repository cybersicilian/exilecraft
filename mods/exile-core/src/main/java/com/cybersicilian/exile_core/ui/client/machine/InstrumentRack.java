package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Pure resource contract. A face is independent of a machine and numeric faces may share a channel. */
final class InstrumentRack {
    enum Page { METERS, CHECKS }
    enum Face {
        PRESSURE, HEAT, TANK, FLOW, SPEED, LOAD, BALANCE, CHARGE, OUTPUT, CYCLE, SIGNAL, HISTORY,
        BATCH_SUPPLY, OUTLET, PORT_FINDER, CYCLE_STAGE, POWER_RESERVE, INTERLOCKS, DIRECTION, WEAR, FAULT_LOG;
        boolean measurement() { return ordinal()<=HISTORY.ordinal(); }
        String id() { return name().toLowerCase(Locale.ROOT); }
    }
    private static final Set<String> CHANNELS=Set.of("pressure","heat","tank","flow","speed","load","balance",
            "charge","output","cycle","signal","outlet","direction","wear","progress");
    record Dial(String id, Face face, String source, Page page, String title, int accent, int span,
                double scale, double min, double max, double threshold, double speed, int segments,
                int decimals, Travel travel, Event event, Clip sound, boolean silent) {
        Part part() { return new Part(Kind.NEEDLE,id,new Area(0,0,1,1),travel); }
        double floor(double ceiling) {
            return Double.isFinite(min)?min:face==Face.BALANCE?-ceiling:0;
        }
        double ceiling(double capacity,double measured) {
            if (Double.isFinite(max)) return max;
            if (capacity>0) return capacity;
            // Auto ranges are for unbounded numeric sources only. Never turn a range into a capacity.
            double above=Math.max(1,Math.abs(measured));
            return Math.pow(10,Math.ceil(Math.log10(above)));
        }
    }
    private InstrumentRack() {}

    static RackSpec<Dial> parse(JsonObject root, Map<String,JsonObject> assemblies,
                                Map<String,Material> materials, Predicate<String> soundExists) {
        return RackSpec.parse("instruments",root,assemblies,o->parse(o,materials,soundExists),Dial::id);
    }

    private static Dial parse(JsonObject o, Map<String,Material> materials, Predicate<String> sounds) {
        fields(o,"id","shape","bind","page","title","accent","span","scale","min","max","threshold","speed",
                "segments","decimals","ms","ease","reach","start","material","event","sound","silent");
        var face=value(Face.class,string(o,"shape"));
        String id=text(o,"id",face.id()), bind=string(o,"bind");
        check(id.matches("[a-z][a-z0-9_.-]{0,63}"),"Invalid instrument ID");
        boolean numeric=bind.matches("(?:tank|charge|flow|balance)\\.[0-9]{1,3}\\.[0-9]{1,5}")
                || CHANNELS.contains(bind) || bind.matches("gauge\\.([0-9]|[12][0-9]|3[01])")
                || bind.matches("(?:extra|gate)\\.[a-z0-9_.-]{1,52}");
        check(switch(face) {
            case HISTORY -> bind.equals("record");
            case PORT_FINDER -> bind.equals("ports");
            case BATCH_SUPPLY -> bind.equals("supplies");
            case CYCLE_STAGE -> bind.equals("stage");
            case INTERLOCKS -> bind.equals("gates");
            case FAULT_LOG -> bind.equals("log");
            case OUTLET -> bind.equals("outlet");
            case DIRECTION -> bind.equals("direction");
            default -> numeric;
        },"Incompatible "+face+" source "+bind);
        String title=text(o,"title","exile_core.machine.dial."+face.id());
        check(title.matches("[a-z0-9_.-]{1,192}"),"Invalid title "+title);
        String material=text(o,"material","body");
        check(material.equals("body") || materials.containsKey(material),"Unknown meter material "+material);
        var travel=new Travel(o.has("ms")?integer(o,"ms",30,5000):360,number(o,"reach",.05,720,1),
                number(o,"start",-360,360,0),value(Easing.class,text(o,"ease","spring")),List.of(),material);
        String tint=text(o,"accent","ffb532");
        check(tint.matches("[0-9a-fA-F]{6}"),"Use six digits for an accent");
        double low=number(o,"min",-1e15,1e15,Double.NaN), high=number(o,"max",1e-6,1e15,Double.NaN);
        check(!Double.isFinite(low) || Double.isFinite(high) && high>low,"Invalid meter range");
        double limit=number(o,"threshold",-1e15,1e15,Double.NaN);
        if (Double.isFinite(limit) && Double.isFinite(high))
            check(limit<=high && limit>=(Double.isFinite(low)?low:face==Face.BALANCE?-high:0),"Threshold outside range");
        Clip clip=RackSpec.clip(o,sounds);
        return new Dial(id,face,bind,value(Page.class,string(o,"page")),title,Integer.parseInt(tint,16),
                o.has("span")?integer(o,"span",1,2):1,number(o,"scale",.55,1,1),low,high,limit,
                number(o,"speed",.02,12,1),o.has("segments")?integer(o,"segments",2,32):10,
                o.has("decimals")?integer(o,"decimals",0,4):1,travel,
                value(Event.class,text(o,"event","click")),clip,flag(o,"silent"));
    }
}
