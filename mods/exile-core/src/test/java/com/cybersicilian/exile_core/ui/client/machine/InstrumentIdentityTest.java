package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

final class InstrumentIdentityTest {
    private static final PanelKnowledge EMPTY=PanelKnowledge.NOVICE;
    private static final String FURNACE="exile_core:sintering_furnace";
    private static PanelKnowledge viewer(String subject,int value) {
        var levels=new ArrayList<>(EMPTY.levels());
        levels.set(PanelKnowledge.SUBJECTS.indexOf(subject),value);
        return new PanelKnowledge(levels,0,false);
    }
    private static StudyBook studies() throws Exception {
        var source=new InstrumentBookTest();
        source.read();
        return source.load().studies();
    }
    private static JsonObject json(String value) { return JsonParser.parseString(value).getAsJsonObject(); }

    @Test void eachDeviceInEveryEraHasPrivateNames() throws Exception {
        var names=studies();
        var novice=PanelKnowledge.viewer(new UUID(131,71));
        var skilled=viewer("observation",70);
        assertEquals(45,EraKit.devices().size());
        for(var era:Era.values()) for(String device:EraKit.devices()) {
            assertNull(names.identify(device,era,FURNACE,novice),device);
            assertNotNull(names.identify(device,era,FURNACE,skilled),device);
            assertNull(names.identify(device,era,FURNACE,novice),device);
        }
        assertNotEquals(names.identify("bus",Era.HEARTH,FURNACE,skilled),names.identify("bus",Era.STAR,FURNACE,skilled));
    }

    @Test void twoReadersAndAnObservationAlternative() throws Exception {
        var names=studies();
        var fitter=viewer("engineering",12);
        var store=viewer("logistics",6);
        assertNotNull(names.identify("charge",Era.STAR,FURNACE,fitter));
        assertNull(names.identify("charge",Era.STAR,FURNACE,store));
        assertNotNull(names.identify("contact_out",Era.STAR,FURNACE,store));
        assertNull(names.identify("contact_out",Era.STAR,FURNACE,fitter));
        assertNull(names.identify("charge",Era.STAR,FURNACE,viewer("observation",16)));
        assertNotNull(names.identify("charge",Era.STAR,FURNACE,viewer("observation",17)));
        assertNull(names.identify("work",Era.STAR,FURNACE,viewer("mining",45)));
        assertEquals("exile_core.fitting.press",names.identify("work",Era.STAR,FURNACE,viewer("smithing",18)));
        assertEquals("exile_core.fitting.mesh",names.identify("work",Era.HEARTH,"exile_core:gravel_riddle",viewer("mining",3)));
    }

    @Test void localAccessCanTightenOneEraEvenIfAnEarlierSkillWouldPassTheDefault() {
        var generic=json("""
                {"studies":[{"devices":["cycle"],"read":["engineering 4"],"detail":"identify"}]}
                """);
        var local=json("""
                {"studies":[{"devices":["cycle"],"eras":["star"],"read":["engineering 25"],
                "detail":"identify","title":"test.cam"}]}
                """);
        var sk=viewer("engineering",8);
        var names=StudyBook.parse(generic,Map.of("special",local));
        assertNull(names.identify("cycle",Era.STAR,"special",sk));
        assertNotNull(names.identify("cycle",Era.STAR,"plain",sk));
        assertNotNull(names.identify("cycle",Era.MILL,"special",sk));
        assertEquals("test.cam",names.identify("cycle",Era.STAR,"special",viewer("engineering",25)));
        for(var fault:List.of("cycle|loader","engineering 25|fake 20","engineering 25|engineering 100",
                "star|warp","test.cam|Bad Title","identify|charge")) {
            var pair=fault.split("\\|");
            assertThrows(IllegalArgumentException.class,()->StudyBook.parse(generic,
                    Map.of("special",json(local.toString().replace(pair[0],pair[1])))),fault);
        }
    }

    @Test void lingeringOnOnePartDoesNotRepeatTheNarratorOrTransferFocus() {
        var f=new InstrumentFocus.Focus();
        var id=new UUID(13,72);
        var first=new InstrumentFocus.Target(id,BlockPos.ZERO,Direction.SOUTH,"one","cycle");
        f.offer(first,200);
        assertFalse(f.ready(200+InstrumentFocus.DWELL-1));
        f.offer(first,200+InstrumentFocus.DWELL);
        assertTrue(f.ready(200+InstrumentFocus.DWELL));
        f.spoken=true;
        f.offer(first,920);
        assertTrue(f.spoken);
        f.offer(new InstrumentFocus.Target(id,BlockPos.ZERO,Direction.WEST,"one","cycle"),930);
        assertFalse(f.ready(931));
        assertFalse(f.spoken);
        f.offer(null,1000);
        assertFalse(f.ready(1600));
        f.offer(first,2000);
        f.offer(first,1600);
        assertFalse(f.ready(1600));
    }

    @Test void aComponentRefinesTheSameLocalStudyForEveryViewer() throws Exception {
        var names=studies();
        var apprentice=viewer("smithing",18);
        var mechanic=viewer("smithing",23);
        for(var era:Era.values()) {
            assertNull(names.identify("part_glass",era,FURNACE,viewer("cooking",50)));
            assertEquals("exile_core.fitting.part_ram",names.identify("part_ram",era,FURNACE,apprentice));
            assertNull(names.identify("part_collar",era,FURNACE,apprentice));
            assertEquals("exile_core.fitting.part_collar",names.identify("part_collar",era,FURNACE,mechanic));
            assertEquals(names.identify("part_collar",era,FURNACE,mechanic),
                    names.identify("part_collar",era,FURNACE,viewer("observation",43)));
            assertNull(names.identify("part_collar",era,FURNACE,EMPTY));
        }
        String rig="exile_core:gravel_riddle";
        assertNull(names.identify("part_sieve",Era.HEARTH,rig,viewer("mining",3)));
        assertNotNull(names.identify("part_sieve",Era.HEARTH,rig,viewer("mining",5)));
    }

    @Test void customFittingsNeedAValidLocalNameAndCannotClaimAControl() {
        var custom=json("""
                {"layers":[{"component":"part_finger"}],
                 "studies":[{"devices":["work"],"read":["construction 5"],"detail":"identify"},
                    {"devices":["part_finger"],"read":["construction 6"],"detail":"identify","title":"test.finger"}]}
                """);
        var names=StudyBook.parse(new JsonObject(),Map.of("workshop",custom));
        assertEquals("test.finger",names.identify("part_finger",Era.HEARTH,"workshop",viewer("construction",6)));
        assertNull(names.identify("part_finger",Era.HEARTH,"workshop",viewer("construction",5)));
        assertNull(names.identify("part_finger",Era.HEARTH,"elsewhere",viewer("construction",99)));
        for(String key:List.of("run_hold","start","part_Work","part_","part_finger/","part_aa bb"))
            assertThrows(IllegalArgumentException.class,()->StudyBook.parse(new JsonObject(),
                    Map.of("workshop",json(custom.toString().replace("part_finger",key)))));
        var silent=custom.deepCopy();
        silent.getAsJsonArray("studies").get(1).getAsJsonObject().remove("title");
        assertThrows(IllegalArgumentException.class,()->StudyBook.parse(new JsonObject(),Map.of("workshop",silent)));
        silent.getAsJsonArray("studies").remove(1);
        assertThrows(IllegalArgumentException.class,()->StudyBook.parse(new JsonObject(),Map.of("workshop",silent)));
    }

    @Test void rotatingAndExtendingFittingsCanBePointedAtInTheirOwnCoordinates() {
        for(double angle:new double[]{-543,-180,-4,0,4,92,180,360}) {
            var pose=new InstrumentPose(12,16,43.9,9.2,54,30,angle);
            for(double u:new double[]{0,.04,.49,.95,1})for(double v:new double[]{0,.52,1}) {
                var p=pose.point(u,v);
                var q=pose.local(p.x(),p.y());
                assertEquals(u,q.x(),1e-9);
                assertEquals(v,q.y(),1e-9);
            }
        }
        var cut=InstrumentSprite.WHEEL;
        var mask=DriveMask.atlas(cut,InstrumentSprite.SIZE,InstrumentSprite.SIZE,(x,y)->
                x>=cut.u+cut.width*InstrumentSprite.DETAIL/2?255:0);
        assertFalse(mask.contains(.33,.33));
        assertTrue(mask.contains(.8,.33));
        assertFalse(mask.contains(.8,1));
        assertFalse(mask.contains(-.001,0));
    }

    @Test void changingTheFittingKeepsTheSignalAndTakesTheNewScale() {
        var root=json("""
            {"controls":[{"id":"signal","shape":"selector","bind":"setting.redstone","sweep":91},
                         {"id":"draw","shape":"fine_tune","bind":"adjust.power","sweep":243,"fine_steps":9}]}
            """);
        var bank=ControlRack.parse(root,Map.of(
                "star",json("""
                  {"controls":[{"ref":"signal","shape":"mode_bank"},{"ref":"draw","shape":"valve"}]}
                  """),
                "mill",json("""
                  {"controls":[{"ref":"signal","ms":152},{"ref":"draw","fine_steps":14}]}
                  """)),Map.of(),s->true);
        var star=bank.forRig("star");
        assertEquals(List.of("setting.redstone"),star.getFirst().bindings());
        assertNull(star.getFirst().rotary());
        assertEquals(660,star.getLast().rotary().sweep());
        assertEquals(0,star.getLast().rotary().fineSteps());
        var mill=bank.forRig("mill");
        assertEquals(91,mill.getFirst().rotary().sweep());
        assertEquals(243,mill.getLast().rotary().sweep());
        assertEquals(14,mill.getLast().rotary().fineSteps());
        assertEquals(9,bank.defaults().getLast().rotary().fineSteps());
        for(String field:List.of("\"shape\":\"mode_bank\",\"sweep\":124","\"fine_steps\":6",
                "\"sweep\":42","\"sweep\":1441","\"start\":0.21,\"reach\":0.92")) {
            var plan=json("{\"controls\":[{\"ref\":\"signal\","+field+"}]}");
            assertThrows(IllegalArgumentException.class,()->ControlRack.parse(root,Map.of("bad",plan),Map.of(),s->true),field);
        }
    }

    @Test void windingTheSpindleTracksEveryTurnAndCanCrossTheSeamOrCentre() {
        var hub=RotaryDrive.parse(json("{}"),ControlRack.Shape.VALVE);
        double angle=hub.pointer(28,hub.y());
        double turns=0;
        for(int i=1;i<=720;i++) {
            double a=Math.toRadians(i+180);
            double next=hub.pointer(50+22*Math.cos(a),hub.y()+22*Math.sin(a));
            turns=RotaryDrive.advance(angle,next,turns);
            angle=next;
        }
        assertEquals(4*Math.PI,turns,1e-9);
        double centre=hub.pointer(50,hub.y());
        assertTrue(Double.isNaN(centre));
        assertEquals(turns,RotaryDrive.advance(angle,centre,turns));
        assertEquals(turns,RotaryDrive.advance(centre,0,turns));
        assertEquals(-.2,RotaryDrive.advance(-Math.PI+.1,Math.PI-.1,0),1e-9);
    }
}
