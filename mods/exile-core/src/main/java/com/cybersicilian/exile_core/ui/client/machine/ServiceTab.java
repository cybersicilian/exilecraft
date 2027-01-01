package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** A pack can name and arrange a task without adding a Java page or a new network action.
 * Headers are translated using the optional key, with the supplied label as fallback. */
record ServiceTab(String id,String title,String shortTitle,String help,String translation,HudGlyph icon,PlateGroup group,
                  List<Source> parts,Set<Source> require,boolean inventory,boolean shared,
                  WindowBook.Grid screen,WindowBook.Grid plate,ServiceLayout layout) {
    enum SourceKind { INPUT, OUTPUT, CONTROL, METER, PORT, GAUGE, CHANNEL }
    record Source(SourceKind kind,String key) {
        boolean matches(int i) { return key.isEmpty() || key.equals(Integer.toString(i)); }
        // A stable, untranslated gauge label survives optional gauges and reordered ports.
        boolean gauge(int i,MachinePanel.Gauge gauge) {
            return matches(i) || gauge.kind().name().equalsIgnoreCase(key)
                    || key.startsWith("unit.") && gauge.unit().endsWith(key.substring(4))
                    || key.startsWith("label.") && key.equals("label."+gauge.label());
        }
    }

    private ServiceTab arrangement(JsonObject patch) {
        return new ServiceTab(id,title,shortTitle,help,translation,icon,group,parts,require,inventory,shared,screen,plate,
                layout.apply(patch,parts));
    }

    Component label() { return Component.translatableWithFallback(translation,title); }
    Component compact() {
        return shortTitle.equals(title)?label():Component.translatableWithFallback(translation+".short",shortTitle);
    }
    Component description() { return Component.translatableWithFallback(translation+".help",help); }

    static void register(Map<String,MachinePage> tabs,JsonObject file,Set<String> dials,Set<String> controls) {
        if (!file.has("sections")) return;
        var all=object(file,"sections");
        check(all.size()<=64,"Too many service sections");
        for (String id:all.keySet()) {
            check(id.matches("[a-z][a-z0-9_]{0,35}") && MachinePage.stock(id)==null,"Reserved tab "+id);
            var spec=object(all,id);
            if (spec.size()==1 && spec.has("layout") && tabs.containsKey(id)) {
                tabs.put(id,new MachinePage(tabs.get(id).service.arrangement(object(spec,"layout"))));
                continue;
            }
            fields(spec,"title","short","help","translation","icon","group","parts","require","inventory","shared","screen","plate","layout");
            String title=string(spec,"title");
            String shortTitle=text(spec,"short",title);
            String help=text(spec,"help",title);
            check(!shortTitle.isBlank() && shortTitle.length()<=48 && shortTitle.chars().noneMatch(Character::isISOControl),
                    "Invalid short label "+id);
            String translation=text(spec,"translation","exile_core.machine.tab."+id);
            check(!title.isBlank() && title.length()<=48 && title.chars().noneMatch(Character::isISOControl)
                    && !help.isBlank() && help.length()<=256 && help.chars().noneMatch(Character::isISOControl)
                    && translation.matches("[a-zA-Z0-9_.-]{1,160}"),"Invalid tab text "+id);
            HudGlyph icon=MachinePage.PROCESS.mark;
            if (spec.has("icon")) {
                var rows=array(spec,"icon");
                check(rows.size()==5,"Expected a 5 by 5 glyph");
                String[] pixels=new String[5];
                for (int i=0;i<5;i++) {
                    var row=rows.get(i);
                    check(row.isJsonPrimitive() && row.getAsJsonPrimitive().isString()
                            && row.getAsString().matches("[.#]{5}"),"Invalid glyph "+id);
                    pixels[i]=row.getAsString();
                }
                check(String.join("",pixels).contains("#"),"Empty glyph "+id);
                icon=HudGlyph.of(pixels);
            }
            var group=value(PlateGroup.class,text(spec,"group","resources"));
            check(group!=PlateGroup.WORKING,"Work is reserved for the operating face");
            var parts=sources(spec,"parts",dials,controls);
            var require=spec.has("require")?Set.copyOf(sources(spec,"require",dials,controls)):Set.<Source>of();
            check(parts.containsAll(require),"A visibility condition must refer to a mounted binding "+id);
            boolean inventory=spec.has("inventory") && flag(spec,"inventory");
            boolean shared=spec.has("shared") && flag(spec,"shared");
            check(!shared || !require.isEmpty(),"A shared tab needs an availability condition "+id);
            var grid=WindowBook.Grid.AUTO;
            var screen=spec.has("screen")?grid.patch(object(spec,"screen")):null;
            var plate=spec.has("plate")?grid.patch(object(spec,"plate")):null;
            var layout=spec.has("layout")?ServiceLayout.PLAIN.apply(object(spec,"layout"),parts):ServiceLayout.PLAIN;
            tabs.put(id,new MachinePage(new ServiceTab(id,title,shortTitle,help,translation,icon,group,parts,require,inventory,shared,screen,plate,layout)));
        }
    }

    private static List<Source> sources(JsonObject spec,String field,Set<String> dials,Set<String> controls) {
        var list=new ArrayList<Source>();
        for (var raw:array(spec,field)) {
            check(raw.isJsonPrimitive() && raw.getAsJsonPrimitive().isString(),"Expected a tab binding");
            String token=raw.getAsString();
            int split=token.indexOf('.');
            String type=split<0?token:token.substring(0,split);
            String key=split<0?"":token.substring(split+1);
            var kind=value(SourceKind.class,type);
            boolean valid=switch (kind) {
                case INPUT, OUTPUT -> split<0 || key.matches("0|[1-9][0-9]{0,3}");
                case CONTROL -> controls.contains(key);
                case METER -> dials.contains(key);
                case PORT -> split<0 || value(MachinePanel.Link.class,key)!=null;
                case GAUGE -> split<0 || key.matches("0|[1-9][0-9]?")
                        || key.length()<=192 && key.matches("label\\.[a-z][a-z0-9_]*(?:\\.[a-z0-9_]+)+")
                        || key.matches("unit\\.[a-z][a-z0-9_]{0,47}")
                        || value(Cue.Gauge.class,key)!=null;
                case CHANNEL -> PanelResource.validKey(key);
            };
            check(valid,"Unknown tab binding "+token);
            var source=new Source(kind,kind==SourceKind.PORT || kind==SourceKind.GAUGE?key.toLowerCase(Locale.ROOT):key);
            check(!list.contains(source),"Repeated tab binding "+token);
            list.add(source);
        }
        check(!list.isEmpty() && list.size()<=48,"Expected 1 to 48 tab bindings");
        return List.copyOf(list);
    }

    static <T> Set<String> keys(RackSpec<T> spec,java.util.function.Function<T,String> key) {
        var set=new HashSet<String>();
        spec.defaults().forEach(t->set.add(key.apply(t)));
        spec.custom().values().forEach(list->list.forEach(t->set.add(key.apply(t))));
        return Set.copyOf(set);
    }
}
