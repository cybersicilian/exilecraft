package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EraKitTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static InstrumentBook book() throws Exception {
        var source=new InstrumentBookTest();
        source.read();
        return source.load();
    }

    @Test void everyEraHasAllCutsAndFittingDoesNotChangeTheOperation() throws Exception {
        var b=book();
        var patterns=new HashSet<String>();
        var devices=new HashSet<String>();
        for (var era:Era.values()) {
            var style=b.craft().select(era,b.fallback().id());
            var sheet=style.sheet();
            assertNotNull(getClass().getResource("/assets/"+sheet.getNamespace()+"/"+sheet.getPath()));
            assertTrue(patterns.add(sheet.toString()));
            var dials=new ArrayList<>(b.rack().defaults());
            b.rack().custom().values().forEach(dials::addAll);
            for (var raw:dials) {
                var d=style.fit(raw);
                devices.add(era+"/"+d.face());
                assertEquals(raw.source(),d.source());
                assertEquals(raw.min(),d.min());
                assertEquals(raw.max(),d.max());
                assertEquals(raw.threshold(),d.threshold());
                assertEquals(raw.decimals(),d.decimals());
                assertEquals(raw.page(),d.page());
                assertTrue(b.materials().containsKey(d.travel().material()));
            }
            var controls=new ArrayList<>(b.controls().defaults());
            b.controls().custom().values().forEach(controls::addAll);
            for (var raw:controls) {
                var c=style.fit(raw,b.materials());
                devices.add(era+"/"+c.shape());
                assertEquals(raw.bindings(),c.bindings());
                assertEquals(raw.target(),c.target());
                assertEquals(raw.step(),c.step());
                assertEquals(raw.coarse(),c.coarse());
                assertEquals(raw.guardMs(),c.guardMs());
                assertEquals(raw.travel().detents(),c.travel().detents());
                assertTrue(b.materials().containsKey(c.travel().material()));
                assertTrue(c.resistance()>0 && c.resistance()<1);
            }
        }
        assertEquals(180,devices.size());
    }

    @Test void aLocalOverrideCannotChangeOtherMachinesOrCommandBindings() throws Exception {
        var materials=book().materials();
        var local=json("""
           {"workmanship":{"foundry":{"material":"iron","time":1.2,
           "devices":{"valve":{"material":"brass","friction":0.8}}}}}
           """);
        var kit=EraKit.parse(new JsonObject(),Map.of("a",local),materials);
        assertEquals("brass",kit.select(Era.FOUNDRY,"a").of("valve").material());
        assertEquals(1.2,kit.select(Era.FOUNDRY,"a").of("valve").time());
        assertEquals(1,kit.select(Era.FOUNDRY,"b").of("valve").time());
        for (String bad:new String[]{"\"material\":\"air\"","\"time\":0","\"friction\":42",
                "\"sheet\":\"minecraft:../empty.png\"","\"devices\":{\"lever_2\":{}}",
                "\"devices\":{\"valve\":{\"bind\":\"run\"}}"}) {
            assertThrows(IllegalArgumentException.class,()->EraKit.parse(json(
                    "{\"workmanship\":{\"mill\":{"+bad+"}}}"),Map.of(),materials));
        }
    }

    @Test void localGuidanceSeparatesViewerMachineEraAndDevice() {
        var local=json("""
          {"studies":[{"devices":["charge"],"eras":["star"],
          "read":["engineering 22","observation 40"],"detail":"reserve"}]}
          """);
        var rule=StudyBook.parse(new JsonObject(),Map.of("a",local)).rules().getFirst();
        var novice=PanelKnowledge.NOVICE;
        var ranks=new ArrayList<>(novice.levels());
        ranks.set(PanelKnowledge.SUBJECTS.indexOf("observation"),40);
        var observer=new PanelKnowledge(ranks,0,false);
        assertFalse(rule.applies("charge",Era.STAR,"a",novice));
        assertTrue(rule.applies("charge",Era.STAR,"a",observer));
        assertFalse(rule.applies("charge",Era.MILL,"a",observer));
        assertFalse(rule.applies("charge",Era.STAR,"b",observer));
        assertFalse(rule.applies("crank",Era.STAR,"a",observer));
        for (String bad:new String[]{"unregistered 2","engineering 100","mining -1","smithing"}) {
            assertThrows(IllegalArgumentException.class,()->StudyBook.parse(json(
                    local.toString().replace("engineering 22",bad)),Map.of()));
        }
    }

    @Test void aPostIsAnObservationStationWithoutCommandPostAuthority() throws Exception {
        var b=book();
        var posts=b.hosts().keySet().stream().filter(k->k.startsWith("title/exile_core.machine.post.")).toList();
        assertEquals(13,posts.size());
        for (var key:posts) {
            var rig=b.host("exile_core:turret",key.substring(6),"exile_core:turret");
            assertSame(b.hosts().get(key),rig);
            assertTrue(b.controls().forRig(rig.id()).isEmpty());
            assertEquals(6,b.rack().forRig(rig.id()).size());
            assertTrue(b.rack().forRig(rig.id()).stream().anyMatch(d->d.face().name().equals("INTERLOCKS")));
        }
    }
}
