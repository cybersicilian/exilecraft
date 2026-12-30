package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.SwitchJoints.*;
import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SwitchJointsTest {
    @Test void jawBearingAndHandleStayOnOneAxisWhileTheBladesLift() {
        for(int side:new int[]{-1,1}) {
            double x=50+side*PITCH/2;
            assertEquals(x,26.5+(side<0?7.5:39.5));
            assertEquals(x,25.5+(side<0?8.5:40.5));
            assertEquals(x,24+(side<0?10:42));
        }
        for(int i=-10;i<=110;i++) {
            var k=knife(i*.01);
            assertEquals(37,hypot(k.y()-AXLE,k.z()),1e-6);
            assertTrue(k.y()-6.5>=0 && k.y()+6.5<AXLE-5);
            assertTrue(k.z()>=0);
        }
        assertTrue(knife(0).y()<13.4);
        assertTrue(knife(1).y()>32.5);
    }

    @Test void leverNeverStrikesItsArrowsOrLeavesTheGate() {
        for(int i=-4;i<=104;i++) for(double press:new double[]{0,.3,.7,1}) {
            var r=reverser(i*.01,press);
            assertTrue(r.x()>=27.5 && r.x()<=72.5);
            assertTrue(r.y()>43 && r.y()<=49);
            assertTrue(r.knobX()-10.2>18.5 && r.knobX()+10.2<81.5);
            assertTrue(r.knobY()-10.2>=0 && r.knobY()+10.2<35);
            assertEquals(34.9,hypot(r.x()-r.knobX(),r.y()-r.knobY()),1e-8);
        }
    }

    @Test void pitchedLidKeepsTheHingeAndClearsTheResetButton() {
        for(int i=0;i<=200;i++) {
            var g=guard(i/200.);
            assertEquals(TIP,hypot(g.y()-HINGE,g.z()),1e-6);
            assertTrue(g.y()-1.5>0 && g.y()+1.5<57);
            if (i>=160) assertTrue(g.y()+1.5<=19);
        }
        assertTrue(guard(0).y()>48);
        assertTrue(guard(1).y()<HINGE);
    }

    @Test void chainFeedsThroughTheCollarWithoutChangingPitchOrDetaching() {
        for(int i=0;i<=128;i++) {
            double end=pull(i/128.);
            assertTrue(end+24.6<60);
            double edge=end;
            int links=0;
            for(int j=0;j<9;j++) {
                double y=link(end,j);
                if(y<GUIDE-PITCH_LINK) break;
                assertTrue(y+LINK_HEIGHT/2>=edge);
                if(j>0) assertEquals(PITCH_LINK,link(end,j-1)-y,1e-6);
                edge=y-LINK_HEIGHT/2;
                links++;
            }
            assertTrue(edge<GUIDE && links>=4);
        }
    }

    @Test void freePendantReturnsToVerticalAndStaysInsideTheRecess() {
        for(int rate:new int[]{15,30,60,120,240}) {
            var pendulum=new Pendant();
            double old=key(0).angle();
            double maxAngle=0;
            for(int i=0;i<rate*4;i++) {
                var k=key(4.*i/rate);
                assertEquals(KEY_LENGTH,hypot(k.eyeX()-BARREL_X,k.eyeY()-BARREL_Y),1e-7);
                assertTrue(k.eyeY()+25.1<60);
                pendulum.step(k.angle()-old,1./rate,1,.88);
                maxAngle=max(maxAngle,abs(pendulum.degrees()));
                old=k.angle();
            }
            assertTrue(maxAngle>1 && maxAngle<=20.1);
            assertEquals(0,pendulum.degrees(),.01);
        }
    }

    @Test void theCrankHandleDoesNotRotateAroundItsOwnSpindle() {
        for(int i=0;i<=720;i++) {
            var k=crank(i/720.);
            assertEquals(CRANK_RADIUS,hypot(k.pinX()-RIM_X,k.pinY()-RIM_Y),1e-8);
            assertTrue(k.pinX()-4.3>=0 && k.pinX()+19.1<=100);
            assertTrue(k.pinY()-6.1>=0 && k.pinY()+7.2<=60);
        }
    }

    @Test void raisedHandlesClearBothMarksFromAnObliqueView() {
        // The steepest shipped relief, viewed from either side at the edge of the tested sweep.
        double skew=1.27*tan(.58);
        for (int i=0;i<=100;i++) {
            var stem=reverser(i/100.,0);
            double left=min(stem.knobX(),100-stem.knobX())-KNOB_R;
            double end=ARROW_X+.6*ARROW_W;
            assertTrue(left-(KNOB_Z-3)*skew>end);
            assertTrue(min(stem.x(),100-stem.x())-3.68-(11.6-3)*skew>end);
        }
        assertTrue(GRIP_X+GRIP_HALF+(14-5.5)*skew<SYMBOL_X-7.75);
        assertTrue(THROW_X-hypot(THROW_LENGTH,THROW_R)-(13.4-3)*skew>21);
    }
}
