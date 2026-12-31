package com.cybersicilian.exile_core.ui.client.machine;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Client-side instruments. A binding can select a value the server sent, never instantiate a class,
 * invent a packet or grant a capability. The press and the validation harness use the same parser.
 */
record InstrumentBook(Map<String, Layout> layouts, Map<String, Material> materials,
                      Map<String, Rig> machines, Map<String, Rig> signatures, Map<String, Rig> hosts, Rig fallback,
                      RackSpec<InstrumentRack.Dial> rack, RackSpec<ControlRack.Switch> controls, SurfaceBook world,
                      EraKit craft, StudyBook studies, HousingBook housing, MediumBook media, WindowBook windows,
                      WorkingBook working) {
    static final int WIDTH = 528, HEIGHT = 330;

    enum Kind { LAMP, LEVER, SELECTOR, TOGGLE, BUTTON, NEEDLE, CHART, ENGINE, CRANK,
        BUFFER, TRACK, RECIPE, SOCKETS, INVENTORY, MODEL }
    enum Event { PRESS, SNAP, CLICK, RELEASE, START, CYCLE, SEAT, WARNING }
    enum Motion { FIXED, TURN, SWING, SLIDE, LIFT, PULSE, HEAT, FALL, STAMP, STRIKE, IMPACT, SHAKE, EXTEND }
    enum Easing { LINEAR, SMOOTH, DETENT, SPRING }
    enum Visible { ALWAYS, WORKING, LOADED, OUTPUT, FAULT }
    enum Face { WORKSHOP, METERS, COMBINED }
    enum Linkage { ROD, SIEVE, NONE }
    enum Clock { AUTO, BATCH, RUNNING, READING, RPM, INTERVAL, PULSE }

    record Area(int x, int y, int w, int h) {
        int end() { return x + w; }
        int bottom() { return y + h; }
        double cx() { return x + w * .5; }
        double cy() { return y + h * .5; }
        boolean has(double px, double py) { return px >= x && py >= y && px < end() && py < bottom(); }
        boolean touches(Area b) { return x < b.end() && end() > b.x && y < b.bottom() && bottom() > b.y; }
    }
    record Clip(String sound, float volume, float pitch, int restMs) {}
    record Material(double weight, double resistance, double damping, Map<Event, Clip> sounds) {}
    record Travel(int ms, double reach, double initial, Easing ease, List<Double> detents, String material) {
        double position(int i, int count) {
            return detents.size() == count ? detents.get(i) : i / (double) Math.max(1, count - 1);
        }
        int closest(double value, int count) {
            int i = 0;
            while (i + 1 < count && value > (position(i, count) + position(i + 1, count)) * .5) i++;
            return i;
        }
    }
    record Part(Kind kind, String bind, Area area, Travel travel) {
        String key() { return bind.substring(bind.indexOf('.') + 1); }
        int index() { return Integer.parseInt(key()); }
    }
    record Layout(List<Part> parts, Map<String, Part> byBinding) {
        Part get(String name) { return byBinding.get(name); }
    }
    record Pin(double u, double v) {}
    record Hinge(double x, double y) {}
    record Layer(String art, InstrumentSprite sprite, Area area, Motion motion, double x, double y, double angle,
                 double speed, double offset, double ox, double oy, double rotation,
                 double bounce, Visible when, Pin pin, Hinge hinge, SupplyTap vessel, String component) {}
    record Rig(String id, String material, String layout, Face face, Clock clock, Linkage linkage,
               boolean firebox, double speed, int period, double reach, int source, String reverse,
               List<Layer> layers) {}

    Rig find(String machine, String signature) {
        return machines.getOrDefault(machine, signatures.getOrDefault(signature, fallback));
    }

    /** A formed definition, a particular block, a named station role, then its block entity family. */
    Rig host(String block, String titleKey, String entity) {
        return machines.getOrDefault(block, hosts.getOrDefault("block/"+block,
                hosts.getOrDefault("title/"+titleKey, hosts.getOrDefault("entity/"+entity, fallback))));
    }

    /** Parse as a single unit. Never install a half-applied pack. */
    static InstrumentBook parse(JsonObject root, Map<String, JsonObject> assemblies, Predicate<String> soundExists) {
        fields(root, "version", "materials", "layouts", "instruments", "controls", "world", "studies", "workmanship", "housing", "media", "windows");
        check(integer(root, "version", 1, 1) == 1, "version");
        Map<String, Material> materials = new HashMap<>();
        object(root, "materials").entrySet().forEach(e -> {
            var m = e.getValue().getAsJsonObject();
            fields(m, "resistance", "damping", "weight", "sounds");
            var sounds = new EnumMap<Event, Clip>(Event.class);
            object(m, "sounds").entrySet().forEach(pair -> {
                var c = pair.getValue().getAsJsonObject();
                fields(c, "sound", "volume", "pitch", "rest_ms");
                var key = identifier(string(c, "sound"));
                check(soundExists.test(key), "Unknown sound " + key);
                var event = value(Event.class, pair.getKey());
                check(sounds.put(event, new Clip(key, (float) number(c,"volume",0,1),
                        (float) number(c,"pitch",.5,2), integer(c,"rest_ms",0,10000))) == null, "Duplicate sound");
            });
            check(sounds.size() == Event.values().length, "Missing sound in " + e.getKey());
            materials.put(e.getKey(), new Material(number(m, "weight", .2, 3), number(m, "resistance", .05, .95),
                    number(m, "damping", .35, 2), Map.copyOf(sounds)));
        });
        for (var k : List.of("timber", "brass", "iron", "ceramic")) check(materials.containsKey(k), "Missing material " + k);
        var layouts = new HashMap<String, Layout>();
        var plans = object(root, "layouts");
        plans.entrySet().forEach(e -> layouts.put(e.getKey(), layout(parts(e.getValue(), plans), materials)));
        Map<String, Rig> machines = new HashMap<>(), signatures = new HashMap<>(), hosts = new HashMap<>();
        Rig fallback = null;
        for (var entry : assemblies.entrySet()) {
            String id = entry.getKey();
            try {
                var d = entry.getValue();
                fields(d, "machines", "signatures", "hosts", "material", "layout", "face", "clock", "linkage", "source", "reverse",
                        "firebox", "speed", "period", "reach", "layers", "instruments", "controls", "workmanship", "studies", "housing", "media", "windows", "working_parts");
                String material = text(d, "material", "era"), layout = text(d, "layout", "standard");
                check(layouts.containsKey(layout), "Unknown layout " + layout);
                check(material.equals("era") || materials.containsKey(material), "Unknown material " + material);
                List<Layer> layers = new ArrayList<>();
                for (var layer : array(d, "layers")) layers.add(layer(layer.getAsJsonObject()));
                check(!layers.isEmpty() && layers.size() <= 64, "Use 1–64 layers");
                var clock = value(Clock.class, text(d,"clock","auto"));
                String source = text(d, "source", "progress"), reverse = text(d, "reverse", "");
                boolean gauge = source.matches("gauge\\.[0-9]{1,2}");
                boolean shaft = clock == Clock.RPM || clock == Clock.INTERVAL;
                check(gauge ? shaft || clock == Clock.READING : source.equals("progress") && !shaft,
                        "Unknown or incompatible clock source " + source);
                check(reverse.isEmpty() || clock == Clock.RPM && reverse.matches("setting\\.[a-z0-9_.-]+"),
                        "Invalid reverse binding");
                check(reverse.isEmpty() || layouts.get(layout).get(reverse)!=null, "Unknown reverse setting");
                var rig = new Rig(id, material, layout, value(Face.class, string(d,"face")),
                        clock, value(Linkage.class, text(d,"linkage","none")),
                        flag(d,"firebox"), number(d,"speed",.05,20,1), integer(d,"period",100,60000),
                        number(d,"reach",.1,12,3.2), gauge ? Integer.parseInt(source.substring(6)) : -1,
                        reverse.isEmpty() ? "" : reverse.substring(8), List.copyOf(layers));
                long pins = layers.stream().filter(l -> l.pin()!=null).count();
                check(pins == (rig.linkage()==Linkage.NONE?0:1), "A crank linkage needs one permanent pin");
                if (rig.linkage()==Linkage.SIEVE)
                    check(layers.stream().anyMatch(l -> l.pin()!=null && l.motion()==Motion.SHAKE), "Missing suspended sieve");
                if (id.equals("exile_core:default")) fallback = rig;
                else check(array(d,"machines").size()>0 || d.has("hosts") && array(d,"hosts").size()>0
                                || d.has("signatures") && array(d,"signatures").size()>0,
                        "Unbound assembly");
                for (var m : array(d,"machines")) {
                    var key = identifier(m.getAsString());
                    check(machines.putIfAbsent(key,rig) == null, "Duplicate controller " + key);
                }
                if (d.has("hosts")) for (var h : array(d,"hosts")) {
                    var key = h.getAsString();
                    check(key.matches("title/[a-zA-Z0-9_.-]+|(?:block|entity)/[a-z0-9_.-]+:[a-z0-9_./-]+")
                            && !key.contains("..") && hosts.putIfAbsent(key,rig) == null, "Invalid or duplicate host " + key);
                }
                if (d.has("signatures")) for (var s : array(d,"signatures")) {
                    var key = s.getAsString();
                    check(key.matches("[a-z0-9_]+") && signatures.putIfAbsent(key,rig) == null, "Conflicting signature " + key);
                }
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("Invalid machine instruments " + id + " — " + ex.getMessage(), ex);
            }
        }
        check(fallback != null, "No default machine");
        var dials=InstrumentRack.parse(root,assemblies,materials,soundExists);
        var switches=ControlRack.parse(root,assemblies,materials,soundExists);
        return new InstrumentBook(Map.copyOf(layouts), Map.copyOf(materials), Map.copyOf(machines),
                Map.copyOf(signatures), Map.copyOf(hosts), fallback, dials, switches, SurfaceBook.parse(root),
                EraKit.parse(root,assemblies,materials),StudyBook.parse(root,assemblies),
                HousingBook.parse(root,assemblies),MediumBook.parse(root,assemblies).validate(dials,switches),
                WindowBook.parse(root,assemblies,dials,switches),WorkingBook.parse(assemblies));
    }

    /** A derived layout may patch named parts of a concrete layout, with no recursive inheritance. */
    private static JsonArray parts(JsonElement plan, JsonObject plans) {
        if (plan.isJsonArray()) return plan.getAsJsonArray();
        var derived = plan.getAsJsonObject();
        fields(derived, "base", "replace");
        var base = array(plans, string(derived,"base"));
        var changes = object(derived,"replace").deepCopy();
        var result = new JsonArray();
        for (var element : base) {
            var part = element.getAsJsonObject().deepCopy();
            var patch = changes.remove(string(part,"bind"));
            if (patch != null) patch.getAsJsonObject().entrySet().forEach(e -> part.add(e.getKey(),e.getValue()));
            result.add(part);
        }
        check(changes.size()==0, "Unknown instrument in layout " + changes.keySet());
        return result;
    }

    private static Layout layout(JsonArray entries, Map<String,Material> materials) {
        List<Part> parts = new ArrayList<>();
        Map<String,Part> lookup = new HashMap<>();
        check(entries.size() <= 48, "Too many instruments");
        for (var e : entries) {
            var p = e.getAsJsonObject();
            fields(p,"kind","bind","box","ms","reach","start","ease","detents","material");
            var kind = value(Kind.class, string(p,"kind"));
            var name = string(p,"bind");
            var area = bounds(p, WIDTH, HEIGHT);
            String material = text(p,"material","body");
            check(material.equals("body") || materials.containsKey(material), "Unknown material " + material);
            List<Double> detents = new ArrayList<>();
            if (p.has("detents")) for (var step : array(p,"detents")) {
                double v = decimal(step,0,1);
                check(detents.isEmpty() || detents.getLast() < v, "Unordered detents");
                detents.add(v);
            }
            check(detents.isEmpty() || detents.size() <= 16 && detents.getFirst() == 0 && detents.getLast() == 1,
                    "Detents must cover full travel");
            var travel = new Travel(p.has("ms") ? integer(p,"ms",30,4000) : 200, number(p,"reach",-720,720,1),
                    number(p,"start",-360,360,0), value(Easing.class,text(p,"ease","spring")),List.copyOf(detents),material);
            var part = new Part(kind,name,area,travel);
            boolean valid = switch (kind) {
                case LEVER, SELECTOR, TOGGLE -> name.matches("setting\\.[a-z0-9_.-]+");
                case NEEDLE -> name.matches("gauge\\.[0-9]{1,2}");
                case CRANK -> name.equals("action.stroke");
                case BUTTON -> name.equals("action.locate");
                case ENGINE -> name.equals("drive");
                case CHART -> name.equals("record");
                case BUFFER -> name.equals("flow.in") || name.equals("flow.out");
                case LAMP -> name.equals("state");
                case TRACK -> name.equals("progress");
                case RECIPE -> name.equals("recipe");
                case MODEL -> name.equals("ports");
                case INVENTORY -> name.equals("inventory");
                case SOCKETS -> name.equals("upgrades");
            };
            check(valid && lookup.putIfAbsent(name, part) == null, "Bad or repeated control " + name);
            boolean moving = kind == Kind.LEVER || kind == Kind.SELECTOR || kind == Kind.TOGGLE || kind == Kind.NEEDLE;
            check(!moving || Math.abs(travel.reach) > 0, "Empty travel " + name);
            zone(part);
            for (var prior : parts) {
                boolean nested = kind == Kind.ENGINE && nested(prior.kind) || prior.kind == Kind.ENGINE && nested(kind)
                        || kind == Kind.CRANK && prior.kind == Kind.NEEDLE || prior.kind == Kind.CRANK && kind == Kind.NEEDLE;
                check(nested || !prior.area.touches(area), "Overlapping instruments " + name + " and " + prior.bind);
            }
            parts.add(part);
        }
        for (var required : List.of("state","drive","record","flow.in","flow.out","progress","recipe",
                "ports","upgrades","inventory","action.locate","action.stroke","gauge.0","gauge.1"))
            check(lookup.containsKey(required),"Missing " + required);
        var drive = lookup.get("drive").area();
        for (var part : parts) if (nested(part.kind())) {
            check(drive.has(part.area.x,part.area.y) && drive.has(part.area.end()-1,part.area.bottom()-1),
                    "Instrument outside engine " + part.bind);
        }
        check(lookup.get("action.stroke").area().x()-drive.x() >= 90, "No room for crank linkage");
        return new Layout(List.copyOf(parts),Map.copyOf(lookup));
    }

    // The shared chassis has a fixed header and drawers. Reject layouts that would draw across
    // a seam, hide an input behind the ledger or leave less than one physical control to grip.
    private static void zone(Part part) {
        Area a=part.area();
        int x=a.x(), y=a.y(), w=a.w(), h=a.h(), end=a.end(), bottom=a.bottom();
        boolean sound=switch (part.kind()) {
            case LAMP -> x>=173 && end<=205 && bottom<=27 && w>=16 && h>=16;
            case LEVER, SELECTOR -> x>=11 && end<=103 && y>=27 && bottom<=143
                    && w>=65 && h>=(part.kind()==Kind.LEVER?50:28);
            case ENGINE -> x>=104 && end<=324 && y>=27 && bottom<=143 && w>=180 && h>=110;
            case NEEDLE -> w>=76 && h>=85 && part.index()<=1;
            case CRANK -> w>=66 && h>=90;
            case BUTTON, TOGGLE, CHART -> x>=324 && end<=517 && y>=27 && bottom<=143
                    && w>=(part.kind()==Kind.CHART?140:42) && h>=(part.kind()==Kind.CHART?54:28);
            case BUFFER, RECIPE, TRACK -> x>=11 && end<=517 && y>=145 && bottom<=202
                    && (part.kind()==Kind.BUFFER ? w>=94 && h>=40 : w>=168 && h>=(part.kind()==Kind.TRACK?33:13));
            case SOCKETS, INVENTORY, MODEL -> x>=10 && end<=518 && y>=205 && bottom<=320
                    && switch(part.kind()) {
                        case SOCKETS -> w>=85 && h>=102;
                        case INVENTORY -> w>=240 && h>=107;
                        default -> w>=78 && h>=78;
                    };
        };
        check(sound, "Invalid instrument dimensions or bay " + part.bind());
        double reach=part.travel().reach();
        switch(part.kind()) {
            case BUTTON -> check(reach>0 && reach<=6,"Invalid spring travel");
            case LEVER -> check(reach>=12 && reach<=50,"Invalid lever travel");
            case TOGGLE -> check(reach>=5 && reach<=14,"Invalid toggle travel");
            case CRANK -> check(reach>0 && reach<=360,"Invalid crank travel");
            default -> {}
        }
    }

    private static boolean nested(Kind k) { return k == Kind.NEEDLE || k == Kind.CRANK; }

    private static Layer layer(JsonObject q) {
        fields(q,"art","box","motion","x","y","angle","speed","offset","ox","oy","rotation","pin","when","bounce","hinge","vessel","component");
        var name = string(q,"art");
        InstrumentSprite sprite = null;
        if (name.contains(":")) check(identifier(name).endsWith(".png"), "A texture must be a PNG");
        else sprite = value(InstrumentSprite.class,name);
        var motion = value(Motion.class,text(q,"motion","fixed"));
        var when=value(Visible.class,text(q,"when","always"));
        Pin pin=null;
        if (q.has("pin")) {
            var coords=array(q,"pin");
            check(coords.size()==2 && when==Visible.ALWAYS && motion!=Motion.FALL && motion!=Motion.HEAT
                    && motion!=Motion.PULSE && motion!=Motion.IMPACT && motion!=Motion.FIXED, "Crank pin must be on a permanent moving part");
            pin=new Pin(decimal(coords.get(0),0,1),decimal(coords.get(1),0,1));
        }
        Hinge hinge=null;
        if (q.has("hinge")) {
            var point=array(q,"hinge");
            check(point.size()==2 && !q.has("ox") && !q.has("oy"), "Use one pivot origin");
            hinge=new Hinge(decimal(point.get(0),0,160),decimal(point.get(1),0,112));
        }
        var box=bounds(q,160,112);
        check(motion!=Motion.EXTEND || box.h()+number(q,"y",-112,112)>0,"Inverted extension");
        check(!q.has("bounce") || motion==Motion.SHAKE,"Bounce requires a shaking layer");
        SupplyTap vessel=null;
        if(q.has("vessel")) {
            check(sprite==InstrumentSprite.VIAL && when==Visible.ALWAYS,
                    "Only a permanently visible vial can carry a liquid");
            check(motion==Motion.FIXED || motion==Motion.SLIDE || motion==Motion.LIFT || motion==Motion.SHAKE,
                    "A sight stays upright throughout travel");
            check(number(q,"rotation",-360,360,0)==0 && box.w()>=10 && box.h()>=20,"Invalid sight dimensions");
            vessel=SupplyTap.parse(object(q,"vessel"));
        }
        return new Layer(name,sprite,box,motion,number(q,"x",-160,160,0),
                number(q,"y",-112,112,0),number(q,"angle",-720,720,0),number(q,"speed",.01,20,1),
                number(q,"offset",-2,2,0),number(q,"ox",0,1,.5),number(q,"oy",0,1,.5),
                number(q,"rotation",-360,360,0),number(q,"bounce",0,12,0),when,pin,hinge,vessel,StudyBook.component(q,sprite,motion));
    }

    private static Area bounds(JsonObject q,int w,int h) {
        var a = array(q,"box");
        check(a.size()==4,"Expected x, y, width, height");
        var b = new Area(whole(a.get(0),0,w), whole(a.get(1),0,h), whole(a.get(2),1,w), whole(a.get(3),1,h));
        check(b.end() <= w && b.bottom() <= h, "Outside cabinet " + b);
        return b;
    }

    static void fields(JsonObject o,String... keys) {
        var allowed = Set.of(keys);
        for (var k : o.keySet()) check(allowed.contains(k),"Unknown attribute " + k);
    }
    static String identifier(String id) {
        check(id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") && !id.contains(".."), "Invalid id " + id);
        return id;
    }
    static String string(JsonObject o,String k) {
        check(o.has(k) && o.get(k).isJsonPrimitive() && o.getAsJsonPrimitive(k).isString(), "Missing string " + k);
        return o.get(k).getAsString();
    }
    static String text(JsonObject o,String k,String fallback) { return o.has(k) ? string(o,k) : fallback; }
    static JsonObject object(JsonObject o,String k) {
        check(o.has(k) && o.get(k).isJsonObject(),"Missing object " + k);
        return o.getAsJsonObject(k);
    }
    static JsonArray array(JsonObject o,String k) {
        check(o.has(k) && o.get(k).isJsonArray(),"Missing array " + k);
        return o.getAsJsonArray(k);
    }
    static boolean flag(JsonObject o,String k) {
        if (!o.has(k)) return false;
        check(o.get(k).isJsonPrimitive() && o.getAsJsonPrimitive(k).isBoolean(), "Expected boolean " + k);
        return o.get(k).getAsBoolean();
    }
    static <T extends Enum<T>> T value(Class<T> type,String key) {
        return Enum.valueOf(type,key.toUpperCase(Locale.ROOT));
    }
    static double decimal(JsonElement e,double low,double high) {
        check(e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber(),"Missing number");
        double n=e.getAsDouble();
        check(Double.isFinite(n) && n>=low && n<=high,"Outside range " + n);
        return n;
    }
    static double number(JsonObject o,String k,double low,double high) { return decimal(o.get(k),low,high); }
    static double number(JsonObject o,String k,double low,double high,double d) {
        return o.has(k) ? number(o,k,low,high) : d;
    }
    static int integer(JsonObject o,String k,int lo,int hi) { return whole(o.get(k),lo,hi); }
    static int whole(JsonElement e,int min,int max) {
        double n=decimal(e,min,max);
        check(n == (int)n,"Expected integer");
        return (int)n;
    }
    static void check(boolean ok,String reason) { if (!ok) throw new IllegalArgumentException(reason); }
}
