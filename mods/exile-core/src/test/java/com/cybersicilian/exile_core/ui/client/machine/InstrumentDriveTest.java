package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentDrive.Reading;
import java.util.List;
import org.junit.jupiter.api.Test;

final class InstrumentDriveTest {
    private static InstrumentDrive drive(Clock mode, Reading sample) {
        var rig=new Rig("test","timber","standard",Face.COMBINED,mode,Linkage.NONE,
                false,1,1000,3,-1,"",List.of());
        return new InstrumentDrive(rig,new Travel(400,1,0,Easing.LINEAR,List.of(),"body"),sample,0);
    }

    @Test void lateSamplesCannotManufactureAStrokeOrFinishABatch() {
        var motor=drive(Clock.BATCH,new Reading(true,true,.2,40,0));
        for(int t=50;t<=1000;t+=50) motor.advance(t);
        assertFalse(motor.moving());
        double frozen=motor.progress();
        assertTrue(frozen>.4 && frozen<=.45);
        motor.advance(5000);
        assertEquals(frozen,motor.phase());
        motor.accept(new Reading(true,true,.81,40,0),5000,false);
        for(int t=5050;t<5600;t+=50) motor.advance(t);
        assertTrue(motor.progress()>.99 && motor.progress()<1);
        motor.accept(new Reading(true,true,1,40,0),5600,false);
        assertFalse(motor.moving());
        assertEquals(1,motor.progress());
        motor.accept(new Reading(true,true,0,40,0),5700,true);
        assertEquals(0,motor.phase());
        assertTrue(motor.moving());
    }

    @Test void holdsAndFaultsLatchEvenWhenTheUnderlyingCooldownExpires() {
        var motor=drive(Clock.AUTO,new Reading(true,true,.25,40,0));
        motor.advance(100);
        motor.accept(new Reading(false,false,.30,40,0),100,false);
        double frozen=motor.phase();
        motor.advance(400);
        motor.accept(new Reading(false,false,.7,40,0),400,true);
        motor.advance(6000);
        assertEquals(frozen,motor.phase());
        assertEquals(.30,motor.progress());
        assertFalse(motor.moving());
        motor.accept(new Reading(true,true,.8,40,0),6000,false);
        assertEquals(.8,motor.phase());
        motor.advance(6100);
        assertTrue(motor.phase()>.8);
    }

    @Test void externalWorkFollowsTheReadingAndStopsBetweenUpdates() {
        var motor=drive(Clock.READING,new Reading(true,true,.2,0,0));
        assertFalse(motor.moving());
        motor.accept(new Reading(true,true,.8,0,0),100,false);
        motor.advance(300);
        assertEquals(.5,motor.progress(),1e-6);
        motor.advance(800);
        assertEquals(.8,motor.phase(),1e-6);
        assertFalse(motor.moving());
        motor.accept(new Reading(true,true,.2,0,0),800,true);
        motor.advance(1000);
        assertEquals(1,motor.phase(),1e-6);
        motor.advance(1500);
        assertEquals(.2,motor.phase(),1e-6);
        assertFalse(motor.moving());
    }

    @Test void rateIsSignedAndFrameIndependent() {
        for(int dt : List.of(5,10,25,50,100)) {
            var motor=drive(Clock.RPM,new Reading(true,true,0,0,90));
            for(int t=dt;t<=1000;t+=dt) motor.advance(t);
            assertEquals(1.5,motor.phase(),1e-5);
            motor.accept(new Reading(true,true,0,0,-90),1000,false);
            for(int t=1000+dt;t<=2000;t+=dt) motor.advance(t);
            assertEquals(0,motor.phase(),1e-5);
            motor.accept(new Reading(false,false,0,0,90),2000,false);
            motor.advance(2200);
            assertFalse(motor.moving());
            assertEquals(0,motor.phase(),1e-5);
        }
    }

    @Test void pulseRequiresRealOutputAndStopsAtRest() {
        var laid=new Reading(true,true,.5,0,0);
        var motor=drive(Clock.PULSE,laid);
        motor.advance(500);
        motor.accept(laid,500,false);
        assertFalse(motor.moving());
        motor.accept(laid,550,true);
        motor.advance(750);
        assertEquals(.2,motor.phase(),1e-5);
        motor.advance(1550);
        assertFalse(motor.moving());
        motor.accept(new Reading(false,false,.5,0,0),1600,true);
        assertFalse(motor.moving());
    }

    @Test void strokePeriodIsIndependentOfPieceCompletion() {
        var motor=drive(Clock.INTERVAL,new Reading(true,true,.72,0,60,.45));
        motor.advance(100);
        assertEquals(.55,motor.phase(),1e-5);
        assertEquals(.72,motor.progress());
        motor.accept(new Reading(true,true,.74,0,30,.1),100,false);
        motor.advance(200);
        assertEquals(.15,motor.phase(),1e-5);
        assertEquals(.74,motor.progress());
        motor.accept(new Reading(true,true,.74,0,0,0),200,false);
        motor.advance(300);
        assertEquals(0,motor.phase());
        assertFalse(motor.moving());
    }

    @Test void losingTheRecipeKeepsTheStoppedPoseForNewViewers() {
        for (Clock clock : List.of(Clock.AUTO, Clock.BATCH)) {
            var drive=drive(clock,new Reading(true,true,.55,600,0));
            drive.advance(400);
            Reading starved=new Reading(false,false,.57,0,0);
            drive.accept(starved,450,false);
            var late=drive(clock,starved);
            assertEquals(.57,drive.phase());
            assertEquals(drive.phase(),late.phase());
            assertFalse(late.moving());
            assertFalse(drive.advance(40000));
            assertEquals(late.phase(),drive.phase());
            drive.accept(new Reading(true,true,.11,600,0),40000,false);
            assertTrue(drive.moving());
            assertEquals(.11,drive.phase());
        }
    }
}
