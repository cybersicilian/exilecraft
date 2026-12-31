package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

final class WindowBookTest {
    private static JsonObject json(String raw) { return JsonParser.parseString(raw).getAsJsonObject(); }
    private static InstrumentBook book() throws Exception {
        var test=new InstrumentBookTest();
        test.read();
        return test.load();
    }

    @Test void layoutsPreserveMotorStrokeAndEmergencyClearances() throws Exception {
        var b=book();
        assertEquals("meter.tank",b.windows().forRig("exile_core:sintering_furnace").upper().getFirst());
        assertEquals("meter.load",b.windows().forRig("exile_core:gravel_riddle").upper().getFirst());
        var rigs=new HashSet<>(b.machines().values());
        rigs.addAll(b.hosts().values());
        rigs.addAll(b.signatures().values());
        rigs.add(b.fallback());
        for (var rig:rigs) {
            var plan=b.windows().forRig(rig.id());
            for (var manual:List.of(true,false)) for (var paired:List.of(true,false)) {
                var parts=new java.util.ArrayList<>(List.of(plan.first(),plan.second(),plan.engine(manual),plan.run(paired)));
                if (manual) parts.addAll(List.of(plan.feed(),plan.stroke()));
                if (paired) parts.add(plan.stop());
                for (var p:parts) {
                    assertTrue(p.x()>=12 && p.y()>=60 && p.end()<=516 && p.bottom()<=301);
                    assertTrue(p.w()>=96 && p.h()>=90);
                    for (var q:parts) if (p!=q)
                        assertTrue(p.x()>=q.end() || p.y()>=q.bottom() || q.x()>=p.end() || q.y()>=p.bottom(),rig.id());
                }
            }
        }
    }

    @Test void everyShapeResolvesAcrossAllEras() throws Exception {
        var b=book();
        int n=0;
        for (var era:Era.values()) {
            var shell=b.housing().select(era,"exile_core:sintering_furnace");
            assertTrue(shell.pick()>shell.offset() && shell.pick()<.16);
            assertEquals(shell.offset(),HousingBook.UNIT*shell.drawingDepth(),1e-8);
            for (var shape:ControlRack.Shape.values()) {
                var selected=b.media().select(era,"other",shape.id(),"key","");
                if (shape==ControlRack.Shape.VALVE) assertEquals("tank",selected.source());
                assertTrue(selected.finish(null).speed()>0);
                n++;
            }
            for (var face:InstrumentRack.Face.values()) {
                assertTrue(b.media().select(era,"other",face.id(),"key","tank").finish(null).opacity()>0);
                n++;
            }
        }
        assertEquals(180,n);
    }

    @Test void patchesInheritCommonBoundsAndCannotHideRecovery() throws Exception {
        var b=book();
        var file=json("""
          {"windows":{"tabs":["tune","checks"],"plate":{"columns":2},"upper":["meter.speed","gauge.1"]},
           "housing":{"mill":{"depth":1.7,"ears":false}},
           "media":[{"era":"mill","device":"flow","travel":0.6}]}
          """);
        var root=json("""
          {"housing":{"all":{"lip":14}},"media":[{"speed":1.36}]}
          """);
        var local=Map.of("other",file);
        var plan=WindowBook.parse(root,local,b.rack(),b.controls()).forRig("other");
        assertEquals(List.of(WORK,TUNE,CHECKS,METERS),plan.order(List.of(WORK,METERS,CHECKS,TUNE)));
        var shell=HousingBook.parse(root,local).select(Era.MILL,"other");
        assertEquals(1.7,shell.depth());
        assertEquals(14,shell.lip());
        assertFalse(shell.ears());
        var media=MediumBook.parse(root,local).select(Era.MILL,"other","flow","pump","tank").finish(null);
        assertEquals(1.36,media.speed());
        assertEquals(.6,media.travel());
    }

    @Test void compactDrawersRetainEverything() {
        var all=IntStream.range(0,48).boxed().toList();
        for (var bay:List.of(RackLayout.Bay.SCREEN,RackLayout.Bay.PLATE))
            for(int cols=0;cols<=4;cols++) for(int rows=1;rows<=3;rows++) {
                var grid=new WindowBook.Grid(cols,rows);
                var seen=new HashSet<Integer>();
                int n=1;
                for(int i=0;i<n;i++) {
                    var group=RackLayout.arrange(all,q->q%3==1?2:1,i,bay,grid);
                    n=group.pages();
                    for(var item:group.entries()) {
                        assertTrue(seen.add(item.value()));
                        var a=item.tile();
                        assertTrue(a.x()>=11 && a.end()<=517 && a.y()>=27 && a.bottom()<=bay.footer());
                    }
                }
                assertEquals(48,seen.size());
            }
    }

    @Test void badGeometryWrongChannelsAndAssetEscapesFailAtReload() throws Exception {
        var b=book();
        for (var fragment:List.of("\"left\":12","\"split\":215","\"tabs\":[\"tune\",\"tune\"]",
                "\"end\":[\"control.halt\"]","\"upper\":[\"meter.hose\"]","\"plate\":{\"rows\":4}",
                "\"left\":160,\"right\":158,\"drive\":137")) {
            var bad=json("{\"windows\":{"+fragment+"}}");
            assertThrows(IllegalArgumentException.class,()->WindowBook.parse(bad,Map.of(),b.rack(),b.controls()));
        }
        for (var fragment:List.of("\"light\":16","\"viscosity\":0","\"tint\":\"abc\"","\"device\":\"extra_wheel\"",
                "\"texture\":\"bench:textures/../wrong.png\"","\"kind\":\"item\",\"bind\":\"tank\"","\"phase\":\"wild\""))
            assertThrows(IllegalArgumentException.class,()->MediumBook.parse(json("{\"media\":[{"+fragment+"}]}"),Map.of()));
        assertThrows(IllegalArgumentException.class,()->HousingBook.parse(json("{\"housing\":{\"all\":{\"depth\":8}}}"),Map.of()));
    }

    @Test void shadowAndDigitsStayInsideTheRailAtEveryScale() {
        for (boolean shadow:List.of(true,false)) for (int width:new int[]{5,24,43,79,102,125,417})
            for (double h:new double[]{5.5,8,9,11.5,19}) for (int advance:new int[]{1,13,42,103,599})
                for (double scale:new double[]{.595,.75,1,1.5,2.5,4}) {
                    var p=CabinetType.fit(advance,91,16,width,h,shadow);
                    double end=p.left()+p.scale()*(advance+(shadow?1:0));
                    assertTrue(scale*(p.left()-(91-width*.5))>=-1e-6);
                    assertTrue(scale*(end-(91+width*.5))<=1e-6);
                    assertEquals(91,(end+p.left())*.5,1e-6);
                    assertEquals(16,p.top()+p.height()*.5,1e-6);
                    assertTrue(p.scale()>0 && p.height()<=h+1e-6);
                }
        for(int h=75;h<=292;h++) {
            var box=new InstrumentBook.Area(11,27,126,h);
            var plane=RackLayout.Plane.fit(box,1);
            assertTrue(plane.scale()>.6);
            var body=plane.box(0,0,100,60);
            assertTrue(body.y()>=box.y()+Math.floor(CabinetType.rail(box)));
            assertTrue(body.bottom()<=box.bottom()-Math.floor(CabinetType.rail(box)));
        }
    }

    @Test void anAppearanceCannotSilentlySwapAnotherTanksReading() throws Exception {
        var b=book();
        for (var fragment:List.of("\"device\":\"tank\",\"bind\":\"tank.3.0\"","\"bind\":\"charge\"",
                "\"device\":\"throttle\",\"bind\":\"invalid\"","\"id\":\"bad_device\"",
                "\"device\":\"selector\",\"id\":\"tank\"")) {
            var f=json("{\"media\":[{"+fragment+"}]}");
            assertThrows(IllegalArgumentException.class,()->MediumBook.parse(f,Map.of()).validate(b.rack(),b.controls()));
        }
        var glass=json("{\"media\":[{\"device\":\"valve\",\"bind\":\"tank.3.1\"}]}");
        var selection=MediumBook.parse(glass,Map.of()).validate(b.rack(),b.controls())
                .select(Era.MILL,"mill","valve","tap","");
        assertEquals("tank.3.1",selection.source());
    }

    @Test void everyMachineAndHostHasItsOwnTaskOrder() throws Exception {
        var b=book();
        var rigs=new HashSet<>(b.machines().values());
        rigs.addAll(b.hosts().values());
        rigs.addAll(b.signatures().values());
        rigs.add(b.fallback());
        for (var rig:rigs) {
            var plan=b.windows().machines().get(rig.id());
            assertNotNull(plan,rig.id());
            assertSame(WORK,plan.tabs().getFirst(),rig.id());
            assertTrue(plan.tabs().stream().anyMatch(t->t.service!=null),rig.id());
            assertEquals(plan.tabs().size(),new HashSet<>(plan.tabs()).size(),rig.id());
        }
        var electric=b.windows().forRig("exile_core:sintering_furnace").tabs();
        assertEquals(List.of("WORK","INPUT","POWER","GAS","OUTPUT","AUTO"),
                electric.stream().map(MachinePage::name).limit(6).toList());
        assertFalse(electric.stream().anyMatch(t->t.name().equals("FUEL")));
        var blast=b.windows().forRig(b.host("immersiveengineering:blast_furnace","","").id()).tabs();
        assertEquals(List.of("WORK","ORE","FUEL","OUTPUT","AUTO"),
                blast.stream().map(MachinePage::name).limit(5).toList());
        assertTrue(blast.get(1).inventory() && blast.get(2).inventory());
        assertEquals("0",blast.get(1).service.parts().getFirst().key());
        assertEquals("1",blast.get(2).service.parts().getFirst().key());
        assertEquals("Auto",electric.get(5).service.shortTitle());
    }

    @Test void aLocalTaskCanReplaceAnInheritedTaskWithoutChangingOtherMachines() throws Exception {
        var b=book();
        var root=json("""
            {"windows":{"sections":{"tray":{"title":"Supply Tray","parts":["input"]}},
              "tabs":["tray","checks"]}}
            """);
        var local=json("""
            {"windows":{"sections":{"tray":{"title":"Our Fuel","short":"Fuel","help":"Load the second well.",
              "parts":["input","input.1","meter.load","port.item_in","control.feed","channel.bin-2"],
              "require":["input.1"],"inventory":true,"screen":{"columns":2},"plate":{"rows":1},
              "icon":["..#..",".###.","#####",".....","..#.."]}}}}
            """);
        var w=WindowBook.parse(root,Map.of("mill",local),b.rack(),b.controls());
        var tray=w.forRig("mill").tabs().getFirst().service;
        assertEquals("Fuel",tray.shortTitle());
        assertEquals(6,tray.parts().size());
        assertTrue(tray.require().contains(tray.parts().get(1)));
        assertTrue(tray.inventory());
        assertEquals(2,tray.screen().columns());
        assertEquals(1,tray.plate().rows());
        assertEquals("Supply Tray",w.forRig("other").tabs().getFirst().service.title());
        assertThrows(UnsupportedOperationException.class,()->tray.parts().clear());
    }

    @Test void invalidTaskDefinitionsAreRejectedAtReload() throws Exception {
        var b=book();
        for (var row:List.of("\"parts\":[\"input.00\"]","\"parts\":[\"port.missing\"]",
                "\"parts\":[\"control.unknown\"]","\"parts\":[\"meter.unknown\"]",
                "\"parts\":[\"channel.../escape\"]","\"parts\":[\"input\",\"input\"]",
                "\"parts\":[\"input\"],\"require\":[\"output\"]","\"parts\":[\"input\"],\"icon\":[\".\"]",
                "\"parts\":[\"action.drop\"]","\"parts\":[\"input\"],\"plate\":{\"columns\":8}")) {
            var bad=json("{\"windows\":{\"sections\":{\"custom\":{\"title\":\"Supply\","+row+"}}}}");
            assertThrows(IllegalArgumentException.class,
                    ()->WindowBook.parse(bad,Map.of(),b.rack(),b.controls()),row);
        }
        var reserved=json("""
                {"windows":{"sections":{"work":{"title":"Unsafe","parts":["input"]}}}}
                """);
        assertThrows(IllegalArgumentException.class,()->WindowBook.parse(reserved,Map.of(),b.rack(),b.controls()));
    }

    @Test void taskDrawersAreExplicitInheritedAndReversible() throws Exception {
        var book=book();
        var shared=json("""
                {"windows":{"drawers":"unassigned"}}
                """);
        var all=json("""
                {"windows":{"drawers":"all"}}
                """);
        var defaults=WindowBook.parse(new JsonObject(),Map.of(),book.rack(),book.controls());
        var custom=WindowBook.parse(shared,Map.of("mill",all),book.rack(),book.controls());
        assertEquals(WindowBook.Drawers.ALL,defaults.forRig("unconfigured").drawers());
        assertEquals(WindowBook.Drawers.ALL,custom.forRig("mill").drawers());
        assertEquals(WindowBook.Drawers.UNASSIGNED,custom.forRig("other").drawers());
        for(String bad:List.of("none","false","unknown")) {
            var spec=json("{\"windows\":{\"drawers\":\""+bad+"\"}}");
            assertThrows(IllegalArgumentException.class,()->WindowBook.parse(spec,Map.of(),book.rack(),book.controls()));
        }
    }

    @Test void wiresRespectShutFacesGapsAndReadOnlyControls() throws Exception {
        var book=book();
        var furnace=book.windows().forRig(book.find("exile_core:sintering_furnace","").id()).front();
        assertEquals(5,furnace.links().size());
        var sifter=book.windows().forRig(book.find("exile_core:gravel_riddle","").id()).front();
        assertEquals(4,sifter.links().size());
        var glass=furnace.pockets().getFirst();
        assertEquals("tank",glass.inspect());
        var seed=json("""
                {"windows":{"front":[
                   {"source":"gauge.0","style":"round","box":[16,63,100,200]},
                   {"source":"gauge.1","style":"enamel","box":[120,63,100,90],"wired":false},
                   {"source":"gauge.2","style":"cells","box":[225,63,100,90],"inspect":"charge"}
                ]}}
                """);
        var layout=WindowBook.parse(seed,Map.of(),book.rack(),book.controls()).defaults().front();
        assertTrue(layout.links().isEmpty(),"Never bridge through a disabled fitting");
        var parts=seed.getAsJsonObject("windows").getAsJsonArray("front");
        parts.get(1).getAsJsonObject().addProperty("wired",true);
        layout=WindowBook.parse(seed,Map.of(),book.rack(),book.controls()).defaults().front();
        assertEquals(2,layout.links().size());
        parts.get(1).getAsJsonObject().add("box",JsonParser.parseString("[120,169,100,90]"));
        layout=WindowBook.parse(seed,Map.of(),book.rack(),book.controls()).defaults().front();
        assertEquals(2,layout.links().size());
        assertTrue(layout.links().stream().allMatch(link->link.left().source().equals("gauge.0")));
        parts.get(1).getAsJsonObject().addProperty("wired","yes");
        assertThrows(IllegalArgumentException.class,()->WindowBook.parse(seed,Map.of(),book.rack(),book.controls()));
        parts.get(1).getAsJsonObject().addProperty("wired",true);
        parts.get(1).getAsJsonObject().addProperty("inspect","missing_dial");
        assertThrows(IllegalArgumentException.class,()->WindowBook.parse(seed,Map.of(),book.rack(),book.controls()));
        var direct=json("""
                {"windows":{"front":[{"source":"control.run","box":[16,60,140,90],"inspect":"cycle_stage"}]}}
                """);
        assertThrows(IllegalArgumentException.class,()->WindowBook.parse(direct,Map.of(),book.rack(),book.controls()));
    }
}
