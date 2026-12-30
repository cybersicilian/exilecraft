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
record StudyBook(List<Rule> rules) {
    enum Detail {
        FLOW, DRAIN, RESERVE, LOSS, CEILING, LIMITS, TREATMENT, QUALITY, REACTION,
        STABILITY, PRODUCTS, COMPOSITION, BATCHES, SUPPLY, BOTTLENECK, THROUGHPUT,
        RUNTIME, CYCLE, SERVICE, OPERATING_RANGE, SHORTFALL
    }
    record Rule(Set<String> devices, Set<Era> eras, Set<String> plans, List<Need> needs,Detail detail) {
        boolean applies(String key,Era era,String plan,PanelKnowledge reader) {
            if (!devices.contains(key) || !eras.isEmpty() && !eras.contains(era)
                    || !plans.isEmpty() && !plans.contains(plan)) return false;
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
        for (var row:combined) {
            check(row.isJsonObject() && result.size()<192,"Too many or invalid inspection rows");
            var o=row.getAsJsonObject();
            fields(o,"devices","eras","plans","read","detail");
            var devices=strings(o,"devices");
            check(!devices.isEmpty() && allowed.containsAll(devices),"Unknown study device "+devices);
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
            var kind=Detail.valueOf(string(o,"detail").toUpperCase(Locale.ROOT));
            result.add(new Rule(devices,Set.copyOf(eras),plans,List.copyOf(needs),kind));
        }
        return new StudyBook(List.copyOf(result));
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
