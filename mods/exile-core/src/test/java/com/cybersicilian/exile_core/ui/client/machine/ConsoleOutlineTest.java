package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class ConsoleOutlineTest {
    @Test void everyCornerProfileStaysInItsPaidCellAndClearOfTheAimPlane() {
        var seen=new HashSet<Integer>();
        for(int selected=0;selected<256;selected++) {
            int mask=selected;
            if((mask&(LEFT|TOP))!=(LEFT|TOP)) mask&=~TOP_LEFT;
            if((mask&(RIGHT|TOP))!=(RIGHT|TOP)) mask&=~TOP_RIGHT;
            if((mask&(LEFT|BOTTOM))!=(LEFT|BOTTOM)) mask&=~BOTTOM_LEFT;
            if((mask&(RIGHT|BOTTOM))!=(RIGHT|BOTTOM)) mask&=~BOTTOM_RIGHT;
            if(!seen.add(mask)) continue;
            int count=-1;
            for(int cut:new int[]{5,12,22}) for(double inset:new double[]{0,5,9,16,19,21,28,31,THROAT}) {
                var ring=new ConsoleOutline(mask,cut,inset);
                if(count<0) count=ring.size;
                assertEquals(count,ring.size);
                for(int i=0;i<ring.size;i++) {
                    double x=ring.x[i],y=ring.y[i];
                    int j=(i+1)%ring.size;
                    double dx=ring.x[j]-x,dy=ring.y[j]-y;
                    assertTrue(x>=-X && x<=W+X && y>=-Y && y<=H+Y);
                    assertTrue(dx*(H*.5-y)-dy*(W*.5-x)>0,"reversed facet "+mask);
                    if(!ring.edge[i]) {
                        assertTrue(dx==0 && (x==-X || x==W+X) || dy==0 && (y==-Y || y==H+Y));
                    }
                    // The real key rail, door and switch bounds lie several pixels inside
                    // the rectangular pick plane. Include the deepest inward step.
                    for(int k=0;k<=20;k++) {
                        double a=x+dx*k/20,b=y+dy*k/20;
                        assertFalse(a>9 && a<W-9 && b>8 && b<H-5,"lip over input "+mask+" at "+a+", "+b);
                    }
                }
            }
        }
        assertEquals(47,seen.size());
    }

    @Test void completeFourCellJointHasNoInternalBevelOrCoveredGap() {
        var full=new ConsoleOutline(255,12,THROAT);
        assertEquals(4,full.size);
        for(int i=0;i<4;i++) assertFalse(full.edge[i]);
        var step=new ConsoleOutline(LEFT|TOP,12,THROAT);
        assertTrue(step.edge[0] && step.edge[1] && step.edge[2]);
        assertEquals(-X,step.x[0]);
        assertEquals(-Y,step.y[3]);
    }

    @Test void endClampsClearTheHandAndEveryThroughJoint() {
        for(int sides=0;sides<=255;sides++)for(int pass=0;pass<16;pass++) {
            if((pass&~sides)!=0)continue;
            for(int q=0;q<4;q++)for(int lip:new int[]{6,11,18}) {
                boolean west=q%2==0,up=q<2;
                int edge=(west?LEFT:RIGHT)|(up?TOP:BOTTOM);
                var f=CornerPlate.seat(sides,pass,lip,west,up);
                if((pass&edge)!=0 || (sides&edge)==edge) {
                    assertNull(f);
                    continue;
                }
                assertNotNull(f);
                double r=f.radius()+1.7;
                assertTrue(f.x()-r>=-X && f.y()-r>=-Y && f.x()+r<=W+X && f.y()+r<=H+Y);
                assertTrue(f.x()+r<=9 || f.x()-r>=W-9 || f.y()+r<=8 || f.y()-r>=H-5);
            }
        }
        for(double depth:new double[]{.35,1,2}) {
            var shell=new HousingBook.Shell(depth,18,22,1.1,.8,true,true,true);
            double top=CornerPlate.rim(shell);
            assertTrue(top>5);
            assertTrue(shell.offset()+(top+.62+4.54+.14)*HousingBook.UNIT<=MachinePlates.MAX_REACH);
        }
    }

    @Test void threadedPilotsClearTheWidestPressedButtonInEveryStation() {
        var go=SwitchJoints.START_LENS;
        var halt=SwitchJoints.STOP_LENS;
        assertEquals(13.5+66,halt.x());
        assertEquals(8.4+25,halt.y());
        assertTrue(halt.glass()<halt.radius() && go.glass()<go.radius());
        for(int j=0;j<=100;j++) {
            double press=j*.01;
            for(double lip:new double[]{0,.72,1}) {
                double shoulder=1+.092*lip;
                double radius=(24.8-1.1*press)*2*.475*shoulder;
                assertTrue(39.5+radius<go.x()-go.radius());
                assertTrue(50+48*.477*shoulder<halt.x()-halt.radius());
                assertTrue(go.x()+go.radius()<91);
                assertTrue(halt.x()+halt.radius()<86.5);
            }
        }
    }
}
