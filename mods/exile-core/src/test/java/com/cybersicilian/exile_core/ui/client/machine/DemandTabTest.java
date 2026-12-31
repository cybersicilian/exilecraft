package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

final class DemandTabTest {
    private static final Set<String> KEYS=Set.of("panel_request","panel_band","panel_source",
            "panel_delay","panel_join","panel_lead","panel_lanes_2","panel_lanes_4","panel_lanes_8");

    private static InstrumentBook book() throws Exception {
        var test=new InstrumentBookTest();
        test.read();
        return test.load();
    }

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test void legendsAndPolarityFollowTheirSetting() throws Exception {
        var book=book();
        var defaults=book.controls().forRig("exile_core:lumber_factory");
        var request=defaults.stream().filter(s->s.id().equals("panel_request")).findFirst().orElseThrow();
        assertEquals(1,request.onIndex());
        assertEquals(1.0,request.togglePosition(0));
        assertEquals(0.0,request.togglePosition(1));
        var bank=defaults.stream().filter(s->s.id().equals("panel_lanes_8")).findFirst().orElseThrow();
        assertEquals(List.of("A","1","2","4"),bank.legends().stream().map(ControlRack.Legend::mark).toList());
        assertNull(bank.legend(0,3));
        var root=json("""
                {"controls":[
                  {"id":"d","shape":"toggle","bind":"setting.x","on_index":1},
                  {"id":"b","shape":"mode_bank","bind":"setting.y","legends":["0","1"]}]}
                """);
        var local=json("""
                {"controls":[{"ref":"d","bind":"setting.a"},{"ref":"b","shape":"toggle"}]}
                """);
        var edited=ControlRack.parse(root,Map.of("other",local),book.materials(),s->true).forRig("other");
        assertEquals(0,edited.getFirst().onIndex());
        assertEquals(0.0,edited.getFirst().togglePosition(0));
        assertTrue(edited.getLast().legends().isEmpty());
        var bankData=root.getAsJsonArray("controls").get(1).getAsJsonObject();
        for(String s:List.of("[]","[0,1]","[\"A\",\"a\"]","[\"x\",\"too long\"]","[\"x\",\" \"]",
                "[\"x\",{\"mark\":\"y\",\"tint\":\"abc\"}]","[\"x\",\"a\",\"b\",\"c\",\"d\",\"e\",\"f\"]")) {
            bankData.add("legends",JsonParser.parseString(s));
            assertThrows(IllegalArgumentException.class,()->ControlRack.parse(root,Map.of(),book.materials(),t->true));
        }
        bankData.remove("legends");
        bankData.addProperty("on_index",1);
        assertThrows(IllegalArgumentException.class,()->ControlRack.parse(root,Map.of(),book.materials(),t->true));
        bankData.remove("on_index");
        root.getAsJsonArray("controls").get(0).getAsJsonObject().addProperty("on_index",2);
        assertThrows(IllegalArgumentException.class,()->ControlRack.parse(root,Map.of(),book.materials(),t->true));
    }

    @Test void explicitAndInheritedBanksExposeTheSameCapabilities() throws Exception {
        var book=book();
        for(String id:List.of("sintering_furnace","lumber_factory","machine_shop","latex_works")) {
            var rig=book.find("exile_core:"+id,"");
            assertEquals("exile_core:"+id,rig.id());
            var demands=book.windows().forRig(rig.id()).tabs().stream().filter(p->p.name().equals("DEMAND")).toList();
            assertEquals(1,demands.size());
            var spec=demands.getFirst().service;
            assertTrue(spec.shared());
            var required=spec.require().stream().map(ServiceTab.Source::key).collect(Collectors.toSet());
            assertEquals(KEYS,required);
            var controls=book.controls().forRig(rig.id()).stream().filter(c->KEYS.contains(c.id())).toList();
            assertEquals(KEYS.size(),controls.size());
            for(var control:controls) assertEquals(List.of("setting."+control.id()),control.bindings());
            assertEquals(spec.parts().size(),spec.layout().lanes().stream().mapToInt(List::size).sum());
        }
    }

    @Test void aMeterFollowsItsLabelWhenASecondStoreAppears() {
        var remote=new ServiceTab.Source(ServiceTab.SourceKind.GAUGE,"label.exile_core.panel.control.remote");
        var wire=new MachinePanel.Gauge(Cue.Gauge.FILL,null,0,"—","","exile_core.panel.control.remote");
        var local=new MachinePanel.Gauge(Cue.Gauge.FILL,null,.5f,"50/100","","exile_core.panel.control.local");
        assertTrue(remote.gauge(0,wire));
        assertTrue(remote.gauge(6,wire));
        assertFalse(remote.gauge(0,local));
        var nativeCharge=new ServiceTab.Source(ServiceTab.SourceKind.GAUGE,"unit.fe");
        var empty=new MachinePanel.Gauge(Cue.Gauge.FILL,null,0,"0/100","host.unit.fe","host.storage");
        assertFalse(nativeCharge.gauge(0,wire));
        assertTrue(nativeCharge.gauge(0,empty));
        assertFalse(PanelMeters.faceplate(wire,0).available());
        assertTrue(PanelMeters.faceplate(empty,0).available());
        assertTrue(new ServiceTab.Source(ServiceTab.SourceKind.GAUGE,"0").gauge(0,local));
        assertFalse(new ServiceTab.Source(ServiceTab.SourceKind.GAUGE,"0").gauge(1,wire));
        assertTrue(new ServiceTab.Source(ServiceTab.SourceKind.GAUGE,"fill").gauge(1,wire));
    }

    @Test void sharedSectionsRespectOrderVisibilityAndOverrides() throws Exception {
        var b=book();
        var root=json("""
                {"windows":{"tabs":["work"],"sections":{
                 "demand":{"title":"Demand","shared":true,
                  "parts":["control.panel_request"],"require":["control.panel_request"]}}}}
                """);
        var local=Map.of(
                "custom",json("""
                    {"windows":{"tabs":["work","demand","setup"]}}
                    """),
                "unlisted",json("""
                    {"windows":{"tabs":["work","setup"]}}
                    """),
                "hidden",json("""
                    {"windows":{"sections":{"demand":{"title":"Optional","parts":["control.panel_request"]}}}}
                    """));
        var windows=WindowBook.parse(root,local,b.rack(),b.controls());
        assertEquals(List.of("WORK","DEMAND","SETUP"),windows.forRig("custom").tabs().stream().map(MachinePage::name).toList());
        assertEquals(List.of("WORK","SETUP","DEMAND"),windows.forRig("unlisted").tabs().stream().map(MachinePage::name).toList());
        assertEquals(List.of(MachinePage.WORK),windows.forRig("hidden").tabs());
        var section=root.getAsJsonObject("windows").getAsJsonObject("sections").getAsJsonObject("demand");
        section.remove("require");
        assertThrows(IllegalArgumentException.class,()->WindowBook.parse(root,Map.of(),b.rack(),b.controls()));
        section.remove("shared");
        for(var malformed:List.of("gauge.label.","gauge.label.bad..key","gauge.label.bad key","gauge.label.a.b.",
                "gauge.unit.","gauge.unit.bad..key","gauge.unit.bad key","gauge.unit.Fe")) {
            section.getAsJsonArray("parts").set(0,new com.google.gson.JsonPrimitive(malformed));
            assertThrows(IllegalArgumentException.class,()->WindowBook.parse(root,Map.of(),b.rack(),b.controls()));
        }
    }
}
