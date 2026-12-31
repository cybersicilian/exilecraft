package com.cybersicilian.exile_core.ui.client.machine;

import java.util.function.BiConsumer;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Ordered, bounded banks. Resolve references once on pack reload. Asterisk includes remaining defaults. */
record RackSpec<T>(List<T> defaults, Map<String,List<T>> custom) {
    List<T> forRig(String id) { return custom.getOrDefault(id,defaults); }

    static <T> RackSpec<T> parse(String name, JsonObject root, Map<String,JsonObject> assemblies,
                                  Function<JsonObject,T> parser, Function<T,String> key) {
        return parse(name,root,assemblies,parser,key,(base,edit)->{});
    }

    /** A bank can drop shape-specific inherited attributes before applying the
     * explicit edit. Validate the resulting fitting, including all explicit fields. */
    static <T> RackSpec<T> parse(String name, JsonObject root, Map<String,JsonObject> assemblies,
                                  Function<JsonObject,T> parser, Function<T,String> key,
                                  BiConsumer<JsonObject,JsonObject> inherit) {
        var templates=new LinkedHashMap<String,JsonObject>();
        var defaults=new LinkedHashMap<String,T>();
        if (root.has(name)) for (var element:array(root,name)) {
            var o=element.getAsJsonObject();
            T value=parser.apply(o);
            String id=key.apply(value);
            check(templates.putIfAbsent(id,o)==null,"Duplicate "+name+" entry "+id);
            defaults.put(id,value);
        }
        check(defaults.size()<=48,"Too many default "+name);
        Map<String,List<T>> custom=new HashMap<>();
        for (var entry:assemblies.entrySet()) {
            if (!entry.getValue().has(name)) continue;
            var selectors=array(entry.getValue(),name);
            check(selectors.size()<=48,"Too many "+name+" in "+entry.getKey());
            var chosen=new ArrayList<T>();
            var ids=new HashSet<String>();
            int rest=-1;
            for (var element:selectors) {
                JsonObject selected;
                if (element.isJsonObject()) {
                    var edit=element.getAsJsonObject();
                    if (edit.has("ref")) {
                        String ref=string(edit,"ref");
                        check(templates.containsKey(ref),"Unknown "+name+" entry "+ref);
                        selected=templates.get(ref).deepCopy();
                        inherit.accept(selected,edit);
                        for (var field:edit.entrySet()) if (!field.getKey().equals("ref")) selected.add(field.getKey(),field.getValue());
                    } else selected=edit;
                } else {
                    check(element.isJsonPrimitive() && element.getAsJsonPrimitive().isString(),"Invalid "+name+" reference");
                    if (element.getAsString().equals("*")) {
                        check(rest<0,"Duplicate wildcard in "+name);
                        rest=chosen.size();
                        continue;
                    }
                    selected=templates.get(element.getAsString());
                    check(selected!=null,"Unknown "+name+" entry "+element);
                }
                T value=parser.apply(selected);
                check(ids.add(key.apply(value)),"Duplicate "+name+" entry "+key.apply(value));
                chosen.add(value);
            }
            if (rest>=0) for (var option:defaults.entrySet())
                if (!ids.contains(option.getKey())) chosen.add(rest++,option.getValue());
            check(chosen.size()<=48,"Too many "+name+" in "+entry.getKey());
            custom.put(entry.getKey(),List.copyOf(chosen));
        }
        return new RackSpec<>(List.copyOf(defaults.values()),Map.copyOf(custom));
    }

    static Clip clip(JsonObject o, Predicate<String> sounds) {
        if (!o.has("sound")) return null;
        var c=object(o,"sound");
        fields(c,"sound","volume","pitch","rest_ms");
        var s=identifier(string(c,"sound"));
        check(sounds.test(s),"Unknown fitting sound "+s);
        return new Clip(s,(float)number(c,"volume",0,1),(float)number(c,"pitch",.25,2),integer(c,"rest_ms",30,60000));
    }
}
