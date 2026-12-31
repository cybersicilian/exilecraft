package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile.rules.LookAtRules.Need;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Ordered, bounded explanations. No script fragments, formulas from a pack or gameplay effects. */
record StudyBook(List<Rule> rules,List<Identity> identities) {
    private static final Set<String> FITTINGS=Set.of("work","link","bus","contact_in","contact_out",
            "pilot","graduation","indicator","wire_key","page_key","fuel","condition","contactor");
    private static final Set<String> MACHINED=Set.of("part_guide","part_collar","part_seal",
            "part_bed","part_ram","part_rim","part_suspension");
    record Identity(Gate gate,String title) {}

    /** An ordinary die inherits its name. A custom texture must opt in, and a
     * different use for an existing die can declare a role with its own study. */
    static String component(JsonObject layer,InstrumentSprite sprite,Motion motion) {
        String name=text(layer,"component","");
        if(layer.has("component")) {
            if(name.equals("none"))return "";
            check(valid(name) && motion!=Motion.FALL,"Invalid component "+name);
            return name;
        }
        if(sprite==null || motion==Motion.FALL)return "";
        return switch(sprite) {
            case ARC,HEAT,FIRE,SPARK,HALO,FLECK -> "";
            default -> "part_"+sprite.name().toLowerCase(Locale.ROOT);
        };
    }
    private static boolean valid(String key) { return key.matches("part_[a-z][a-z0-9_]{0,42}"); }
    /** First matching local rule wins, including a failed requirement. A generic
     * label cannot undo a stricter per-machine or per-era rule. */
    String identify(String key,Era era,String plan,PanelKnowledge reader) {
        // A part can refine, never bypass, the assembly's local training gate.
        if(key.startsWith("part_") && identify("work",era,plan,reader)==null)return null;
        for (var row:identities) {
            if (!row.gate().matches(key,era,plan)) continue;
            if (!row.gate().meets(reader)) return null;
            return row.title().isEmpty()?"exile_core.fitting."+key:row.title();
        }
        return null;
    }

    enum Detail {
        FLOW, DRAIN, RESERVE, LOSS, CEILING, LIMITS, TREATMENT, QUALITY, REACTION,
        STABILITY, PRODUCTS, COMPOSITION, BATCHES, SUPPLY, BOTTLENECK, THROUGHPUT,
        RUNTIME, CYCLE, SERVICE, OPERATING_RANGE, SHORTFALL
    }
    record Rule(Gate gate,Detail detail) {
        boolean applies(String key,Era era,String plan,PanelKnowledge reader) {
            return gate.matches(key,era,plan) && gate.meets(reader);
        }
    }

    record Gate(Set<String> devices, Set<Era> eras, Set<String> plans, List<Need> needs) {
        boolean matches(String key,Era era,String plan) {
            return devices.contains(key) && (eras.isEmpty() || eras.contains(era))
                    && (plans.isEmpty() || plans.contains(plan));
        }
        boolean meets(PanelKnowledge reader) {
            for (var need:needs) if (reader.reads(need)) return true;
            return false;
        }
    }

    static StudyBook parse(JsonObject root,Map<String,JsonObject> assemblies) {
        var combined=new com.google.gson.JsonArray();
        for (var e:new java.util.TreeMap<>(assemblies).entrySet()) {
            if (!e.getValue().has("studies")) continue;
            for(var rule:array(e.getValue(),"studies")) {
                var local=rule.getAsJsonObject().deepCopy();
                check(!local.has("plans"),"A local study already belongs to one plan");
                var targets=new com.google.gson.JsonArray();
                targets.add(e.getKey());
                local.add("plans",targets);
                combined.add(local);
            }
        }
        if (root.has("studies")) combined.addAll(array(root,"studies"));
        var allowed=new HashSet<>(EraKit.devices());
        allowed.add("work");
        var result=new ArrayList<Rule>();
        var features=new HashSet<>(allowed);
        features.addAll(FITTINGS);
        features.addAll(MACHINED);
        for(var s:InstrumentSprite.values())features.add("part_"+s.name().toLowerCase(Locale.ROOT));
        var extra=new HashSet<String>();
        for(var plan:assemblies.values())if(plan.has("layers"))for(var e:array(plan,"layers")) {
            var l=e.getAsJsonObject();
            if(!l.has("component"))continue;
            String key=string(l,"component");
            if(key.equals("none"))continue;
            check(valid(key),"Invalid component "+key);
            if(!features.contains(key))extra.add(key);
        }
        features.addAll(extra);
        var named=new HashSet<String>();
        var identities=new ArrayList<Identity>();
        for (var row:combined) {
            check(row.isJsonObject() && result.size()+identities.size()<192,"Too many or invalid inspection rows");
            var o=row.getAsJsonObject();
            var detail=string(o,"detail").toUpperCase(Locale.ROOT);
            boolean identify=detail.equals("IDENTIFY");
            if (identify) fields(o,"devices","eras","plans","read","detail","title");
            else fields(o,"devices","eras","plans","read","detail");
            var devices=strings(o,"devices");
            check(!devices.isEmpty() && (identify?features:allowed).containsAll(devices),"Unknown study device "+devices);
            var plans=strings(o,"plans");
            check(assemblies.keySet().containsAll(plans),"Unknown study assembly "+plans);
            var eras=new HashSet<Era>();
            for(var id:strings(o,"eras")) eras.add(Era.valueOf(id.toUpperCase(Locale.ROOT)));
            var needs=new ArrayList<Need>();
            for(var text:strings(o,"read")) {
                var need=Need.parse(text);
                check(PanelKnowledge.SUBJECTS.contains(need.skill()) && need.level()<=99,"Unknown inspection requirement "+text);
                needs.add(need);
            }
            check(!needs.isEmpty(),"Each interpretation needs at least one skill");
            var gate=new Gate(devices,Set.copyOf(eras),plans,List.copyOf(needs));
            if (identify) {
                String title=o.has("title")?string(o,"title"):"";
                check(!o.has("title") || title.matches("[a-z0-9._-]{1,128}"),"Expected a translation key");
                for(String key:devices) if(extra.contains(key)) {
                    check(!title.isEmpty(),"A new component needs a translated title "+key);
                    named.add(key);
                }
                identities.add(new Identity(gate,title));
            } else result.add(new Rule(gate,Detail.valueOf(detail)));
        }
        check(named.containsAll(extra),"A custom component has no identification study");
        return new StudyBook(List.copyOf(result),List.copyOf(identities));
    }

    private static Set<String> strings(JsonObject o,String name) {
        if (!o.has(name)) return Set.of();
        var result=new HashSet<String>();
        for(var e:array(o,name)) {
            check(e.isJsonPrimitive() && e.getAsJsonPrimitive().isString(),"Expected "+name+" identifiers");
            String value=e.getAsString();
            check(result.size()<160 && value.length()<128 && result.add(value),"Repeated or oversized "+name);
        }
        return Set.copyOf(result);
    }
}
