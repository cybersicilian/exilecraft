package com.cybersicilian.exile_core.ui.client.machine;

import java.util.EnumSet;
import java.util.ArrayList;
import java.util.stream.IntStream;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercise the shipped JSON through the parser used at resource reload. No Minecraft bootstrap. */
final class InstrumentBookTest {
    private JsonObject cabinet;
    private final Map<String,JsonObject> assemblies=new HashMap<>();

    @BeforeEach
    void read() throws Exception {
        Path path=Path.of(getClass().getResource("/assets/exile_core/exile_instruments/cabinet.json").toURI());
        cabinet=json(path);
        try (var files=Files.list(path.resolveSibling("assemblies"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList())
                assemblies.put("exile_core:"+p.getFileName().toString().replace(".json",""),json(p));
        }
    }

    private static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    InstrumentBook load() { return InstrumentBook.parse(cabinet,assemblies,s -> true); }

    @Test void familyBindings() {
        var kit=load();
        var riddle=kit.find("exile_core:gravel_riddle","");
        assertEquals(Linkage.SIEVE,riddle.linkage());
        assertSame(riddle,kit.find("new:works","sieve"));
        assertSame(kit.fallback(),kit.find("new:works","new"));
        var furnace=kit.find("exile_core:sintering_furnace","sieve");
        assertEquals(Face.METERS,furnace.face());
        assertTrue(furnace.firebox());
        assertEquals("exile_core:smithy",kit.host("tconstruct:tinkers_anvil","","").id());
        assertEquals("exile_core:workshop",kit.host("","","exile_core:workshop_table").id());
        assertEquals(Clock.RPM,kit.host("","item.exile_core.drive_pulley","").clock());
        assertEquals("exile_core:storehouse",kit.host("exile_core:storehouse_controller","","").id());
        assertEquals(Clock.READING,kit.host("immersiveengineering:sample_drill","","").clock());
        for (var material : kit.materials().values())
            assertEquals(Event.values().length,material.sounds().size());
    }

    @Test void layoutsAreComposableAndDoNotMutateTheirParents() {
        var kit=load();
        var base=kit.layouts().get("standard");
        var belt=kit.layouts().get("pulley");
        assertNotNull(base.get("setting.redstone"));
        assertNull(belt.get("setting.redstone"));
        assertNull(base.get("setting.direction"));
        assertEquals(base.get("setting.redstone").area(),belt.get("setting.direction").area());
        assertEquals(2,belt.get("setting.direction").travel().detents().size());
        assertThrows(UnsupportedOperationException.class,()->base.parts().clear());
    }

    @Test void cabinetRejectsUnsafeBindingsAndGeometry() {
        reject("setting.feed",p -> p.addProperty("bind","action.delete"));
        reject("setting.feed",p -> p.addProperty("bind","setting.eject"));
        reject("setting.run",p -> p.addProperty("ms",0));
        reject("setting.eject",p -> p.addProperty("reach",Double.NaN));
        reject("action.locate",p -> p.addProperty("reach",55));
        reject("action.stroke",p -> p.addProperty("kind","button"));
        reject("setting.feed",p -> p.add("box",JsonParser.parseString("[385,102,54,37]")));
        reject("setting.feed",p -> p.add("box",JsonParser.parseString("[300,45,55,37]")));
        reject("setting.feed",p -> p.add("box",JsonParser.parseString("[330,102,1,1]")));
        reject("setting.feed",p -> p.add("box",JsonParser.parseString("[450,20,90,37]")));
        reject("setting.redstone",p -> p.add("detents",JsonParser.parseString("[0,0.7,0.3,1]")));
        reject("state",p -> p.addProperty("material","unavailable"));
        reject("record",p -> p.addProperty("surprise",1));
        assertThrows(IllegalArgumentException.class,()->InstrumentBook.parse(cabinet,assemblies,s -> false));
    }

    private void reject(String name, Consumer<JsonObject> change) {
        var altered=cabinet.deepCopy();
        boolean present=false;
        for (var e : altered.getAsJsonObject("layouts").getAsJsonArray("standard")) {
            var part=e.getAsJsonObject();
            if (part.get("bind").getAsString().equals(name)) { change.accept(part); present=true; }
        }
        assertTrue(present);
        assertThrows(IllegalArgumentException.class,()->InstrumentBook.parse(altered,assemblies,s -> true),name);
    }

    @Test void ambiguousOrBrokenPacksCannotPartiallyInstall() {
        var known=load();
        for (String id : List.of("exile_core:gravel_riddle","exile_core:smithy")) {
            assemblies.put("test:duplicate",assemblies.get(id));
            assertThrows(IllegalArgumentException.class,this::load);
            assemblies.remove("test:duplicate");
        }
        var riddle=assemblies.get("exile_core:gravel_riddle");
        riddle.addProperty("source","gauge.17");
        assertThrows(IllegalArgumentException.class,this::load);
        riddle.remove("source");
        riddle.getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("art","test:../unsafe.png");
        assertThrows(IllegalArgumentException.class,this::load);
        assertEquals(Linkage.SIEVE,known.find("exile_core:gravel_riddle","").linkage());
        assertEquals(InstrumentSprite.FRAME,known.find("exile_core:gravel_riddle","").layers().getFirst().sprite());
    }

    @Test void controlTravelSettlesAcrossFrameRates() {
        var kit=load();
        var standard=kit.layouts().get("standard");
        var dial=standard.get("gauge.0");
        for (int fps : List.of(20,30,60,144)) {
            var needle=new InstrumentResponse(dial,kit.materials().get("brass"),.1);
            needle.to(.75);
            double high=0;
            for(int i=0;i<fps*3;i++) {
                needle.advance(1./fps);
                high=Math.max(high,needle.x);
                assertTrue(needle.x>=.1 && needle.x<.92);
            }
            assertTrue(high>.75,"no inertia at "+fps);
            assertEquals(.75,needle.x,1e-6);
            needle.to(.15);
            for(int i=0;i<fps*3;i++) needle.advance(1./fps);
            assertEquals(.15,needle.x,1e-6);
        }
        var lever=new InstrumentResponse(standard.get("setting.run"),kit.materials().get("iron"),0);
        lever.to(1);
        lever.advance(.12);
        assertTrue(lever.x>0 && lever.x<.21);
        lever.advance(.25);
        assertEquals(1,lever.x);
        var selector=standard.get("setting.redstone").travel();
        assertEquals(0,selector.closest(.22,3));
        assertEquals(1,selector.closest(.30,3));
        assertEquals(2,selector.closest(.94,3));
    }

    @Test void rodsFollowTheirActualPinsAcrossTheWholeStroke() {
        var kit=load();
        int cranks=0;
        for (var rig : kit.machines().values()) {
            var pinned=rig.layers().stream().filter(l -> l.pin()!=null).toList();
            if (rig.linkage()==Linkage.NONE) {
                assertTrue(pinned.isEmpty());
                continue;
            }
            cranks++;
            assertEquals(1,pinned.size());
            var layer=pinned.getFirst();
            var pin=layer.pin();
            var home=InstrumentPose.of(layer,layer.offset()).point(pin.u(),pin.v());
            double distance=0;
            for(int i=0;i<=100;i++) {
                var pose=InstrumentPose.of(layer,i*.01*layer.speed()+layer.offset());
                var at=pose.point(pin.u(),pin.v());
                assertTrue(at.x()>=0 && at.x()<=160 && at.y()>=0 && at.y()<=112,rig.id());
                distance=Math.max(distance,Math.hypot(home.x()-at.x(),home.y()-at.y()));
            }
            assertTrue(distance>1,rig.id());
        }
        assertTrue(cranks>0);
    }

    @Test void theRodAndHammerStayOnTheSameHinge() {
        var rig=load().find("exile_core:trip_hammer_forge","");
        assertEquals(Clock.INTERVAL,rig.clock());
        var arms=rig.layers().stream().filter(l->l.motion()==Motion.STRIKE).toList();
        assertEquals(2,arms.size());
        var head=arms.getLast();
        for(int i=0;i<=100;i++) {
            var rod=InstrumentPose.of(arms.getFirst(),i*.01);
            var hammer=InstrumentPose.of(head,i*.01);
            assertEquals(rod.angle(),hammer.angle(),1e-6);
            assertEquals(rod.cx(),hammer.cx(),1e-6);
            assertEquals(rod.cy(),hammer.cy(),1e-6);
        }
        assertTrue(InstrumentPose.of(head,.8).point(.5,1).y()<InstrumentPose.of(head,0).point(.5,1).y()-15);
        assertEquals(InstrumentPose.of(head,0),InstrumentPose.of(head,1));
    }

    @Test void malformedOrIntermittentCouplingsFailValidation() {
        var layers=assemblies.get("exile_core:gravel_riddle").getAsJsonArray("layers");
        JsonObject pinned=null;
        for(var layer:layers) if(layer.getAsJsonObject().has("pin"))pinned=layer.getAsJsonObject();
        assertNotNull(pinned);
        var pin=pinned.remove("pin");
        assertThrows(IllegalArgumentException.class,this::load);
        pinned.add("pin",JsonParser.parseString("[0,1.2]"));
        assertThrows(IllegalArgumentException.class,this::load);
        pinned.add("pin",pin);
        pinned.addProperty("when","working");
        assertThrows(IllegalArgumentException.class,this::load);
        pinned.remove("when");
        pinned.add("hinge",JsonParser.parseString("[180,0]"));
        assertThrows(IllegalArgumentException.class,this::load);
        pinned.remove("hinge");
        assertNotNull(load());
    }

    @Test void completeInstrumentAndControlFamilies() {
        var kit=load();
        var faces=EnumSet.noneOf(InstrumentRack.Face.class);
        var shapes=EnumSet.noneOf(ControlRack.Shape.class);
        for (var rig:kit.machines().values()) {
            for (var dial:kit.rack().forRig(rig.id())) faces.add(dial.face());
            for (var control:kit.controls().forRig(rig.id())) shapes.add(control.shape());
        }
        assertEquals(EnumSet.allOf(InstrumentRack.Face.class),faces);
        assertEquals(EnumSet.allOf(ControlRack.Shape.class),shapes);
        assertEquals(21,faces.size());
        assertEquals(24,shapes.size());
    }

    @Test void greenhouseDialKeepsTheClimateScaleAcrossTheFreezingPoint() {
        var kit=load();
        for (int size:new int[] {5,7,9}) {
            var glass=kit.find("exile_core:greenhouse_"+size+"x"+size,"");
            var heat=kit.rack().forRig(glass.id()).stream().filter(x->x.face()==InstrumentRack.Face.HEAT).findFirst().orElseThrow();
            assertEquals(-10,heat.floor(heat.ceiling(0,4)));
            assertEquals(35,heat.ceiling(0,4));
            assertEquals(35,heat.ceiling(0,31));
            assertEquals(26,heat.threshold());
        }
        assertTrue(kit.rack().defaults().stream().filter(x->x.face()==InstrumentRack.Face.HEAT)
                .noneMatch(x->Double.isFinite(x.max())));
    }

    @Test void fittingOverridesPreserveOrderAndBase() {
        var a=assemblies.get("exile_core:gravel_riddle");
        a.add("controls",JsonParser.parseString("""
                [{"ref":"feed","span":2,"return_ms":333,"material":"ceramic"},"*","run"]
                """));
        var kit=load();
        var override=kit.controls().forRig("exile_core:gravel_riddle");
        var defaults=kit.controls().defaults();
        assertEquals(defaults.size(),override.size());
        assertEquals("feed",override.getFirst().id());
        assertEquals(2,override.getFirst().span());
        assertEquals(333,override.getFirst().returnMs());
        assertEquals("run",override.getLast().id());
        assertEquals("run",defaults.getFirst().id());
        assertEquals(1,defaults.stream().filter(c->c.id().equals("feed")).findFirst().orElseThrow().span());
        assertThrows(UnsupportedOperationException.class,override::clear);
        for (String invalid:List.of("[\"*\",\"*\"]","[\"run\",\"run\"]","[\"missing\"]")) {
            a.add("controls",JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class,this::load);
        }
    }

    @Test void rejectInvalidBindingsTravelAndFeedback() {
        for (String change:List.of("bind:'action.reset'","bind:'lock.in.9'","span:3","ms:0","return_ms:1",
                "resistance:1","detents:[0,0.4,1]","coarse:0","guard_ms:400","shape:'valve'","material:'unknown'",
                "sound:{sound:'minecraft:absent',pitch:9,volume:0.3,rest_ms:100}","foo:1"))
            invalid("controls",change);
        for (String change:List.of("bind:'setting.run'","bind:'gauge.89'","shape:'history'","scale:0",
                "threshold:500,max:75","min:5,max:4","page:'none'","ms:9000","speed:0","accent:'blue'"))
            invalid("instruments",change);
    }

    private void invalid(String bank,String change) {
        var altered=cabinet.deepCopy();
        var first=altered.getAsJsonArray(bank).get(0).getAsJsonObject();
        JsonParser.parseString("{"+change+"}").getAsJsonObject().entrySet().forEach(e->first.add(e.getKey(),e.getValue()));
        assertThrows(IllegalArgumentException.class,()->InstrumentBook.parse(altered,assemblies,s->true),change);
    }

    @Test void paginationKeepsEveryFittingVisibleOnceInOrder() {
        for (int n=0;n<=48;n++) for (int mask=0;mask<16;mask++) {
            int bits=mask;
            var input=IntStream.range(0,n).boxed().toList();
            var result=new ArrayList<Integer>();
            for (int i=0;;i++) {
                var sheet=RackLayout.arrange(input,v->1+((bits>>(v%4))&1),i);
                assertEquals(i,sheet.page());
                var boxes=new ArrayList<Area>();
                for (var entry:sheet.entries()) {
                    var tile=entry.tile();
                    assertTrue(tile.x()>=11 && tile.y()>=27 && tile.end()<=517 && tile.bottom()<=319);
                    for (var a:boxes) assertTrue(a.end()<=tile.x() || tile.end()<=a.x()
                            || a.bottom()<=tile.y() || tile.bottom()<=a.y());
                    boxes.add(tile);
                    assertTrue(RackLayout.Plane.fit(tile,.55).scale()>.4);
                    result.add(entry.value());
                }
                if (i+1==sheet.pages()) break;
            }
            assertEquals(input,result);
        }
    }
}
