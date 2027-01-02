package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class WorkingBookTest {
    private static JsonObject assembly(String name) throws Exception {
        var path="/assets/exile_core/exile_instruments/assemblies/"+name+".json";
        try (var f = new InputStreamReader(WorkingBookTest.class.getResourceAsStream(path),StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(f).getAsJsonObject();
        }
    }

    private static Site parse(JsonObject json) {
        return WorkingBook.parse(Map.of("test",json)).sites().get("test");
    }

    @Test void twoCompleteSweepsKeepFourTiesAndTheConnectingRodAttached() throws Exception {
        var doc=assembly("gravel_riddle");
        var site=parse(doc);
        var s=(Sieve) site.drive();
        double travel=0;
        for (int i=0;i<=4096;i++) {
            double turn=i/2048.;
            var pose=DrivenPose.of(site,turn);
            assertEquals(s.rod(),pose.eccentric().distanceTo(pose.eye()),1e-8);
            assertEquals(s.rope(),hypot(s.rope()-pose.rise(),pose.slide()),1e-8);
            assertEquals(s.eccentric(),hypot(s.axle().x-pose.eccentric().x,s.axle().y-pose.eccentric().y),1e-8);
            assertEquals(0,pose.tray(s.joint()).distanceTo(pose.eye()),1e-8);
            assertTrue(pose.slide()-.0625>=-.27 && pose.slide()+1.0625<=1.27);
            assertTrue(pose.rise()>=-.001 && pose.rise()+.3125<=.46);
            travel=max(travel,abs(pose.slide()));
            if (i%2048==0) assertEquals(0,abs(pose.slide())+abs(pose.rise()),1e-8);
        }
        assertTrue(travel>.10);
    }

    @Test void dieSeatedOverRealWorkAndOutsideTheElectrodes() throws Exception {
        var site=parse(assembly("sintering_furnace"));
        var press=(Press) site.drive();
        for (int i=0;i<=2048;i++) {
            var pose=DrivenPose.of(site,i/2048.);
            assertTrue(pose.slide()>=-.625 && pose.slide()<=0);
            assertTrue(press.shoulder()+pose.slide()-press.dieHeight()>=press.bed().y+press.pad()+.04);
            assertTrue(press.spacing()>.18+press.dieWidth()*.5);
        }
        assertEquals(-10,DrivenPose.of(site,.5).pixels());
        assertEquals(0,DrivenPose.of(site,1).pixels());
        var sig=new FormLook.Signature("ram",site.carrier(),8,24,-24,Direction.Axis.Y,
                FormLook.Motion.SLIDE,-10,"","",1);
        assertTrue(site.fits(site.body(),sig,1));
        assertFalse(site.fits("test:legacy",sig,1));
        assertFalse(site.fits(site.body(),sig,1.5f));
    }

    @Test void invalidBindingsAndMechanicsFailBeforeUse() throws Exception {
        var s=assembly("gravel_riddle");
        var p=assembly("sintering_furnace");
        var carrier=s.getAsJsonObject("working_parts");
        carrier.addProperty("read_nbt","private");
        assertThrows(IllegalArgumentException.class,()->parse(s));
        carrier.remove("read_nbt");
        s.addProperty("speed",.5);
        assertThrows(IllegalArgumentException.class,()->parse(s));
        s.addProperty("speed",2);
        carrier.getAsJsonObject("suspension").addProperty("ceiling",.28);
        assertThrows(IllegalArgumentException.class,()->parse(s));
        carrier.remove("suspension");
        assertThrows(IllegalArgumentException.class,()->parse(s));
        var press=p.getAsJsonObject("working_parts").getAsJsonObject("press");
        press.addProperty("spacing",.40);
        assertThrows(IllegalArgumentException.class,()->parse(p));
        press.addProperty("spacing",1);
        press.addProperty("pad",.40);
        assertThrows(IllegalArgumentException.class,()->parse(p));
        p.remove("working_parts");
        assertNull(parse(p));
    }

    @Test void threeSeparatePanesLeaveTheOperatorStationAndMullionsOpen() throws Exception {
        var from=assembly("sintering_furnace");
        var panes=parse(from).glass();
        assertEquals(3,panes.size());
        for (var p:panes) {
            assertEquals(Direction.NORTH,p.normal());
            assertEquals(-3.788,p.center().z,1e-9);
            var lo=p.at(1,0,0);
            var hi=p.at(0,1,0);
            assertTrue(lo.x>=0 || lo.y>1);
            assertTrue(lo.x>=-.995-1e-6 && hi.x<=1.994+1e-6 && hi.y<=1.8+1e-6);
        }
        var data=from.getAsJsonObject("working_parts").getAsJsonArray("glass");
        data.add(data.get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->parse(from));
        data.remove(3);
        data.get(0).getAsJsonObject().addProperty("normal","up");
        assertThrows(IllegalArgumentException.class,()->parse(from));
        assertTrue(parse(assembly("gravel_riddle")).glass().isEmpty());
    }

    @Test void realGrainsClearTheWeaveAndDoNotAdvanceOnHold() throws Exception {
        var site=parse(assembly("gravel_riddle"));
        var s=(Sieve)site.drive();
        var w=s.weave();
        assertEquals(21,w.capacity());
        for (int i=0;i<w.capacity();i++) {
            var first=SieveRig.grain(s,DrivenPose.of(site,0),i,0,false);
            assertEquals(w.centre().y,first.at().y-first.radius(),1e-8);
            var prev=first;
            boolean crossed=false, gone=false;
            for(int j=0;j<=2048;j++) {
                double q=j/2048.;
                var p=DrivenPose.of(site,q*2);
                var g=SieveRig.grain(s,p,i,q,true);
                if (g==null) { gone=true; continue; }
                assertFalse(gone);
                assertTrue(g.at().distanceTo(prev.at())<.005,"discontinuity at "+i+" step "+j);
                if (g.at().y-p.rise()-g.radius()<w.centre().y-1e-7
                        && g.at().y-p.rise()+g.radius()>w.centre().y-.05) {
                    double dx=IEEEremainder(g.at().x-p.slide()-w.centre().x,w.pitchX());
                    double dz=IEEEremainder(g.at().z-w.centre().z,w.pitchZ());
                    assertTrue(abs(dx)+g.radius()<w.gapX()*.5);
                    assertTrue(abs(dz)+g.radius()<w.gapZ()*.5);
                    assertEquals(g,SieveRig.grain(s,p,i,q,true));
                    crossed=true;
                }
                prev=g;
            }
            assertTrue(crossed && gone);
            assertEquals(s.drawer().y+.04,prev.at().y,.004);
        }
    }

    @Test void weaveMustMatchARealSuspendedCarrier() throws Exception {
        var file=assembly("gravel_riddle");
        var grid=file.getAsJsonObject("working_parts").getAsJsonObject("suspension").getAsJsonObject("weave");
        var small=file.deepCopy();
        var changed=small.getAsJsonObject("working_parts").getAsJsonObject("suspension").getAsJsonObject("weave");
        changed.addProperty("rows",1);
        changed.addProperty("columns",3);
        assertEquals(3,((Sieve)parse(small).drive()).weave().capacity());
        for (String key:new String[]{"release","spread","fall","rows","columns"}) {
            var orig=grid.get(key);
            grid.addProperty(key,key.equals("rows")||key.equals("columns") ? 10 : .9);
            assertThrows(IllegalArgumentException.class,()->parse(file));
            grid.add(key,orig);
        }
        grid.add("opening",grid.get("pitch"));
        assertThrows(IllegalArgumentException.class,()->parse(file));
    }

    @Test void chargeLandsBeforeCompressionAndTravelsOnlyAfterClearance() throws Exception {
        var site=parse(assembly("sintering_furnace"));
        var p=(Press)site.drive();
        var clock=site.stroke();
        assertEquals(1,clock.at(1200,600,1199,0),1e-8);
        assertEquals(1,clock.at(1200,600,1300,0),1e-8);
        assertEquals(1,clock.at(1200,600,1799,.9),1e-8);
        var shoe=new PressTransfer(site.metals(),p);
        var release=new net.minecraft.world.phys.Vec3(18/16.,6/16.,-31/16.);
        var dock=new net.minecraft.world.phys.Vec3(21/16.,6/16.,-40/16.);
        var bed=p.bed().add(0,p.pad(),0);
        double previous=0;
        for(int i=0;i<=1000;i++) {
            double t=clock.at(1200,600,1200+i/10,(i%10)/10.);
            var pose=DrivenPose.of(site,clock.turn(t));
            if (i<=270 || i>=640) assertEquals(0,pose.slide(),1e-7);
            if (i>=430 && i<=510) {
                assertEquals(-.625,pose.slide(),1e-7);
                assertEquals(.1545,PressRig.thickness(p,pose),1e-7);
            }
            double f=clock.transfer(t);
            assertTrue(f>=previous);
            previous=f;
            var top=shoe.at(f,release,dock);
            if (i<=640) assertEquals(0,bed.distanceTo(top),1e-7);
            if (i==1000) assertEquals(0,dock.distanceTo(top),1e-7);
        }
    }
}
