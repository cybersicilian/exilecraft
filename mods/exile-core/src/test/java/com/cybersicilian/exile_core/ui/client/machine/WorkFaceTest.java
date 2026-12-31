package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.Style.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class WorkFaceTest {
    private static InstrumentBook book() throws Exception {
        var fixture=new InstrumentBookTest();
        fixture.read();
        return fixture.load();
    }

    @Test void everyBankRespectsTheLiveReadingsAndTheirHitAreas() throws Exception {
        var b=book();
        var rigs=new HashSet<>(b.machines().values());
        rigs.addAll(b.signatures().values());
        rigs.addAll(b.hosts().values());
        rigs.add(b.fallback());
        var keys=List.of("run","halt","redstone","drive","feed","eject");
        var controls=new HashSet<String>();
        for(var rig:rigs) {
            var p=b.windows().forRig(rig.id());
            if(p.front().present()) {
                assertSame(p.front(),WorkFace.resolve(p,3,k->true,null));
                continue;
            }
            for(int bits=0;bits<64;bits++) {
                controls.clear();
                for(int i=0;i<keys.size();i++)if((bits & (1<<i))!=0)controls.add(keys.get(i));
                for(int n=0;n<=3;n++) {
                    var publicFace=WorkFace.resolve(p,n,controls::contains,null);
                    var privateFace=WorkFace.resolve(p,n,controls::contains,k->true);
                    for(var site:publicFace.pockets())if(site.style()==CONTROL &&
                            Set.of("run","drive","halt").contains(site.id())) {
                        var closer=privateFace.pockets().stream().filter(x->site.source().equals(x.source())).findFirst().orElseThrow();
                        assertEquals(site.box(),closer.box(),()->rig.id()+" "+site.id()+" "+controls);
                    }
                    for(var bank:List.of(publicFace,privateFace)) {
                        var seen=new HashSet<String>();
                        for(var site:bank.pockets()) {
                            assertTrue(seen.add(site.source()));
                            var a=site.box();
                            assertTrue(a.x()>=12 && a.end()<=516 && a.y()>=60 && a.bottom()<=301);
                            assertTrue(a.w()>=94 && a.h()>=80);
                            for(var other:bank.pockets())if(other!=site)assertFalse(a.touches(other.box()));
                            if(site.style()==CONTROL)assertTrue(controls.contains(site.id()));
                            if(site.style()==ROUND)assertTrue(site.channel()>=0 && site.channel()<n);
                            if(bank==publicFace)assertNotEquals(METER,site.style());
                        }
                        for(var key:List.of("run","halt","drive"))
                            assertEquals(controls.contains(key),bank.handles().contains(key));
                        assertTrue(seen.contains("work"));
                        if(bank==publicFace)for(int i=0;i<n;i++)assertTrue(seen.contains("gauge."+i));
                    }
                }
            }
        }
    }

    @Test void idleOrUnreportedHardwareNeverCreatesAnExtraSetting() throws Exception {
        var plan=book().windows().defaults();
        var empty=WorkFace.resolve(plan,0,k->false,null);
        assertEquals(1,empty.pockets().size());
        assertEquals(new InstrumentBook.Area(12,60,504,241),empty.pockets().getFirst().box());
        var supported=Set.of("drive","run","halt","feed","eject","redstone");
        var bank=WorkFace.resolve(plan,2,supported::contains,null);
        assertEquals(1,bank.pockets().stream().filter(p->p.source().equals("control.drive")).count());
        assertTrue(bank.handles().containsAll(List.of("run","halt","drive")));
        var hidden=WorkFace.resolve(plan,2,k->false,null);
        assertTrue(hidden.handles().isEmpty());
        assertEquals(3,hidden.pockets().size());
    }

    @Test void plateContactsFollowTheHandleRatherThanTheBacking() {
        var tile=new InstrumentBook.Area(12,60,252,225);
        var p=new RackLayout.Plane(tile,1.2);
        for(var shape:ControlRack.Shape.values()) {
            var contact=GripPlane.contact(shape,p);
            assertTrue(contact.has(tile.cx(),tile.cy()),shape.toString());
            assertFalse(contact.has(tile.x()+2,tile.y()+2),shape.toString());
            assertFalse(contact.has(tile.cx(),tile.bottom()-12),shape.toString());
        }
        var lever=GripPlane.contact(ControlRack.Shape.RUN_HOLD,p);
        var crank=GripPlane.contact(ControlRack.Shape.CRANK,p);
        for(int i=0;i<=100;i++) {
            double q=i/100.;
            var k=SwitchJoints.crank(q);
            for(double x:new double[]{k.pinX()-4.3,k.pinX()+19.1}) {
                assertTrue(crank.has(tile.cx()+(x-50)*p.scale(),tile.cy()+(k.pinY()-30)*p.scale()));
            }
            for(int d:new int[]{-1,1}) {
                double x=tile.cx()+(SwitchJoints.GRIP_X-50+SwitchJoints.GRIP_HALF*d)*p.scale();
                assertTrue(lever.has(x,tile.cy()+(-20+40*q)*p.scale()));
            }
        }
        assertFalse(lever.has(tile.cx()+(SwitchJoints.SYMBOL_X-50)*p.scale(),tile.cy()));
    }

    @Test void risersStopAtTheNearestFittingAndRespectDisconnectedParts() {
        var cut=new FaceLayout.Pocket(new InstrumentBook.Area(12,60,202,82),APERTURE,"work","",true,"");
        var gear=new FaceLayout.Pocket(new InstrumentBook.Area(12,174,112,110),CONTROL,"control.drive","",true,"");
        var obstacle=new FaceLayout.Pocket(new InstrumentBook.Area(48,142,60,32),CONTROL,"control.run","",false,"");
        assertEquals(1,FaceCoupler.routes(List.of(gear,cut)).size());
        assertTrue(FaceCoupler.routes(List.of(cut,obstacle,gear)).isEmpty());
        var bare=new FaceLayout.Pocket(cut.box(),cut.style(),cut.source(),"",false,"");
        assertTrue(FaceCoupler.routes(List.of(bare,gear)).isEmpty());
        var scale=new FaceLayout.Pocket(cut.box(),ROUND,"gauge.0","",true,"");
        assertTrue(FaceCoupler.routes(List.of(scale,gear)).isEmpty());
    }

    @Test void aRegisterRollsOnlyAfterAChangedReading() {
        var drum=new FaceRegister();
        for(var value:List.of("","42 FE","??","3.7","1 / 64","-1","1234567")) assertFalse(FaceRegister.digits(value));
        assertTrue(FaceRegister.digits("001"));
        drum.sample("9",100);
        assertEquals(1,drum.age(100,180));
        drum.sample("10",130);
        assertEquals(0,drum.age(130,180));
        drum.sample("10",190);
        assertEquals(.5,drum.age(220,180),.0001);
        drum.sample("10",310);
        assertEquals(1,drum.age(310,180));
        drum.sample("0",340);
        assertEquals(.5,drum.age(430,180),.0001);
        drum.sample("?",350);
        drum.sample("35",415);
        assertEquals(1,drum.age(415,180));
        drum.sample("1",1500);
        assertEquals(1,drum.age(1500,180));
        drum.sample("2",1200);
        assertEquals(1,drum.age(1200,180));
    }

    @Test void ovenAndFurnaceHaveTimeStockAndFuelOrTankInBothViews() throws Exception {
        var windows=book().windows();
        for(String id:List.of("blast_furnace","coke_oven")) {
            var front=windows.forRig("exile_core:"+id).front();
            assertEquals(Set.of("run","redstone"),front.handles());
            assertEquals(6,front.pockets().size());
            assertEquals(1,front.pockets().stream().filter(p->p.style()==REGISTER && p.channel()==2).count());
            for(int i=0;i<3;i++) {
                String gauge="gauge."+i;
                assertEquals(1,front.pockets().stream().filter(p->p.source().equals(gauge)).count());
            }
        }
    }
}
