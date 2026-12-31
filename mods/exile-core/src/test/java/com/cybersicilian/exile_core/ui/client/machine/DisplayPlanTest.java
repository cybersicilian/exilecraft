package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachinePage.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

final class DisplayPlanTest {
    private static JsonObject json(String value) { return JsonParser.parseString(value).getAsJsonObject(); }

    private static InstrumentBook instruments() throws Exception {
        var test=new InstrumentBookTest();
        test.read();
        return test.load();
    }

    private static PanelShape site(boolean primary,Role port,int joints) {
        return new PanelShape(primary?0:1,2,0,Direction.WEST,List.of(BlockPos.ZERO),joints,port,primary);
    }

    @Test void mountingPrioritiesCannotInventAnUnavailablePage() throws Exception {
        var book=instruments();
        var root=json("""
                {"windows":{"displays":{"order":["work","tune"],"faces":{"west":["checks"]},
                    "beside":{"receiver":"meters"},"station":["run","redstone"],"bays":["drive","stock"]}}}
                """);
        var local=json("""
                {"windows":{"displays":{"controls_first":false,"faces":{"west":["tune"]},"solo":true}}}
                """);
        var layouts=WindowBook.parse(root,Map.of("unit",local),book.rack(),book.controls());
        var a=layouts.forRig("default").displays();
        var b=layouts.forRig("unit").displays();
        var available=List.of(WORK,METERS,CHECKS,TUNE);
        var primary=site(true,Role.RECEIVER,PanelShape.LEFT);
        var neighbour=site(false,Role.RECEIVER,0);
        var side=site(false,Role.FRAME,0);
        assertSame(WORK,a.first(primary,available));
        assertSame(METERS,b.first(primary,available));
        assertSame(METERS,a.first(neighbour,available));
        assertSame(CHECKS,a.first(neighbour,List.of(WORK,CHECKS)));
        assertSame(CHECKS,a.first(side,available));
        assertSame(TUNE,b.first(side,available));
        assertSame(TUNE,a.first(side,List.of(WORK,TUNE)));
        assertSame(WORK,a.first(side,List.of(WORK)));
        assertSame(WORK,a.first(null,available));
        assertEquals(DisplayPlan.Bay.STOCK,b.bay(2));
        assertEquals(DisplayPlan.Bay.VENT,b.bay(3));
        assertThrows(UnsupportedOperationException.class,()->b.faces().clear());
        assertThrows(UnsupportedOperationException.class,()->b.station().clear());
    }

    @Test void unsupportedPageFaceFittingOrControlRejectsThePack() throws Exception {
        var b=instruments();
        for(String spec:List.of("""
                {"order":["ports"]}""","""
                {"order":["setup"]}""","""
                {"order":["invented"]}""","""
                {"faces":{"up":["work"]}}""","""
                {"beside":{"frame":"work"}}""","""
                {"beside":{"panel":"tune"}}""","""
                {"station":["run","run"]}""","""
                {"station":["use_private_slot"]}""","""
                {"station":[]}""","""
                {"bays":["gauges","stock"]}""","""
                {"bays":["drive","fabricated"]}""","""
                {"controls_first":12}""")) {
            var bad=json("{\"windows\":{\"displays\":"+spec+"}}");
            assertThrows(IllegalArgumentException.class,()->WindowBook.parse(bad,Map.of(),b.rack(),b.controls()),spec);
        }
    }

    @Test void localLayoutChangesKeepTheirOriginalBindingIndices() throws Exception {
        var b=instruments();
        var root=json("""
                {"windows":{"sections":{"ore":{"title":"Ore","parts":["input.1","output.0","meter.load"],
                  "layout":{"coupling":"belt","mechanism":169,"lead":["input.1","output.0"]}}},
                  "tabs":["ore"]}}
                """);
        var local=json("""
                {"windows":{"sections":{"ore":{"layout":{"mechanism":192,"coupling":"chute","split":48}}}}}
                """);
        var w=WindowBook.parse(root,Map.of("unit",local),b.rack(),b.controls());
        var original=w.forRig("default").tabs().getFirst().service;
        var changed=w.forRig("unit").tabs().getFirst().service;
        assertEquals(169,original.layout().mechanism());
        assertEquals(192,changed.layout().mechanism());
        assertEquals(original.parts(),changed.parts());
        assertEquals(original.parts().subList(0,2),changed.layout().lead());
        assertEquals(ServiceLayout.Joint.CHUTE,changed.layout().coupling());
        assertEquals(48,changed.layout().split());
    }

    @Test void illegalLaneAssignmentsRejectThePack() throws Exception {
        var b=instruments();
        for(String layout:List.of("""
                {"mechanism":83}""","""
                {"mechanism":165,"lead":["input.3"]}""","""
                {"lead":["input.1"]}""","""
                {"lanes":[["input.1"],["input.1","output"]]}""","""
                {"lanes":[["input.1"],["output"]],"mechanism":170}""","""
                {"lanes":[["input.1","output"]]}""","""
                {"lanes":[["input.1"],[]]}""","""
                {"coupling":"unknown"}""")) {
            var bad=json("""
                    {"windows":{"sections":{"ore":{"title":"Ore","parts":["input.1","output"],"layout":%s}}}}
                    """.formatted(layout));
            assertThrows(IllegalArgumentException.class,()->WindowBook.parse(bad,Map.of(),b.rack(),b.controls()),layout);
        }
    }

    @Test void aSightBindsOneRealPortAndNeverClaimsAnotherReading() throws Exception {
        var b=instruments();
        String source="{\"sights\":[{\"side\":\"left\",\"gauge\":0,\"source\":\"tank.2.0\"}]}";
        var plan=DisplayPlan.DEFAULT.apply(json(source),Map.of(),List.of());
        var rail=plan.sights().getFirst();
        assertEquals(0,rail.index());
        assertEquals("tank.2.0",rail.source());
        assertTrue(SightRail.active(2,plan));
        assertFalse(SightRail.active(0,plan));
        assertFalse(SightRail.active(1,plan));
        assertSame(rail.tall(),rail.pocket(2));
        assertSame(rail.shortRun(),rail.pocket(3));
        for(String name:List.of("tank.2","tank.x.1","tank.00.1","tank.1.65536","tank.1.-1",
                "tank.1.9999999999999999999999","charge.0.1","item.2.0","tank.65535.0","tank.0..0"))
            assertThrows(IllegalArgumentException.class,()->DisplayPlan.DEFAULT.apply(
                    json(source.replace("tank.2.0",name)),Map.of(),List.of()),name);
        for(String bad:List.of(source.replace("left","north"),source.replace(":0",":3"),
                source.replace(":0",":1.5"),source.replace("\"gauge\":0,",""),
                source.replace("gauge","reading")))
            assertThrows(IllegalArgumentException.class,()->DisplayPlan.DEFAULT.apply(json(bad),Map.of(),List.of()),bad);
        for(String second:List.of("left 1 tank.3.2","right 0 tank.3.2","right 1 tank.2.0")) {
            var f=second.split(" ");
            var extra=",{\"side\":\""+f[0]+"\",\"gauge\":"+f[1]+",\"source\":\""+f[2]+"\"}";
            String bad=source.replace("]}",extra+"]}");
            assertThrows(IllegalArgumentException.class,()->DisplayPlan.DEFAULT.apply(json(bad),Map.of(),List.of()),bad);
        }
        assertFalse(SupplyTap.channel("charge","tank.0.0"));
        assertTrue(SupplyTap.channel("charge","charge.0.0"));
        assertTrue(SupplyTap.channel("tank","tank.0.65535"));
        assertTrue(plan.apply(json("{\"sights\":[]}"),Map.of(),List.of()).sights().isEmpty());
        assertThrows(UnsupportedOperationException.class,()->plan.sights().clear());
        for(String id:List.of("spring_house","great_cauldron","sintering_furnace","gas_wash_plant","dissolving_plant")) {
            var windows=b.windows().forRig(b.find("exile_core:"+id,"").id());
            var railPlan=windows.displays().sights().getFirst();
            for(int n=railPlan.index()+1;n<=3;n++) {
                var layout=WorkFace.resolve(windows,n,k->true,null,1<<railPlan.index());
                var pocket=layout.pockets().stream().filter(p->p.style()==FaceLayout.Style.GLASS).findFirst().orElseThrow();
                assertEquals(railPlan.index(),pocket.channel());
                assertEquals(railPlan.source(),pocket.content());
                assertEquals("tank",pocket.inspect());
                if(!windows.front().present())
                    assertFalse(WorkFace.resolve(windows,n,k->true,null,0).pockets().stream()
                            .anyMatch(p->p.style()==FaceLayout.Style.GLASS));
            }
        }
    }

    @Test void viewOfAMovingVesselUsesTheSameSourceAsItsSeparateGlass() throws Exception {
        var b=instruments();
        for(String id:List.of("spring_house","gas_wash_plant")) {
            var rig=b.find("exile_core:"+id,"");
            var w=b.windows().forRig(rig.id());
            var tap=rig.layers().stream().filter(l->l.vessel()!=null).findFirst().orElseThrow().vessel();
            var rail=w.displays().sights().getFirst();
            assertEquals(rail.source(),tap.source());
            assertEquals(rail.index(),tap.index());
            assertEquals(List.of(tap),SupplyTap.installed(rig,w,0));
            assertEquals(List.of(tap),SupplyTap.installed(rig,w,1));
            assertEquals(List.of(tap),SupplyTap.installed(rig,w,2));
            assertEquals(List.of(),SupplyTap.installed(rig,w,3));
            assertTrue(rig.layers().stream().noneMatch(l->l.sprite()==InstrumentSprite.REAGENT));
        }
        for(String spec:List.of("{\"gauge\":-1,\"source\":\"tank\"}","{\"gauge\":0,\"source\":\"item.0.0\"}",
                "{\"source\":\"tank.0.0\"}","{\"gauge\":1,\"source\":\"tank\",\"field\":\"secret\"}"))
            assertThrows(IllegalArgumentException.class,()->SupplyTap.parse(json(spec)));
    }
}
